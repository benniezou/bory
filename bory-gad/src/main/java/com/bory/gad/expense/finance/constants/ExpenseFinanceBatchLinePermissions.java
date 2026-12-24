package com.bory.gad.expense.finance.constants;

/** GAD-10 批次8C 财务交接批次明细权限码（与菜单 SQL 20261217_gad10_finance_menu.sql 一一对应，共 5 个）。 */
public final class ExpenseFinanceBatchLinePermissions {

    public static final String LIST = "gad:expense:finance-batch-line:list";
    public static final String QUERY = "gad:expense:finance-batch-line:query";
    public static final String ADD = "gad:expense:finance-batch-line:add";
    public static final String REMOVE = "gad:expense:finance-batch-line:remove";
    public static final String RESULT = "gad:expense:finance-batch-line:result";

    private ExpenseFinanceBatchLinePermissions() {
    }
}
