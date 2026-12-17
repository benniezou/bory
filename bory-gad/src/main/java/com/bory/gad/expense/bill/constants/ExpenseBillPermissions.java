package com.bory.gad.expense.bill.constants;

/** GAD-10 批次8A 行政费用单权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 11 个）。 */
public final class ExpenseBillPermissions {

    public static final String LIST = "gad:expense:bill:list";
    public static final String QUERY = "gad:expense:bill:query";
    public static final String ADD = "gad:expense:bill:add";
    public static final String EDIT = "gad:expense:bill:edit";
    public static final String SUBMIT = "gad:expense:bill:submit";
    public static final String APPROVE = "gad:expense:bill:approve";
    public static final String REJECT = "gad:expense:bill:reject";
    public static final String RETURN = "gad:expense:bill:return";
    public static final String CANCEL = "gad:expense:bill:cancel";
    public static final String POST = "gad:expense:bill:post";
    public static final String CLOSE = "gad:expense:bill:close";

    private ExpenseBillPermissions() {
    }
}
