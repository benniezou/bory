package com.bory.pm.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 预算分配维护请求：按明细整体替换其阶段/月度切片
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetAllocationSaveDTO
{
    /** 预算主档ID，由路径 /{budgetId}/allocation 回填 */
    private Long budgetId;
    /** 预算明细ID */
    @NotNull(message = "预算明细ID不能为空")
    private Long budgetItemId;
    /** 新的切片集合；空集合表示清空该明细的分配 */
    private List<@Valid PmBudgetAllocationLineDTO> lines;

    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public Long getBudgetItemId() { return budgetItemId; }
    public void setBudgetItemId(Long budgetItemId) { this.budgetItemId = budgetItemId; }
    public List<PmBudgetAllocationLineDTO> getLines() { return lines; }
    public void setLines(List<PmBudgetAllocationLineDTO> lines) { this.lines = lines; }
}
