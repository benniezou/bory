package com.bory.gad.canteen.finance.constants;

/** GAD-07 批次7C 餐厅日常费用权限码（与菜单 SQL 20261217_gad07_finance_menu.sql 一一对应，共 6 个）。 */
public final class CanteenExpensePermissions {

    public static final String LIST = "gad:canteen:expense:list";
    public static final String QUERY = "gad:canteen:expense:query";
    public static final String ADD = "gad:canteen:expense:add";
    public static final String EDIT = "gad:canteen:expense:edit";
    public static final String CONFIRM = "gad:canteen:expense:confirm";
    public static final String CANCEL = "gad:canteen:expense:cancel";

    private CanteenExpensePermissions() {
    }
}
