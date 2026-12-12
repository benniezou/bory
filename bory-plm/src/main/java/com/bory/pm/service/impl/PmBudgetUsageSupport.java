package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.vo.PmBudgetUsageVO;
import com.bory.pm.mapper.PmProjectBudgetMapper;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.system.service.ISysConfigService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * 预算用量比对支撑（Q117 / BORY-12-0333）：结项检查与成本录入侧共用同一套
 * 「累计确认成本 vs 生效预算」口径，避免两处各算一套。
 * <p>
 * 生效预算 = 状态 ACTIVE/FROZEN/CLOSED 中 budget_version 最大的一笔（与结项
 * BUDGET_RECONCILED 项同口径）；累计确认成本 = approval_status=CONFIRMED 的
 * 成本记录 base_amount 合计（项目本位币，汇率已在成本落库时冻结）。
 * 预警阈值走 sys_config 参数 erp.pm.cost.budgetWarnRatio（百分比，缺省 90）。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmBudgetUsageSupport
{
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int USAGE_PERCENT_SCALE = 1;

    private final PmProjectBudgetMapper budgetMapper;
    private final PmProjectCostRecordMapper costRecordMapper;
    private final ISysConfigService configService;

    public PmBudgetUsageSupport(PmProjectBudgetMapper budgetMapper,
                                PmProjectCostRecordMapper costRecordMapper,
                                ISysConfigService configService)
    {
        this.budgetMapper = budgetMapper;
        this.costRecordMapper = costRecordMapper;
        this.configService = configService;
    }

    /** 最新一笔生效预算（ACTIVE/FROZEN/CLOSED，按 budget_version 倒序取第一条） */
    public PmProjectBudget latestEffectiveBudget(Long projectId)
    {
        LambdaQueryWrapper<PmProjectBudget> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBudget::getProjectId, projectId)
                .in(PmProjectBudget::getStatus, PmConstants.BUDGET_ACTIVE,
                        PmConstants.BUDGET_FROZEN, PmConstants.BUDGET_CLOSED)
                .orderByDesc(PmProjectBudget::getBudgetVersion)
                .last("LIMIT 1");
        List<PmProjectBudget> budgets = budgetMapper.selectList(wrapper);
        return budgets.isEmpty() ? null : budgets.get(0);
    }

    /** 累计确认成本（本位币口径，base_amount 合计；草稿/作废不计入） */
    public BigDecimal sumConfirmedBaseAmount(Long projectId)
    {
        QueryWrapper<PmProjectCostRecord> query = new QueryWrapper<>();
        query.select("COALESCE(SUM(base_amount), 0) AS total")
                .eq("project_id", projectId)
                .eq("approval_status", PmConstants.COST_CONFIRMED)
                .eq("is_deleted", 0);
        List<Map<String, Object>> rows = costRecordMapper.selectMaps(query);
        if (rows.isEmpty() || rows.get(0).get("total") == null)
        {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(rows.get(0).get("total").toString());
    }

    /** 超支预警阈值（百分比）：参数未配置/非法时取缺省值 90 */
    public int warnThresholdPercent()
    {
        String raw = configService.selectConfigByKey(PmConstants.CONFIG_BUDGET_WARN_RATIO);
        if (StringUtils.hasText(raw))
        {
            try
            {
                int value = Integer.parseInt(raw.trim());
                if (value >= 1 && value <= 100)
                {
                    return value;
                }
            }
            catch (NumberFormatException ignored)
            {
                // 非法配置回落缺省阈值
            }
        }
        return PmConstants.DEFAULT_BUDGET_WARN_RATIO_PERCENT;
    }

    /**
     * 评估预算用量。budget 为 null → UNKNOWN（无生效预算）；
     * 预算币种与项目本位币不一致 → UNKNOWN（跨币种不做数值比对，结项侧按拦截处理）。
     */
    public PmBudgetUsageVO evaluate(PmProject project, PmProjectBudget budget, BigDecimal confirmedCost)
    {
        PmBudgetUsageVO vo = new PmBudgetUsageVO();
        vo.setProjectId(project == null ? null : project.getId());
        vo.setBaseCurrency(baseCurrencyOf(project));
        BigDecimal cost = confirmedCost == null ? BigDecimal.ZERO : confirmedCost;
        vo.setConfirmedCostAmount(cost);
        vo.setWarnThresholdPercent(warnThresholdPercent());

        if (budget == null)
        {
            vo.setLevel(PmConstants.BUDGET_USAGE_UNKNOWN);
            vo.setMessage("项目没有生效预算，无法比对累计确认成本 " + cost.toPlainString());
            return vo;
        }
        vo.setBudgetNo(budget.getBudgetNo());
        vo.setBudgetCurrency(budget.getCurrency());
        BigDecimal amount = budget.getTotalBudgetAmount() == null
                ? BigDecimal.ZERO : budget.getTotalBudgetAmount();
        vo.setBudgetAmount(amount);

        if (!currencyMatches(budget.getCurrency(), vo.getBaseCurrency()))
        {
            vo.setLevel(PmConstants.BUDGET_USAGE_UNKNOWN);
            vo.setMessage("预算币种 " + budget.getCurrency() + " 与项目本位币 " + vo.getBaseCurrency()
                    + " 不一致，未做超支比对，累计确认成本 " + cost.toPlainString());
            return vo;
        }

        BigDecimal usagePercent = amount.signum() > 0
                ? cost.multiply(HUNDRED).divide(amount, USAGE_PERCENT_SCALE, RoundingMode.HALF_UP)
                : null;
        vo.setUsagePercent(usagePercent);

        if (cost.compareTo(amount) > 0)
        {
            vo.setLevel(PmConstants.BUDGET_USAGE_OVER);
            vo.setMessage("累计确认成本 " + cost.toPlainString() + " 已超出预算总额 "
                    + amount.toPlainString() + "（超支 " + cost.subtract(amount).toPlainString()
                    + "），结项将被拦截");
            return vo;
        }
        int threshold = vo.getWarnThresholdPercent();
        if (usagePercent != null && usagePercent.compareTo(new BigDecimal(threshold)) >= 0)
        {
            vo.setLevel(PmConstants.BUDGET_USAGE_WARN);
            vo.setMessage("累计确认成本 " + cost.toPlainString() + " 已达预算总额 "
                    + amount.toPlainString() + " 的 " + usagePercent.toPlainString()
                    + "%（超支预警阈值 " + threshold + "%）");
            return vo;
        }
        vo.setLevel(PmConstants.BUDGET_USAGE_NORMAL);
        vo.setMessage("累计确认成本 " + cost.toPlainString() + "，预算总额 " + amount.toPlainString()
                + (usagePercent == null ? "" : "，执行率 " + usagePercent.toPlainString() + "%"));
        return vo;
    }

    /** 生效预算 + 累计确认成本一次算齐，供调用方直接消费 */
    public PmBudgetUsageVO evaluateForProject(PmProject project)
    {
        PmProjectBudget budget = latestEffectiveBudget(project.getId());
        return evaluate(project, budget, sumConfirmedBaseAmount(project.getId()));
    }

    private boolean currencyMatches(String budgetCurrency, String baseCurrency)
    {
        if (!StringUtils.hasText(budgetCurrency))
        {
            return true;
        }
        return budgetCurrency.equalsIgnoreCase(baseCurrency);
    }

    private String baseCurrencyOf(PmProject project)
    {
        if (project != null && StringUtils.hasText(project.getBaseCurrency()))
        {
            return project.getBaseCurrency();
        }
        return "CNY";
    }
}
