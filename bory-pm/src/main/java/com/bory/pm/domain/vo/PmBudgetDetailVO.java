package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectBudgetAllocation;
import com.bory.pm.domain.PmProjectBudgetItem;
import java.util.List;

/**
 * 预算详情（主档 + 明细 + 阶段/月度分配）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetDetailVO
{
    private PmProjectBudget budget;
    private List<PmProjectBudgetItem> items;
    private List<PmProjectBudgetAllocation> allocations;

    public PmProjectBudget getBudget() { return budget; }
    public void setBudget(PmProjectBudget budget) { this.budget = budget; }
    public List<PmProjectBudgetItem> getItems() { return items; }
    public void setItems(List<PmProjectBudgetItem> items) { this.items = items; }
    public List<PmProjectBudgetAllocation> getAllocations() { return allocations; }
    public void setAllocations(List<PmProjectBudgetAllocation> allocations) { this.allocations = allocations; }
}
