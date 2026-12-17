package com.bory.gad.meeting.core.constants;

/** GAD-04 批次5C 会议会议室关联权限码（与菜单 SQL 20261217_gad04_core_menu.sql 一一对应）。 */
public final class MeetingRoomRelPermissions {

    private MeetingRoomRelPermissions() {
    }

    public static final String LIST = "gad:meeting:meeting-room-rel:list";

    public static final String QUERY = "gad:meeting:meeting-room-rel:query";

    public static final String ADD = "gad:meeting:meeting-room-rel:add";

    public static final String EDIT = "gad:meeting:meeting-room-rel:edit";

    public static final String REMOVE = "gad:meeting:meeting-room-rel:remove";
}
