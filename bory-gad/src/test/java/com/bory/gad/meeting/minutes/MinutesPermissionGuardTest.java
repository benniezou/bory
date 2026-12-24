package com.bory.gad.meeting.minutes;

import com.bory.gad.meeting.minutes.constants.MeetingExpensePermissions;
import com.bory.gad.meeting.minutes.constants.MeetingExpenseSyncPermissions;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesPermissions;
import com.bory.gad.meeting.minutes.constants.MeetingResolutionPermissions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限常量守卫：4 组权限码（34 个）与菜单 SQL 20261217_gad04_minutes_menu.sql 一一对应，
 * 均以 gad:meeting: 开头且全局唯一。
 */
class MinutesPermissionGuardTest {

    @Test
    void permissionConstants_matchMenuConventionAndAreUnique() {
        List<String> all = List.of(
                MeetingMinutesPermissions.LIST, MeetingMinutesPermissions.QUERY,
                MeetingMinutesPermissions.ADD, MeetingMinutesPermissions.EDIT,
                MeetingMinutesPermissions.CONFIRM, MeetingMinutesPermissions.PUBLISH,
                MeetingMinutesPermissions.ARCHIVE, MeetingMinutesPermissions.VERSION,
                MeetingResolutionPermissions.LIST, MeetingResolutionPermissions.QUERY,
                MeetingResolutionPermissions.ADD, MeetingResolutionPermissions.EDIT,
                MeetingResolutionPermissions.TRACK, MeetingResolutionPermissions.COMPLETE,
                MeetingResolutionPermissions.OVERDUE, MeetingResolutionPermissions.CANCEL,
                MeetingResolutionPermissions.TRACKING,
                MeetingExpensePermissions.LIST, MeetingExpensePermissions.QUERY,
                MeetingExpensePermissions.ADD, MeetingExpensePermissions.EDIT,
                MeetingExpensePermissions.SUBMIT, MeetingExpensePermissions.CONFIRM,
                MeetingExpensePermissions.REJECT, MeetingExpensePermissions.CANCEL,
                MeetingExpensePermissions.LINE,
                MeetingExpenseSyncPermissions.LIST, MeetingExpenseSyncPermissions.QUERY,
                MeetingExpenseSyncPermissions.TRIGGER, MeetingExpenseSyncPermissions.RETRY,
                MeetingExpenseSyncPermissions.SUCCESS, MeetingExpenseSyncPermissions.FAIL,
                MeetingExpenseSyncPermissions.REVERSE, MeetingExpenseSyncPermissions.CHECK);

        Set<String> unique = new HashSet<>(all);
        assertEquals(34, all.size());
        assertEquals(all.size(), unique.size());
        assertTrue(all.stream().allMatch(code -> code.startsWith("gad:meeting:")));
        assertEquals("gad:meeting:minutes:list", MeetingMinutesPermissions.LIST);
        assertEquals("gad:meeting:minutes:version", MeetingMinutesPermissions.VERSION);
        assertEquals("gad:meeting:resolution:tracking", MeetingResolutionPermissions.TRACKING);
        assertEquals("gad:meeting:resolution:overdue", MeetingResolutionPermissions.OVERDUE);
        assertEquals("gad:meeting:expense:line", MeetingExpensePermissions.LINE);
        assertEquals("gad:meeting:expense-sync:trigger", MeetingExpenseSyncPermissions.TRIGGER);
        assertEquals("gad:meeting:expense-sync:check", MeetingExpenseSyncPermissions.CHECK);
        assertEquals("gad:meeting:expense-sync:reverse", MeetingExpenseSyncPermissions.REVERSE);
    }
}
