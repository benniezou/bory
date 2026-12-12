package com.bory.system.number.engine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberSequence;
import com.bory.system.number.dto.NumberScopeFields;
import com.bory.system.number.enums.NumberResetType;
import com.bory.system.number.enums.NumberSequenceScope;
import com.bory.system.number.mapper.SysNumberSequenceMapper;

/**
 * 流水号分配器（§6.3 第 5 步 / §6.4 并发控制）
 * <p>
 * 周期键只由重置周期推导；流水范围键由范围类型或 scope_fields 规范化生成。
 * 分配使用 INSERT ... ON DUPLICATE KEY UPDATE 原子递增，禁止 SELECT MAX()，
 * 同一 (rule_id, sequence_key, period_key) 的并发请求在行锁上串行。
 *
 * @author bory
 */
@Component
public class NumberSequenceAllocator
{
    /** 流水位数上限：Long 19 位留一位余量 */
    private static final int MAX_SEQUENCE_LENGTH = 18;

    private static final String GLOBAL_KEY = "GLOBAL";

    @Autowired
    private SysNumberSequenceMapper sequenceMapper;

    /**
     * 正式分配（必须在事务内调用；行锁持有到事务提交）
     */
    public AllocatedSequence allocate(SysNumberRule rule, Map<String, Object> context, LocalDate businessDate)
    {
        NumberResetType resetType = requireResetType(rule);
        String periodKey = resetType.periodKey(businessDate);
        String sequenceKey = resolveSequenceKey(rule, context);
        long startValue = requireStartValue(rule);
        int step = requireStep(rule);

        // 原子分配：首次插入即分配 startValue，后续 current_value + step
        sequenceMapper.insertOrIncrement(IdWorker.getId(), rule.getId(), sequenceKey, periodKey, startValue, step);
        SysNumberSequence row = sequenceMapper.selectForUpdate(rule.getId(), sequenceKey, periodKey);
        if (row == null || row.getCurrentValue() == null)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水行读取失败", rule.getRuleCode()));
        }
        long value = row.getCurrentValue().longValue();
        checkMax(rule, value);
        return new AllocatedSequence(value, formatSerial(rule, value), sequenceKey, periodKey);
    }

    /**
     * 抬升流水下界：存量单号由迁移/手工导入产生、序列落后时，先对齐再分配，
     * 避免生成已存在的业务编码。仅抬升不降低；不分配流水、不写生成日志。
     */
    public void ensureMinimum(SysNumberRule rule, Map<String, Object> context, LocalDate businessDate,
            long minimumValue)
    {
        if (minimumValue < 1)
        {
            return;
        }
        NumberResetType resetType = requireResetType(rule);
        String periodKey = resetType.periodKey(businessDate);
        String sequenceKey = resolveSequenceKey(rule, context);
        long startValue = requireStartValue(rule);
        long target = Math.max(startValue, minimumValue);
        sequenceMapper.raiseToAtLeast(IdWorker.getId(), rule.getId(), sequenceKey, periodKey, target);
    }

    /**
     * 预览下一个流水值（不锁行、不递增）；
     * 预览对缺失的范围字段宽容处理为 [field] 占位符，因此取不到历史行，回落起始值
     */
    public AllocatedSequence previewNext(SysNumberRule rule, Map<String, Object> context, LocalDate businessDate)
    {
        NumberResetType resetType = requireResetType(rule);
        String periodKey = resetType.periodKey(businessDate);
        String sequenceKey = resolveSequenceKey(rule, context, true);
        long startValue = requireStartValue(rule);
        int step = requireStep(rule);

        SysNumberSequence row = sequenceMapper.selectByKey(rule.getId(), sequenceKey, periodKey);
        long nextValue = row == null || row.getCurrentValue() == null
                ? startValue
                : row.getCurrentValue().longValue() + step;
        return new AllocatedSequence(nextValue, formatSerial(rule, nextValue), sequenceKey, periodKey);
    }

    /**
     * 解析流水范围键：字段按名称排序后拼成 field=value 串，值做字符白名单清洗，
     * 防止分隔符注入导致不同范围串键
     */
    public String resolveSequenceKey(SysNumberRule rule, Map<String, Object> context)
    {
        return resolveSequenceKey(rule, context, false);
    }

    private String resolveSequenceKey(SysNumberRule rule, Map<String, Object> context, boolean lenient)
    {
        List<String> fields = resolveScopeFields(rule);
        if (fields.isEmpty())
        {
            return GLOBAL_KEY;
        }
        List<String> parts = new ArrayList<>();
        for (String field : fields)
        {
            Object raw = context == null ? null : context.get(field);
            String value = raw == null ? null : String.valueOf(raw).trim();
            if (StringUtils.isEmpty(value))
            {
                if (!lenient)
                {
                    throw new ServiceException(String.format("编码规则【%s】按字段【%s】隔离流水，但上下文缺少该值",
                            rule.getRuleCode(), field));
                }
                value = "[" + field + "]";
            }
            parts.add(field + "=" + value.replaceAll("[^\\p{L}\\p{N}_.:-]", "_"));
        }
        return String.join("|", parts);
    }

    /**
     * 解析参与流水隔离的字段：scope_fields 优先，否则按范围类型取默认字段
     */
    public List<String> resolveScopeFields(SysNumberRule rule)
    {
        NumberSequenceScope scope = NumberSequenceScope.fromCode(rule.getSequenceScope());
        if (scope == null)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水范围【%s】非法",
                    rule.getRuleCode(), rule.getSequenceScope()));
        }
        if (scope == NumberSequenceScope.GLOBAL)
        {
            return List.of();
        }
        List<String> configured = parseScopeFields(rule.getScopeFields());
        if (!configured.isEmpty())
        {
            return configured.stream().sorted().distinct().toList();
        }
        if (scope == NumberSequenceScope.CUSTOM)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水范围为 CUSTOM，但未配置 scope_fields",
                    rule.getRuleCode()));
        }
        return List.of(scope.getDefaultField());
    }

    /**
     * 流水补零与溢出处理：长度不足补零；超出按 overflow_policy 报错或直接扩位
     */
    public String formatSerial(SysNumberRule rule, long value)
    {
        int length = rule.getSequenceLength() == null ? 4 : rule.getSequenceLength().intValue();
        if (length < 1 || length > MAX_SEQUENCE_LENGTH)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水位数【%s】非法，允许 1~%d",
                    rule.getRuleCode(), rule.getSequenceLength(), MAX_SEQUENCE_LENGTH));
        }
        String serial = StringUtils.leftPad(String.valueOf(value), length, '0');
        if (serial.length() > length)
        {
            boolean expand = "EXPAND".equalsIgnoreCase(StringUtils.trimToEmpty(rule.getOverflowPolicy()));
            if (!expand)
            {
                throw new ServiceException(String.format("编码规则【%s】在当前周期内的流水号已用满 %d 位",
                        rule.getRuleCode(), length));
            }
        }
        return serial;
    }

    private List<String> parseScopeFields(String json)
    {
        if (StringUtils.isBlank(json))
        {
            return List.of();
        }
        try
        {
            NumberScopeFields scopeFields = JSON.parseObject(json, NumberScopeFields.class);
            if (scopeFields == null || scopeFields.getFields() == null)
            {
                return List.of();
            }
            return scopeFields.getFields().stream()
                    .filter(field -> StringUtils.isNotEmpty(field))
                    .map(String::trim)
                    .toList();
        }
        catch (Exception e)
        {
            throw new ServiceException("流水范围字段配置不是合法的 JSON：" + e.getMessage());
        }
    }

    private void checkMax(SysNumberRule rule, long value)
    {
        if (rule.getSequenceMax() != null && value > rule.getSequenceMax().longValue())
        {
            throw new ServiceException(String.format("编码规则【%s】的流水号已超过上限 %d",
                    rule.getRuleCode(), rule.getSequenceMax()));
        }
    }

    private NumberResetType requireResetType(SysNumberRule rule)
    {
        NumberResetType resetType = NumberResetType.fromCode(rule.getResetType());
        if (resetType == null)
        {
            throw new ServiceException(String.format("编码规则【%s】的重置周期【%s】非法，仅支持 NEVER/DAILY/MONTHLY/YEARLY",
                    rule.getRuleCode(), rule.getResetType()));
        }
        return resetType;
    }

    private long requireStartValue(SysNumberRule rule)
    {
        if (rule.getSequenceStart() == null || rule.getSequenceStart().longValue() < 1)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水起始值【%s】非法，必须 >= 1",
                    rule.getRuleCode(), rule.getSequenceStart()));
        }
        return rule.getSequenceStart().longValue();
    }

    private int requireStep(SysNumberRule rule)
    {
        if (rule.getSequenceStep() == null || rule.getSequenceStep().intValue() < 1)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水步长【%s】非法，必须 >= 1",
                    rule.getRuleCode(), rule.getSequenceStep()));
        }
        return rule.getSequenceStep().intValue();
    }
}
