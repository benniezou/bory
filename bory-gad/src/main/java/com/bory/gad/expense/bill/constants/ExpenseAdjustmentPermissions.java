package com.bory.gad.expense.bill.constants;

/** GAD-10 批次8A 行政费用调整冲销权限码（与菜单 SQL 20261217_gad10_base_bill_menu.sql 一一对应，共 7 个）。 */
public final class ExpenseAdjustmentPermissions {

    public static final String LIST = "gad:expense:adjustment:list";
    public static final String QUERY = "gad:expense:adjustment:query";
    public static final String ADD = "gad:expense:adjustment:add";
    public static final String EDIT = "gad:expense:adjustment:edit";
    public static final String CONFIRM = "gad:expense:adjustment:confirm";
    public static final String POST = "gad:expense:adjustment:post";
    public static final String CANCEL = "gad:expense:adjustment:cancel";

    private ExpenseAdjustmentPermissions() {
    }
}
