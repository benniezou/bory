package com.bory.pm.domain.vo;

import com.bory.pm.domain.ProjectBudget;
import com.bory.pm.domain.ProjectBudgetAllocation;
import com.bory.pm.domain.ProjectBudgetItem;
import java.util.List;

/**
 * 预算详情（主档 + 明细 + 阶段/月度分配）
 *
 * @author bory
 * @date 2026-12-08
 */
public class BudgetDetailVO
{
    private ProjectBudget budget;
    private List<ProjectBudgetItem> items;
    private List<ProjectBudgetAllocation> allocations;

    public ProjectBudget getBudget() { return budget; }
    public void setBudget(ProjectBudget budget) { this.budget = budget; }
    public List<ProjectBudgetItem> getItems() { return items; }
    public void setItems(List<ProjectBudgetItem> items) { this.items = items; }
    public List<ProjectBudgetAllocation> getAllocations() { return allocations; }
    public void setAllocations(List<ProjectBudgetAllocation> allocations) { this.allocations = allocations; }
}
