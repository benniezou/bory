package com.bory.gad.meeting.room;

import com.bory.gad.meeting.room.constants.MeetingRoomCalendarPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomCategoryPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomCategoryRelPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomLayoutPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomOpeningPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomPermissions;
import com.bory.gad.meeting.room.constants.MeetingRoomResourcePermissions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限常量守卫：7 组权限码与菜单 SQL 一一对应（32 个），均以 gad:meeting: 开头且全局唯一。
 */
class MeetingRoomPermissionGuardTest {

    @Test
    void permissionConstants_matchMenuConventionAndAreUnique() {
        List<String> all = List.of(
                MeetingRoomPermissions.LIST, MeetingRoomPermissions.QUERY, MeetingRoomPermissions.ADD,
                MeetingRoomPermissions.EDIT, MeetingRoomPermissions.STATUS, MeetingRoomPermissions.VERSION,
                MeetingRoomCategoryPermissions.LIST, MeetingRoomCategoryPermissions.QUERY,
                MeetingRoomCategoryPermissions.ADD, MeetingRoomCategoryPermissions.EDIT,
                MeetingRoomCategoryPermissions.STATUS,
                MeetingRoomCategoryRelPermissions.LIST, MeetingRoomCategoryRelPermissions.ADD,
                MeetingRoomCategoryRelPermissions.REMOVE,
                MeetingRoomLayoutPermissions.LIST, MeetingRoomLayoutPermissions.QUERY,
                MeetingRoomLayoutPermissions.ADD, MeetingRoomLayoutPermissions.EDIT,
                MeetingRoomLayoutPermissions.STATUS,
                MeetingRoomResourcePermissions.LIST, MeetingRoomResourcePermissions.QUERY,
                MeetingRoomResourcePermissions.ADD, MeetingRoomResourcePermissions.EDIT,
                MeetingRoomResourcePermissions.STATUS,
                MeetingRoomOpeningPermissions.LIST, MeetingRoomOpeningPermissions.ADD,
                MeetingRoomOpeningPermissions.EDIT, MeetingRoomOpeningPermissions.DELETE,
                MeetingRoomCalendarPermissions.LIST, MeetingRoomCalendarPermissions.ADD,
                MeetingRoomCalendarPermissions.EDIT, MeetingRoomCalendarPermissions.DELETE);

        Set<String> unique = new HashSet<>(all);
        assertEquals(32, all.size());
        assertEquals(all.size(), unique.size());
        assertTrue(all.stream().allMatch(code -> code.startsWith("gad:meeting:")));
        assertEquals("gad:meeting:room:list", MeetingRoomPermissions.LIST);
        assertEquals("gad:meeting:room:version", MeetingRoomPermissions.VERSION);
        assertEquals("gad:meeting:room-category-rel:remove", MeetingRoomCategoryRelPermissions.REMOVE);
        assertEquals("gad:meeting:room-opening:delete", MeetingRoomOpeningPermissions.DELETE);
        assertEquals("gad:meeting:room-calendar:delete", MeetingRoomCalendarPermissions.DELETE);
    }
}
