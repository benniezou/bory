package com.bory.gad.expense.finance.constants;

/** GAD-10 批次8C 行政费用异常记录权限码（与菜单 SQL 20261217_gad10_finance_menu.sql 一一对应，共 6 个）。 */
public final class ExpenseExceptionPermissions {

    public static final String LIST = "gad:expense:exception:list";
    public static final String QUERY = "gad:expense:exception:query";
    public static final String ADD = "gad:expense:exception:add";
    public static final String HANDLE = "gad:expense:exception:handle";
    public static final String RESOLVE = "gad:expense:exception:resolve";
    public static final String CLOSE = "gad:expense:exception:close";

    private ExpenseExceptionPermissions() {
    }
}
