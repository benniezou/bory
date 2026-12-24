package com.bory.gad.meeting.core.constants;

/** GAD-04 批次5C 正式会议主档权限码（与菜单 SQL 20261217_gad04_core_menu.sql 一一对应）。 */
public final class MeetingInfoPermissions {

    private MeetingInfoPermissions() {
    }

    public static final String LIST = "gad:meeting:info:list";

    public static final String QUERY = "gad:meeting:info:query";

    public static final String ADD = "gad:meeting:info:add";

    public static final String EDIT = "gad:meeting:info:edit";

    public static final String READY = "gad:meeting:info:ready";

    public static final String POSTPONE = "gad:meeting:info:postpone";

    public static final String RESCHEDULE = "gad:meeting:info:reschedule";

    public static final String CANCEL = "gad:meeting:info:cancel";
}
