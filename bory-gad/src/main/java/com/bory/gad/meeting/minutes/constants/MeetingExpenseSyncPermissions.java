package com.bory.gad.meeting.minutes.constants;

/** GAD-04 批次5E 会议费用归集交接权限码（与菜单 SQL 20261217_gad04_minutes_menu.sql 一一对应，共 8 个）。 */
public final class MeetingExpenseSyncPermissions {

    private MeetingExpenseSyncPermissions() {
    }

    public static final String LIST = "gad:meeting:expense-sync:list";
    public static final String QUERY = "gad:meeting:expense-sync:query";
    public static final String TRIGGER = "gad:meeting:expense-sync:trigger";
    public static final String RETRY = "gad:meeting:expense-sync:retry";
    public static final String SUCCESS = "gad:meeting:expense-sync:success";
    public static final String FAIL = "gad:meeting:expense-sync:fail";
    public static final String REVERSE = "gad:meeting:expense-sync:reverse";
    public static final String CHECK = "gad:meeting:expense-sync:check";
}
