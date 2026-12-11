package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.domain.FmGlVoucherRule;
import com.bory.fms.domain.FmGlVoucherSource;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.FmsBaseEntity;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.mapper.FmGlVoucherRuleMapper;
import com.bory.fms.mapper.FmGlVoucherSourceMapper;
import com.bory.fms.mapper.FmGlVoucherTemplateMapper;
import com.bory.fms.service.IFmPeriodService;
import com.bory.fms.service.IFmVoucherGenerateService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import com.bory.fms.support.SafeAmountExpression;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 凭证自动生成：业务单据 → 启用模板（sourceSystem + sourceType）→ 逐规则取数 → 草稿凭证。
 * <p>
 * 与手工录入（FmVoucherServiceImpl#save）保持同一套口径：期间必须 OPEN、科目必须存在且
 * 启用/末级、借贷本位币合计必须相等、凭证号走 BusinessNumberService（FM_VOUCHER）、
 * 审计列用 FmsAuditSupport。生成结果为 DRAFT，审核/过账仍由既有凭证服务负责。
 * <p>
 * 幂等键 sourceKey 默认为 {@code sourceSystem:sourceType:sourceNo}：先查 fm_gl_voucher_source，
 * 命中直接返回已关联凭证ID；并发竞态由唯一键 uk_voucher_source_key 兜底（撞键时整笔事务回滚，
 * 调用方重试即命中幂等分支，不会留下半张凭证）。
 */
@Service
public class FmVoucherGenerateServiceImpl implements IFmVoucherGenerateService
{
    private static final String SOURCE_KEY_SEPARATOR = ":";
    private static final int SUMMARY_MAX_LENGTH = 500;
    private static final int SOURCE_KEY_MAX_LENGTH = 180;
    private static final Pattern SUMMARY_PLACEHOLDER = Pattern.compile("\\{([A-Za-z_][A-Za-z0-9_]*)\\}");

    private final FmGlVoucherTemplateMapper templateMapper;
    private final FmGlVoucherRuleMapper ruleMapper;
    private final FmGlSubjectMapper subjectMapper;
    private final FmCashFlowItemMapper cashFlowItemMapper;
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlVoucherLineMapper lineMapper;
    private final FmGlVoucherSourceMapper sourceMapper;
    private final IFmPeriodService periodService;
    private final BusinessNumberService businessNumberService;

    public FmVoucherGenerateServiceImpl(FmGlVoucherTemplateMapper templateMapper,
            FmGlVoucherRuleMapper ruleMapper, FmGlSubjectMapper subjectMapper,
            FmCashFlowItemMapper cashFlowItemMapper, FmGlVoucherMapper voucherMapper,
            FmGlVoucherLineMapper lineMapper, FmGlVoucherSourceMapper sourceMapper,
            IFmPeriodService periodService, BusinessNumberService businessNumberService)
    {
        this.templateMapper = templateMapper;
        this.ruleMapper = ruleMapper;
        this.subjectMapper = subjectMapper;
        this.cashFlowItemMapper = cashFlowItemMapper;
        this.voucherMapper = voucherMapper;
        this.lineMapper = lineMapper;
        this.sourceMapper = sourceMapper;
        this.periodService = periodService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long generate(VoucherGenerateCommand command)
    {
        validate(command);
        String sourceKey = resolveSourceKey(command);
        Long existingVoucherId = findVoucherIdBySourceKey(sourceKey);
        if (existingVoucherId != null)
        {
            return existingVoucherId;
        }

        FmGlVoucherTemplate template = requireTemplate(command.getSourceSystem().trim(),
                command.getSourceType().trim());
        List<FmGlVoucherRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<FmGlVoucherRule>()
                .eq(FmGlVoucherRule::getTemplateId, template.getId())
                .orderByAsc(FmGlVoucherRule::getLineNo));
        if (rules.isEmpty())
        {
            throw new ServiceException(String.format("凭证模板【%s】没有配置分录规则", template.getTemplateCode()));
        }

        FmGlPeriod period = resolvePeriod(command);
        Map<String, BigDecimal> variables = command.getVariables() == null
                ? Map.of() : command.getVariables();
        Map<Long, FmGlSubject> subjects = loadSubjects(rules);
        Map<Long, FmCashFlowItem> cashFlowItems = loadCashFlowItems(rules);
        String headerSummary = buildHeaderSummary(command, template);
        List<FmGlVoucherLine> lines = buildLines(rules, subjects, cashFlowItems, variables, headerSummary,
                command.getOperator());
        if (lines.isEmpty())
        {
            throw new ServiceException(String.format("凭证模板【%s】取数结果全部为 0，未生成任何分录",
                    template.getTemplateCode()));
        }
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        for (FmGlVoucherLine line : lines)
        {
            totalDebit = AmountUtils.add(totalDebit, line.getDebitAmount());
            totalCredit = AmountUtils.add(totalCredit, line.getCreditAmount());
        }
        if (!AmountUtils.equals(totalDebit, totalCredit))
        {
            throw new ServiceException(String.format("凭证模板【%s】生成的借贷合计不相等：借方 %s，贷方 %s",
                    template.getTemplateCode(), totalDebit.toPlainString(), totalCredit.toPlainString()));
        }

        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", command.getVoucherDate());
        String voucherNo = businessNumberService.generate(FmsConstants.NUMBER_VOUCHER, numberContext);

        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setVoucherNo(voucherNo);
        voucher.setVoucherDate(command.getVoucherDate());
        voucher.setPeriodId(period.getId());
        voucher.setVoucherType(FmsConstants.VOUCHER_TYPE_GENERAL);
        voucher.setSourceType(command.getSourceType().trim());
        voucher.setSourceId(command.getSourceId());
        voucher.setSummary(headerSummary);
        voucher.setTotalDebit(AmountUtils.scale(totalDebit));
        voucher.setTotalCredit(AmountUtils.scale(totalCredit));
        voucher.setStatus(FmsConstants.VOUCHER_DRAFT);
        voucher.setIsDeleted(0);
        applyOperator(voucher, command.getOperator());
        FmsAuditSupport.stampCreate(voucher);
        voucherMapper.insert(voucher);

        for (FmGlVoucherLine line : lines)
        {
            line.setVoucherId(voucher.getId());
            lineMapper.insert(line);
        }
        insertSource(voucher.getId(), sourceKey, command);
        return voucher.getId();
    }

