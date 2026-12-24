package com.bory.gad.meeting.minutes.constants;

/** GAD-04 批次5E 会议费用登记权限码（与菜单 SQL 20261217_gad04_minutes_menu.sql 一一对应，共 9 个）。 */
public final class MeetingExpensePermissions {

    private MeetingExpensePermissions() {
    }

    public static final String LIST = "gad:meeting:expense:list";
    public static final String QUERY = "gad:meeting:expense:query";
    public static final String ADD = "gad:meeting:expense:add";
    public static final String EDIT = "gad:meeting:expense:edit";
    public static final String SUBMIT = "gad:meeting:expense:submit";
    public static final String CONFIRM = "gad:meeting:expense:confirm";
    public static final String REJECT = "gad:meeting:expense:reject";
    public static final String CANCEL = "gad:meeting:expense:cancel";
    public static final String LINE = "gad:meeting:expense:line";
}
