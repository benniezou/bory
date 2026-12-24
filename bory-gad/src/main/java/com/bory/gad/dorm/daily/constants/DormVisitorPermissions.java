package com.bory.gad.dorm.daily.constants;

/** GAD-06 批次6E 宿舍访客登记权限码（与菜单 SQL 20261217_gad06_daily_menu.sql 一一对应，共 9 个）。 */
public final class DormVisitorPermissions {

    public static final String LIST = "gad:dorm:visitor:list";
    public static final String QUERY = "gad:dorm:visitor:query";
    public static final String ADD = "gad:dorm:visitor:add";
    public static final String EDIT = "gad:dorm:visitor:edit";
    public static final String CONFIRM = "gad:dorm:visitor:confirm";
    public static final String REJECT = "gad:dorm:visitor:reject";
    public static final String CANCEL = "gad:dorm:visitor:cancel";
    public static final String ARRIVE = "gad:dorm:visitor:arrive";
    public static final String LEAVE = "gad:dorm:visitor:leave";

    private DormVisitorPermissions() {
    }
}
