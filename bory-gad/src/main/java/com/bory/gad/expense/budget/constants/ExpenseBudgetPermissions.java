package com.bory.gad.expense.budget.constants;

/** GAD-10 批次8B 行政费用预算权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 6 个）。 */
public final class ExpenseBudgetPermissions {

    public static final String LIST = "gad:expense:budget:list";
    public static final String QUERY = "gad:expense:budget:query";
    public static final String ADD = "gad:expense:budget:add";
    public static final String EDIT = "gad:expense:budget:edit";
    public static final String STATUS = "gad:expense:budget:status";
    public static final String RECALC = "gad:expense:budget:recalc";

    private ExpenseBudgetPermissions() {
    }
}
