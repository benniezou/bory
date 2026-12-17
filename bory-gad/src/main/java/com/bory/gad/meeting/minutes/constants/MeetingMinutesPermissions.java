package com.bory.gad.meeting.minutes.constants;

/** GAD-04 批次5E 会议纪要权限码（与菜单 SQL 20261217_gad04_minutes_menu.sql 一一对应，共 8 个）。 */
public final class MeetingMinutesPermissions {

    private MeetingMinutesPermissions() {
    }

    public static final String LIST = "gad:meeting:minutes:list";
    public static final String QUERY = "gad:meeting:minutes:query";
    public static final String ADD = "gad:meeting:minutes:add";
    public static final String EDIT = "gad:meeting:minutes:edit";
    public static final String CONFIRM = "gad:meeting:minutes:confirm";
    public static final String PUBLISH = "gad:meeting:minutes:publish";
    public static final String ARCHIVE = "gad:meeting:minutes:archive";
    public static final String VERSION = "gad:meeting:minutes:version";
}
