package com.bory.gad.meeting.minutes.constants;

/** GAD-04 批次5E 会议决议权限码（与菜单 SQL 20261217_gad04_minutes_menu.sql 一一对应，共 9 个）。 */
public final class MeetingResolutionPermissions {

    private MeetingResolutionPermissions() {
    }

    public static final String LIST = "gad:meeting:resolution:list";
    public static final String QUERY = "gad:meeting:resolution:query";
    public static final String ADD = "gad:meeting:resolution:add";
    public static final String EDIT = "gad:meeting:resolution:edit";
    public static final String TRACK = "gad:meeting:resolution:track";
    public static final String COMPLETE = "gad:meeting:resolution:complete";
    public static final String OVERDUE = "gad:meeting:resolution:overdue";
    public static final String CANCEL = "gad:meeting:resolution:cancel";
    public static final String TRACKING = "gad:meeting:resolution:tracking";
}
