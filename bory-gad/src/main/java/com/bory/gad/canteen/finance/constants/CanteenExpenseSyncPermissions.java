package com.bory.gad.canteen.finance.constants;

/** GAD-07 批次7C 餐厅费用归集交接权限码（与菜单 SQL 20261217_gad07_finance_menu.sql 一一对应，共 7 个）。 */
public final class CanteenExpenseSyncPermissions {

    public static final String LIST = "gad:canteen:expense-sync:list";
    public static final String QUERY = "gad:canteen:expense-sync:query";
    public static final String CHECK = "gad:canteen:expense-sync:check";
    public static final String COLLECT = "gad:canteen:expense-sync:collect";
    public static final String MARK_SUCCESS = "gad:canteen:expense-sync:mark-success";
    public static final String MARK_FAILED = "gad:canteen:expense-sync:mark-failed";
    public static final String REVERSE = "gad:canteen:expense-sync:reverse";

    private CanteenExpenseSyncPermissions() {
    }
}
