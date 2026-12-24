package com.bory.gad.expense.budget.constants;

/** GAD-10 批次8B 预算调整权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 6 个）。 */
public final class ExpenseBudgetAdjustmentPermissions {

    public static final String LIST = "gad:expense:budget-adjustment:list";
    public static final String QUERY = "gad:expense:budget-adjustment:query";
    public static final String ADD = "gad:expense:budget-adjustment:add";
    public static final String EDIT = "gad:expense:budget-adjustment:edit";
    public static final String CONFIRM = "gad:expense:budget-adjustment:confirm";
    public static final String CANCEL = "gad:expense:budget-adjustment:cancel";

    private ExpenseBudgetAdjustmentPermissions() {
    }
}
