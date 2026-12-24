package com.bory.gad.expense.finance.constants;

/** GAD-10 批次8C 财务交接批次权限码（与菜单 SQL 20261217_gad10_finance_menu.sql 一一对应，共 8 个）。 */
public final class ExpenseFinanceBatchPermissions {

    public static final String LIST = "gad:expense:finance-batch:list";
    public static final String QUERY = "gad:expense:finance-batch:query";
    public static final String ADD = "gad:expense:finance-batch:add";
    public static final String EDIT = "gad:expense:finance-batch:edit";
    public static final String VALIDATE = "gad:expense:finance-batch:validate";
    public static final String SEND = "gad:expense:finance-batch:send";
    public static final String RESULT = "gad:expense:finance-batch:result";
    public static final String CANCEL = "gad:expense:finance-batch:cancel";

    private ExpenseFinanceBatchPermissions() {
    }
}
