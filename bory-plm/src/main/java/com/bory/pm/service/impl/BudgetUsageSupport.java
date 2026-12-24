package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.ProjectBudget;
import com.bory.pm.domain.ProjectCostRecord;
import com.bory.pm.domain.vo.BudgetUsageVO;
import com.bory.pm.mapper.ProjectBudgetMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.system.service.IConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
public class BudgetUsageSupport
{
    private static final Logger log = LoggerFactory.getLogger(BudgetUsageSupport.class);

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int USAGE_PERCENT_SCALE = 1;

    private final ProjectBudgetMapper budgetMapper;
    private final ProjectCostRecordMapper costRecordMapper;
    private final IConfigService configService;

    public BudgetUsageSupport(ProjectBudgetMapper budgetMapper,
                                ProjectCostRecordMapper costRecordMapper,
                                IConfigService configService)
    {
        this.budgetMapper = budgetMapper;
        this.costRecordMapper = costRecordMapper;
        this.configService = configService;
    }

    /** 最新一笔生效预算（ACTIVE/FROZEN/CLOSED，按 budget_version 倒序取第一条） */
    public ProjectBudget latestEffectiveBudget(Long projectId)
    {
        LambdaQueryWrapper<ProjectBudget> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectBudget::getProjectId, projectId)
                .in(ProjectBudget::getStatus, ProjectConstants.BUDGET_ACTIVE,
                        ProjectConstants.BUDGET_FROZEN, ProjectConstants.BUDGET_CLOSED)
                .orderByDesc(ProjectBudget::getBudgetVersion)
                .last("LIMIT 1");
        List<ProjectBudget> budgets = budgetMapper.selectList(wrapper);
        return budgets.isEmpty() ? null : budgets.get(0);
    }

    /** 累计确认成本（本位币口径，base_amount 合计；草稿/作废不计入） */
    public BigDecimal sumConfirmedBaseAmount(Long projectId)
    {
        QueryWrapper<ProjectCostRecord> query = new QueryWrapper<>();
        query.select("COALESCE(SUM(base_amount), 0) AS total")
                .eq("project_id", projectId)
                .eq("approval_status", ProjectConstants.COST_CONFIRMED)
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
        String raw = configService.selectConfigByKey(ProjectConstants.CONFIG_BUDGET_WARN_RATIO);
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
            catch (NumberFormatException e)
            {
                // 非法配置回落缺省阈值
                log.warn("预算预警比例配置非法，回落默认阈值：raw={}, defaultPercent={}",
                        raw, ProjectConstants.DEFAULT_BUDGET_WARN_RATIO_PERCENT, e);
            }
        }
        return ProjectConstants.DEFAULT_BUDGET_WARN_RATIO_PERCENT;
    }

    /**
     * 评估预算用量。budget 为 null → UNKNOWN（无生效预算）；
     * 预算币种与项目本位币不一致 → UNKNOWN（跨币种不做数值比对，结项侧按拦截处理）。
     */
    public BudgetUsageVO evaluate(Project project, ProjectBudget budget, BigDecimal confirmedCost)
    {
        BudgetUsageVO vo = new BudgetUsageVO();
        vo.setProjectId(project == null ? null : project.getId());
        vo.setBaseCurrency(baseCurrencyOf(project));
        BigDecimal cost = confirmedCost == null ? BigDecimal.ZERO : confirmedCost;
        vo.setConfirmedCostAmount(cost);
        vo.setWarnThresholdPercent(warnThresholdPercent());

        if (budget == null)
        {
            vo.setLevel(ProjectConstants.BUDGET_USAGE_UNKNOWN);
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
            vo.setLevel(ProjectConstants.BUDGET_USAGE_UNKNOWN);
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
            vo.setLevel(ProjectConstants.BUDGET_USAGE_OVER);
            vo.setMessage("累计确认成本 " + cost.toPlainString() + " 已超出预算总额 "
                    + amount.toPlainString() + "（超支 " + cost.subtract(amount).toPlainString()
                    + "），结项将被拦截");
            return vo;
        }
        int threshold = vo.getWarnThresholdPercent();
        if (usagePercent != null && usagePercent.compareTo(new BigDecimal(threshold)) >= 0)
        {
            vo.setLevel(ProjectConstants.BUDGET_USAGE_WARN);
            vo.setMessage("累计确认成本 " + cost.toPlainString() + " 已达预算总额 "
                    + amount.toPlainString() + " 的 " + usagePercent.toPlainString()
                    + "%（超支预警阈值 " + threshold + "%）");
            return vo;
        }
        vo.setLevel(ProjectConstants.BUDGET_USAGE_NORMAL);
        vo.setMessage("累计确认成本 " + cost.toPlainString() + "，预算总额 " + amount.toPlainString()
                + (usagePercent == null ? "" : "，执行率 " + usagePercent.toPlainString() + "%"));
        return vo;
    }

    /** 生效预算 + 累计确认成本一次算齐，供调用方直接消费 */
    public BudgetUsageVO evaluateForProject(Project project)
    {
        ProjectBudget budget = latestEffectiveBudget(project.getId());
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

    private String baseCurrencyOf(Project project)
    {
        if (project != null && StringUtils.hasText(project.getBaseCurrency()))
        {
            return project.getBaseCurrency();
        }
        return "CNY";
    }
}
