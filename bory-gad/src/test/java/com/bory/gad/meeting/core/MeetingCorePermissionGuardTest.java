package com.bory.gad.meeting.core;

import com.bory.gad.meeting.core.constants.MeetingAttendeeHistoryPermissions;
import com.bory.gad.meeting.core.constants.MeetingAttendeePermissions;
import com.bory.gad.meeting.core.constants.MeetingInfoPermissions;
import com.bory.gad.meeting.core.constants.MeetingNotificationPermissions;
import com.bory.gad.meeting.core.constants.MeetingRoomRelPermissions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限常量守卫：5 组权限码（28 个）与菜单 SQL 20261217_gad04_core_menu.sql 一一对应，
 * 均以 gad:meeting: 开头且全局唯一。
 */
class MeetingCorePermissionGuardTest {

    @Test
    void permissionConstants_matchMenuConventionAndAreUnique() {
        List<String> all = List.of(
                MeetingInfoPermissions.LIST, MeetingInfoPermissions.QUERY, MeetingInfoPermissions.ADD,
                MeetingInfoPermissions.EDIT, MeetingInfoPermissions.READY, MeetingInfoPermissions.POSTPONE,
                MeetingInfoPermissions.RESCHEDULE, MeetingInfoPermissions.CANCEL,
                MeetingRoomRelPermissions.LIST, MeetingRoomRelPermissions.QUERY, MeetingRoomRelPermissions.ADD,
                MeetingRoomRelPermissions.EDIT, MeetingRoomRelPermissions.REMOVE,
                MeetingAttendeePermissions.LIST, MeetingAttendeePermissions.QUERY, MeetingAttendeePermissions.ADD,
                MeetingAttendeePermissions.EDIT, MeetingAttendeePermissions.REMOVE, MeetingAttendeePermissions.INVITE,
                MeetingAttendeePermissions.RESPOND, MeetingAttendeePermissions.ATTENDANCE,
                MeetingNotificationPermissions.LIST, MeetingNotificationPermissions.QUERY,
                MeetingNotificationPermissions.ADD, MeetingNotificationPermissions.SEND,
                MeetingNotificationPermissions.FAIL, MeetingNotificationPermissions.CANCEL,
                MeetingAttendeeHistoryPermissions.LIST);

        Set<String> unique = new HashSet<>(all);
        assertEquals(28, all.size());
        assertEquals(all.size(), unique.size());
        assertTrue(all.stream().allMatch(code -> code.startsWith("gad:meeting:")));
        assertEquals("gad:meeting:info:list", MeetingInfoPermissions.LIST);
        assertEquals("gad:meeting:info:reschedule", MeetingInfoPermissions.RESCHEDULE);
        assertEquals("gad:meeting:meeting-room-rel:remove", MeetingRoomRelPermissions.REMOVE);
        assertEquals("gad:meeting:attendee:attendance", MeetingAttendeePermissions.ATTENDANCE);
        assertEquals("gad:meeting:notification:fail", MeetingNotificationPermissions.FAIL);
        assertEquals("gad:meeting:attendee-history:list", MeetingAttendeeHistoryPermissions.LIST);
    }
}
