package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.vo.PmBudgetUsageVO;

/**
 * 项目成本服务（汇率快照 / 确认 / 作废）
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmCostService
{
    /** 成本分页，beginDate/endDate 作用于 cost_date（yyyy-MM-dd） */
    IPage<PmProjectCostRecord> pageCosts(Page<PmProjectCostRecord> page, PmProjectCostRecord query,
                                         String beginDate, String endDate);

    PmProjectCostRecord getCostById(Long id);

    /** 新增成本（DRAFT）：PM_COST 取号、本位币汇率快照 */
    Long createCost(PmProjectCostRecord cost);

    /** 编辑成本：仅 DRAFT，金额/币种/日期/汇率类型变化时重取汇率快照 */
    boolean updateCost(PmProjectCostRecord cost);

    /** 确认：DRAFT → CONFIRMED，记录审核人/审核时间 */
    boolean confirmCost(Long id);

    /** 作废：DRAFT/CONFIRMED → VOID，原因写入备注 */
    boolean voidCost(Long id, String reason);

    /** 删除：仅 DRAFT */
    boolean deleteCosts(Long[] ids);

    /**
     * Q117 预算用量比对（成本录入侧软阈值提示）：累计确认成本 vs 生效预算，
     * 返回 NORMAL/WARN/OVER/UNKNOWN；本方法只读不拦截，拦截在结项检查侧执行。
     */
    PmBudgetUsageVO budgetUsage(Long projectId);
}
