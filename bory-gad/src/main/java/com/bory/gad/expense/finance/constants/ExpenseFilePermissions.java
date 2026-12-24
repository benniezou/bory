package com.bory.gad.expense.finance.constants;

/** GAD-10 批次8C 费用附件关联权限码（与菜单 SQL 20261217_gad10_finance_menu.sql 一一对应，共 4 个）。 */
public final class ExpenseFilePermissions {

    public static final String LIST = "gad:expense:file:list";
    public static final String QUERY = "gad:expense:file:query";
    public static final String BIND = "gad:expense:file:bind";
    public static final String UNBIND = "gad:expense:file:unbind";

    private ExpenseFilePermissions() {
    }
}