    @Override
    public String resolveSourceKey(VoucherGenerateCommand command)
    {
        if (command == null || StringUtils.isEmpty(command.getSourceSystem())
                || StringUtils.isEmpty(command.getSourceType())
                || StringUtils.isEmpty(command.getSourceNo()))
        {
            throw new ServiceException("自动凭证缺少来源系统、来源类型或来源单号，无法计算来源唯一键");
        }
        String sourceKey = command.getSourceSystem().trim() + SOURCE_KEY_SEPARATOR
                + command.getSourceType().trim() + SOURCE_KEY_SEPARATOR + command.getSourceNo().trim();
        if (sourceKey.length() > SOURCE_KEY_MAX_LENGTH)
        {
            throw new ServiceException(String.format("来源唯一键【%s】超过 %d 个字符，请缩短来源单号",
                    sourceKey, SOURCE_KEY_MAX_LENGTH));
        }
        return sourceKey;
    }

    private void validate(VoucherGenerateCommand command)
    {
        if (command == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (command.getVoucherDate() == null)
        {
            throw new ServiceException("凭证日期不能为空");
        }
        if (StringUtils.isEmpty(command.getSourceSystem()))
        {
            throw new ServiceException("来源系统不能为空");
        }
        if (StringUtils.isEmpty(command.getSourceType()))
        {
            throw new ServiceException("来源业务类型不能为空");
        }
        if (command.getSourceId() == null)
        {
            throw new ServiceException("来源单据ID不能为空");
        }
        if (StringUtils.isEmpty(command.getSourceNo()))
        {
            throw new ServiceException("来源单据编号不能为空");
        }
        if (command.getSummary() != null && command.getSummary().length() > SUMMARY_MAX_LENGTH)
        {
            throw new ServiceException(String.format("凭证摘要不能超过 %d 字", SUMMARY_MAX_LENGTH));
        }
    }

    private Long findVoucherIdBySourceKey(String sourceKey)
    {
        FmGlVoucherSource existing = sourceMapper.selectOne(new LambdaQueryWrapper<FmGlVoucherSource>()
                .eq(FmGlVoucherSource::getSourceKey, sourceKey)
                .last("LIMIT 1"));
        return existing == null ? null : existing.getVoucherId();
    }

    /** 启用模板按 templateCode 升序取第一条：同一来源类型命中多模板时取编码最小者，保证结果确定 */
    private FmGlVoucherTemplate requireTemplate(String sourceSystem, String sourceType)
    {
        List<FmGlVoucherTemplate> templates = templateMapper.selectList(
                new LambdaQueryWrapper<FmGlVoucherTemplate>()
                        .eq(FmGlVoucherTemplate::getSourceSystem, sourceSystem)
                        .eq(FmGlVoucherTemplate::getSourceType, sourceType)
                        .eq(FmGlVoucherTemplate::getEnabled, 1)
                        .orderByAsc(FmGlVoucherTemplate::getTemplateCode));
        if (templates.isEmpty())
        {
            throw new ServiceException(String.format("来源单据类型 %s:%s 未配置启用的凭证模板",
                    sourceSystem, sourceType));
        }
        return templates.get(0);
    }

    private FmGlPeriod resolvePeriod(VoucherGenerateCommand command)
    {
        FmGlPeriod period;
        if (command.getPeriodId() == null)
        {
            // 与手工录入一致：按凭证日期落在 fm_gl_period 起止区间内定位期间
            period = periodService.findByDate(command.getVoucherDate());
        }
        else
        {
            period = periodService.selectById(command.getPeriodId());
            if (period.getStartDate() != null && period.getEndDate() != null
                    && (command.getVoucherDate().isBefore(period.getStartDate())
                            || command.getVoucherDate().isAfter(period.getEndDate())))
            {
                throw new ServiceException(String.format("凭证日期 %s 不在会计期间 %s 内",
                        command.getVoucherDate(), FmsPeriodUtils.label(period)));
            }
        }
        if (!FmsConstants.PERIOD_OPEN.equals(period.getPeriodStatus()))
        {
            throw new ServiceException(String.format("会计期间 %s 当前状态为 %s，不能录入凭证",
                    FmsPeriodUtils.label(period), period.getPeriodStatus()));
        }
        return period;
    }

    /** 批量取科目并校验存在/启用/末级，口径与手工录入 prepareLines 相同 */
    private Map<Long, FmGlSubject> loadSubjects(List<FmGlVoucherRule> rules)
    {
        Set<Long> subjectIds = new HashSet<>();
        for (FmGlVoucherRule rule : rules)
        {
            if (rule.getSubjectId() == null)
            {
                throw new ServiceException(String.format("模板第 %s 行科目不能为空", rule.getLineNo()));
            }
            subjectIds.add(rule.getSubjectId());
        }
        Map<Long, FmGlSubject> subjects = new HashMap<>();
        for (FmGlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        for (FmGlVoucherRule rule : rules)
        {
            FmGlSubject subject = subjects.get(rule.getSubjectId());
            if (subject == null)
            {
                throw new ServiceException(String.format("模板第 %s 行科目不存在", rule.getLineNo()));
            }
            if (!Integer.valueOf(1).equals(subject.getEnabled()))
            {
                throw new ServiceException(String.format("科目【%s %s】已停用",
                        subject.getSubjectCode(), subject.getSubjectName()));
            }
            if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
            {
                throw new ServiceException(String.format("科目【%s %s】不是末级科目",
                        subject.getSubjectCode(), subject.getSubjectName()));
            }
        }
        return subjects;
    }

    /** 批量取模板规则配置的现金流量项目；未配置的规则不参与查询 */
    private Map<Long, FmCashFlowItem> loadCashFlowItems(List<FmGlVoucherRule> rules)
    {
        Set<Long> itemIds = new HashSet<>();
        for (FmGlVoucherRule rule : rules)
        {
            if (rule.getCashFlowItemId() != null)
            {
                itemIds.add(rule.getCashFlowItemId());
            }
        }
        Map<Long, FmCashFlowItem> items = new HashMap<>();
        if (itemIds.isEmpty())
        {
            return items;
        }
        for (FmCashFlowItem item : cashFlowItemMapper.selectBatchIds(itemIds))
        {
            items.put(item.getId(), item);
        }
        return items;
    }

    private List<FmGlVoucherLine> buildLines(List<FmGlVoucherRule> rules,
            Map<Long, FmGlSubject> subjects, Map<Long, FmCashFlowItem> cashFlowItems,
            Map<String, BigDecimal> variables, String headerSummary, String operator)
    {
        List<FmGlVoucherLine> lines = new ArrayList<>();
        int lineNo = 0;
        for (FmGlVoucherRule rule : rules)
        {
            boolean debit;
            if (FmsConstants.DIRECTION_DEBIT.equals(rule.getDirection()))
            {
                debit = true;
            }
            else if (FmsConstants.DIRECTION_CREDIT.equals(rule.getDirection()))
            {
                debit = false;
            }
            else
            {
                throw new ServiceException(String.format("模板第 %s 行方向【%s】不合法，只能是 DEBIT 或 CREDIT",
                        rule.getLineNo(), rule.getDirection()));
            }
            BigDecimal amount = SafeAmountExpression.evaluate(rule.getAmountExpression(), variables);
            if (amount.signum() < 0)
            {
                throw new ServiceException(String.format("模板第 %s 行取数结果为负数（%s），请检查取数表达式或方向配置",
                        rule.getLineNo(), amount.toPlainString()));
            }
            if (amount.signum() == 0)
            {
                // 金额为 0 的规则行不生成分录；输出行号连续重排，避免留下空行
                continue;
            }
            FmGlSubject subject = subjects.get(rule.getSubjectId());
            if (Integer.valueOf(1).equals(subject.getCashFlowCheck()) && rule.getCashFlowItemId() == null)
            {
                throw new ServiceException(String.format(
                        "模板第 %s 行科目【%s %s】需要指定现金流量项目，请在模板规则中配置",
                        rule.getLineNo(), subject.getSubjectCode(), subject.getSubjectName()));
            }
            if (rule.getCashFlowItemId() != null)
            {
                FmCashFlowItem cashFlowItem = cashFlowItems.get(rule.getCashFlowItemId());
                if (cashFlowItem == null)
                {
                    throw new ServiceException(String.format("模板第 %s 行现金流量项目不存在", rule.getLineNo()));
                }
                if (!Integer.valueOf(1).equals(cashFlowItem.getEnabled()))
                {
                    throw new ServiceException(String.format("模板第 %s 行现金流量项目【%s】已停用",
                            rule.getLineNo(), cashFlowItem.getItemName()));
                }
            }
            String summary = renderSummary(rule.getSummaryTemplate(), variables);
            if (StringUtils.isEmpty(summary))
            {
                summary = headerSummary;
            }
            lineNo++;
            FmGlVoucherLine line = new FmGlVoucherLine();
            line.setLineNo(lineNo);
            line.setSubjectId(subject.getId());
            line.setSummary(truncate(summary, SUMMARY_MAX_LENGTH));
            line.setCurrencyCode(FmsConstants.CURRENCY_CNY);
            line.setExchangeRate(BigDecimal.ONE);
            line.setDebitAmount(debit ? amount : AmountUtils.scale(BigDecimal.ZERO));
            line.setCreditAmount(debit ? AmountUtils.scale(BigDecimal.ZERO) : amount);
            line.setLocalDebitAmount(line.getDebitAmount());
            line.setLocalCreditAmount(line.getCreditAmount());
            line.setCashFlowItemId(rule.getCashFlowItemId());
            line.setIsDeleted(0);
            applyOperator(line, operator);
            FmsAuditSupport.stampCreate(line);
            lines.add(line);
        }
        return lines;
    }

    private String buildHeaderSummary(VoucherGenerateCommand command, FmGlVoucherTemplate template)
    {
        if (StringUtils.isNotEmpty(command.getSummary()))
        {
            return truncate(command.getSummary().trim(), SUMMARY_MAX_LENGTH);
        }
        return truncate(template.getTemplateName() + " " + command.getSourceNo().trim(), SUMMARY_MAX_LENGTH);
    }

    /**
     * 摘要模板占位替换：{var} 替换为对应金额（去掉多余尾零）；占位变量不在 variables 中时
     * 原样保留 {var}，便于业务在草稿阶段人工补摘要，不因展示性占位阻断凭证生成。
     */
    private String renderSummary(String summaryTemplate, Map<String, BigDecimal> variables)
    {
        if (StringUtils.isEmpty(summaryTemplate))
        {
            return null;
        }
        Matcher matcher = SUMMARY_PLACEHOLDER.matcher(summaryTemplate);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find())
        {
            BigDecimal value = variables.get(matcher.group(1));
            String replacement = value == null ? matcher.group(0) : formatAmount(value);
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }

    private String formatAmount(BigDecimal value)
    {
        return value.stripTrailingZeros().toPlainString();
    }

    private void insertSource(Long voucherId, String sourceKey, VoucherGenerateCommand command)
    {
        FmGlVoucherSource source = new FmGlVoucherSource();
        source.setVoucherId(voucherId);
        source.setSourceSystem(command.getSourceSystem().trim());
        source.setSourceType(command.getSourceType().trim());
        source.setSourceId(command.getSourceId());
        source.setSourceNo(command.getSourceNo().trim());
        source.setSourceKey(sourceKey);
        source.setIsDeleted(0);
        applyOperator(source, command.getOperator());
        FmsAuditSupport.stampCreate(source);
        sourceMapper.insert(source);
    }

    /** 内部调用可显式传操作人（无登录态的定时任务）；为空时由 FmsAuditSupport 回落登录态/system */
    private void applyOperator(FmsBaseEntity entity, String operator)
    {
        if (StringUtils.isEmpty(operator))
        {
            return;
        }
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setUpdateByName(operator);
    }

    private String truncate(String text, int maxLength)
    {
        if (text == null || text.length() <= maxLength)
        {
            return text;
        }
        return text.substring(0, maxLength);
    }
}
