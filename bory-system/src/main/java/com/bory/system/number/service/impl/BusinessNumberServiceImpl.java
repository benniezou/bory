package com.bory.system.number.service.impl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.system.number.domain.NumberLog;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;
import com.bory.system.number.engine.AllocatedSequence;
import com.bory.system.number.engine.NumberCodeRenderer;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberRuleResolver;
import com.bory.system.number.engine.NumberSequenceAllocator;
import com.bory.system.number.engine.ResolvedNumberRule;
import com.bory.system.number.mapper.NumberLogMapper;
import com.bory.system.number.service.BusinessNumberService;

/**
 * 统一业务编码生成服务实现（§6.3 生成流程 / §6.4 并发控制）
 *
 * @author bory
 */
@Service
public class BusinessNumberServiceImpl implements BusinessNumberService
{
    private static final Logger log = LoggerFactory.getLogger(BusinessNumberServiceImpl.class);

    /** 业务日时区：与 spring.jackson.time-zone=GMT+8 口径一致，避免跨午夜日期片段与周期键不一致 */
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    /**
     * 上下文可选的业务日期键：单据按其业务日期取号（如凭证按 voucher_date），
     * 未传时沿用系统当天，保持既有调用方行为不变
     */
    private static final String BUSINESS_DATE_KEY = "businessDate";

    @Autowired
    private NumberRuleResolver ruleResolver;

    @Autowired
    private NumberSequenceAllocator sequenceAllocator;

    @Autowired
    private NumberCodeRenderer codeRenderer;

    @Autowired
    private NumberLogMapper numberLogMapper;

    /** 容器内由 Spring 替换为托管 codec；默认实例保证直接 new 的单测路径可用（fastjson2迁移 B1） */
    @Autowired
    private BoryJsonCodec jsonCodec = BoryJson.codec();

    /**
     * {@inheritDoc}
     * <p>
     * 本方法必须自带事务注解：它内部调用三参数版本属于<b>同类自调用</b>，不经过 Spring 代理，
     * 三参数方法上的 @Transactional 在这条调用路径上会被静默跳过。若此处漏标，
     * 流水 UPSERT 与 FOR UPDATE 会退化成两条自动提交语句，行锁不跨语句，并发取号会重号。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String generate(String businessType, Map<String, Object> context)
    {
        return generate(businessType, context, null);
    }

    /**
     * {@inheritDoc}
     * <p>
     * 事务传播为 REQUIRED：与业务保存共用事务，业务插入失败时流水分配一并回滚。
     * 编码生成日志同样在本事务内写入，失败即整体回滚（绝不发号不落日志）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String generate(String businessType, Map<String, Object> context, Long businessId)
    {
        ResolvedNumberRule resolved = ruleResolver.resolve(businessType, context);
        NumberRule rule = resolved.getRule();
        Map<String, Object> safeContext = context == null ? new HashMap<>() : context;
        LocalDate businessDate = resolveBusinessDate(safeContext);

        // 1. 原子分配流水（行锁持有到事务提交，同键并发在此串行）
        AllocatedSequence allocated = sequenceAllocator.allocate(rule, safeContext, businessDate);

        // 2. 组装渲染上下文并生成编码
        NumberRenderContext renderContext = buildRenderContext(rule, safeContext, businessDate, allocated);
        String code = codeRenderer.render(resolved, renderContext);

        // 3. 写生成日志（记录规则版本与上下文快照，供历史单据溯源）
        NumberLog numberLog = new NumberLog();
        numberLog.setRuleId(rule.getId());
        numberLog.setRuleCode(rule.getRuleCode());
        numberLog.setRuleVersion(rule.getVersion());
        numberLog.setBusinessType(rule.getBusinessType());
        numberLog.setBusinessId(businessId);
        numberLog.setBusinessCode(code);
        numberLog.setSequenceValue(allocated.getValue());
        numberLog.setSequenceKey(allocated.getSequenceKey());
        numberLog.setPeriodKey(allocated.getPeriodKey());
        numberLog.setContextSnapshot(toJson(safeContext, rule.getRuleCode(), rule.getBusinessType()));
        numberLogMapper.insert(numberLog);

        log.info("业务编码生成成功 businessType={} ruleCode={} V{} code={} sequence={}/{}",
                rule.getBusinessType(), rule.getRuleCode(), rule.getVersion(), code,
                allocated.getSequenceKey(), allocated.getValue());
        return code;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureMinimum(String businessType, Map<String, Object> context, long minimumValue)
    {
        if (minimumValue <= 0)
        {
            return;
        }
        Map<String, Object> safeContext = context == null ? new HashMap<>() : context;
        ResolvedNumberRule resolved = ruleResolver.resolve(businessType, safeContext);
        sequenceAllocator.ensureMinimum(resolved.getRule(), safeContext,
                resolveBusinessDate(safeContext), minimumValue);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String preview(String ruleCode, Map<String, Object> context)
    {
        return doPreview(ruleResolver.resolveForPreview(ruleCode), context);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String previewDraft(NumberRule rule, List<NumberRuleSegment> segments, Map<String, Object> context)
    {
        if (rule == null)
        {
            throw new ServiceException("预览规则不能为空");
        }
        if (segments == null || segments.isEmpty())
        {
            throw new ServiceException("预览规则没有编码片段");
        }
        List<NumberRuleSegment> ordered = segments.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(NumberRuleSegment::getSegmentOrder,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        return doPreview(new ResolvedNumberRule(rule, ordered), context);
    }

    /**
     * 预览实现：只读流水、不写日志、不消耗正式流水号
     */
    private String doPreview(ResolvedNumberRule resolved, Map<String, Object> context)
    {
        NumberRule rule = resolved.getRule();
        Map<String, Object> safeContext = context == null ? new HashMap<>() : context;
        LocalDate businessDate = resolveBusinessDate(safeContext);
        AllocatedSequence next = sequenceAllocator.previewNext(rule, safeContext, businessDate);
        NumberRenderContext renderContext = buildRenderContext(rule, safeContext, businessDate, next);
        // 缺失字段显示 [field] 占位符，预览不因条件未填全而中断
        renderContext.setPreviewMode(true);
        return codeRenderer.render(resolved, renderContext);
    }

