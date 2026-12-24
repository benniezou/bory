package com.bory.gad.expense.budget.constants;

/** GAD-10 批次8B 预算流水权限码（与菜单 SQL 20261217_gad10_allocation_budget_menu.sql 一一对应，共 3 个）。 */
public final class ExpenseBudgetTransactionPermissions {

    public static final String LIST = "gad:expense:budget-transaction:list";
    public static final String QUERY = "gad:expense:budget-transaction:query";
    public static final String ADD = "gad:expense:budget-transaction:add";

    private ExpenseBudgetTransactionPermissions() {
    }
}
