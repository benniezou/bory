package com.bory.gad.meeting.core.constants;

/** GAD-04 批次5C 会议参会人员权限码（与菜单 SQL 20261217_gad04_core_menu.sql 一一对应）。 */
public final class MeetingAttendeePermissions {

    private MeetingAttendeePermissions() {
    }

    public static final String LIST = "gad:meeting:attendee:list";

    public static final String QUERY = "gad:meeting:attendee:query";

    public static final String ADD = "gad:meeting:attendee:add";

    public static final String EDIT = "gad:meeting:attendee:edit";

    public static final String REMOVE = "gad:meeting:attendee:remove";

    public static final String INVITE = "gad:meeting:attendee:invite";

    public static final String RESPOND = "gad:meeting:attendee:respond";

    public static final String ATTENDANCE = "gad:meeting:attendee:attendance";
}