    private NumberRenderContext buildRenderContext(NumberRule rule, Map<String, Object> context,
            LocalDate businessDate, AllocatedSequence allocated)
    {
        NumberRenderContext renderContext = new NumberRenderContext(rule, context, businessDate);
        renderContext.setSequenceValue(allocated.getValue());
        renderContext.setSequenceKey(allocated.getSequenceKey());
        renderContext.setPeriodKey(allocated.getPeriodKey());
        renderContext.setFormattedSequence(allocated.getFormattedValue());
        return renderContext;
    }

    /**
     * 解析业务日期：上下文未提供时取系统当天；提供时支持 LocalDate / yyyy-MM-dd 文本 / java.util.Date。
     * 显式传入非法值必须报错，静默回落系统当天会让补录历史单据拿到错误月份的编码。
     */
    private LocalDate resolveBusinessDate(Map<String, Object> context)
    {
        Object value = context.get(BUSINESS_DATE_KEY);
        if (value == null)
        {
            return LocalDate.now(BUSINESS_ZONE);
        }
        if (value instanceof LocalDate localDate)
        {
            return localDate;
        }
        if (value instanceof java.util.Date date)
        {
            return date.toInstant().atZone(BUSINESS_ZONE).toLocalDate();
        }
        if (value instanceof CharSequence text)
        {
            try
            {
                return LocalDate.parse(text.toString().trim());
            }
            catch (DateTimeParseException e)
            {
                throw new ServiceException(String.format("业务日期【%s】格式非法，应为 yyyy-MM-dd", text));
            }
        }
        throw new ServiceException(String.format("业务日期类型不支持：%s", value.getClass().getName()));
    }

    private String toJson(Map<String, Object> context, String ruleCode, String businessType)
    {
        try
        {
            return jsonCodec.toJson(context);
        }
        catch (Exception e)
        {
            // 快照失败不能阻断发号：日志正文已包含关键结果，快照仅用于辅助排障
            log.warn("业务编码上下文快照序列化失败，按空快照继续：ruleCode={}, businessType={}",
                    ruleCode, businessType, e);
            return "";
        }
    }
}
