package com.bory.gad.expense.bill.constants;

/** GAD-10 批次8A 行政费用明细权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 6 个）。 */
public final class ExpenseBillLinePermissions {

    public static final String LIST = "gad:expense:bill-line:list";
    public static final String QUERY = "gad:expense:bill-line:query";
    public static final String ADD = "gad:expense:bill-line:add";
    public static final String EDIT = "gad:expense:bill-line:edit";
    public static final String DELETE = "gad:expense:bill-line:delete";
    public static final String REPLACE = "gad:expense:bill-line:replace";

    private ExpenseBillLinePermissions() {
    }
}
