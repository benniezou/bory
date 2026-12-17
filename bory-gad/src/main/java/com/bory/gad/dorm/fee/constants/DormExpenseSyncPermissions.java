package com.bory.gad.dorm.fee.constants;

/** GAD-06 批次6D 宿舍费用归集交接权限码（与菜单 SQL 20261217_gad06_fee_menu.sql 一一对应，共 8 个）。 */
public final class DormExpenseSyncPermissions {

    public static final String LIST = "gad:dorm:expense-sync:list";
    public static final String QUERY = "gad:dorm:expense-sync:query";
    public static final String CHECK = "gad:dorm:expense-sync:check";
    public static final String TRIGGER = "gad:dorm:expense-sync:trigger";
    public static final String RETRY = "gad:dorm:expense-sync:retry";
    public static final String SUCCESS = "gad:dorm:expense-sync:success";
    public static final String FAIL = "gad:dorm:expense-sync:fail";
    public static final String REVERSE = "gad:dorm:expense-sync:reverse";

    private DormExpenseSyncPermissions() {
    }
}
