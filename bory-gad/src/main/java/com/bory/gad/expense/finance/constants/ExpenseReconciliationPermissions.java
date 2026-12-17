package com.bory.gad.expense.finance.constants;

/** GAD-10 批次8C 财务对账记录权限码（与菜单 SQL 20261217_gad10_finance_menu.sql 一一对应，共 5 个）。 */
public final class ExpenseReconciliationPermissions {

    public static final String LIST = "gad:expense:reconciliation:list";
    public static final String QUERY = "gad:expense:reconciliation:query";
    public static final String ADD = "gad:expense:reconciliation:add";
    public static final String CONFIRM = "gad:expense:reconciliation:confirm";
    public static final String CLOSE = "gad:expense:reconciliation:close";

    private ExpenseReconciliationPermissions() {
    }
}
