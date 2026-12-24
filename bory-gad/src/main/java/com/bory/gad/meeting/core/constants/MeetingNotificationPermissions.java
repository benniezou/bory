package com.bory.gad.meeting.core.constants;

/** GAD-04 批次5C 会议通知记录权限码（与菜单 SQL 20261217_gad04_core_menu.sql 一一对应）。 */
public final class MeetingNotificationPermissions {

    private MeetingNotificationPermissions() {
    }

    public static final String LIST = "gad:meeting:notification:list";

    public static final String QUERY = "gad:meeting:notification:query";

    public static final String ADD = "gad:meeting:notification:add";

    public static final String SEND = "gad:meeting:notification:send";

    public static final String FAIL = "gad:meeting:notification:fail";

    public static final String CANCEL = "gad:meeting:notification:cancel";
}
