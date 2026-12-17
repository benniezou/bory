package com.bory.gad.meeting.booking;

import com.bory.gad.meeting.booking.constants.MeetingApplicationPermissions;
import com.bory.gad.meeting.booking.constants.MeetingArrangementPermissions;
import com.bory.gad.meeting.booking.constants.MeetingBookingPermissions;
import com.bory.gad.meeting.booking.constants.MeetingReviewPermissions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限常量守卫：4 组权限码（23 个）与菜单 SQL 20261217_gad04_booking_menu.sql 一一对应，
 * 均以 gad:meeting: 开头且全局唯一。
 */
class MeetingBookingPermissionGuardTest {

    @Test
    void permissionConstants_matchMenuConventionAndAreUnique() {
        List<String> all = List.of(
                MeetingBookingPermissions.LIST, MeetingBookingPermissions.QUERY, MeetingBookingPermissions.ADD,
                MeetingBookingPermissions.EDIT, MeetingBookingPermissions.SUBMIT, MeetingBookingPermissions.REVIEW,
                MeetingBookingPermissions.CANCEL, MeetingBookingPermissions.COMPLETE,
                MeetingApplicationPermissions.LIST, MeetingApplicationPermissions.QUERY,
                MeetingApplicationPermissions.ADD, MeetingApplicationPermissions.EDIT,
                MeetingApplicationPermissions.SUBMIT, MeetingApplicationPermissions.REVIEW,
                MeetingApplicationPermissions.ARRANGE, MeetingApplicationPermissions.CANCEL,
                MeetingArrangementPermissions.LIST, MeetingArrangementPermissions.QUERY,
                MeetingArrangementPermissions.ADD, MeetingArrangementPermissions.EDIT,
                MeetingArrangementPermissions.CONFIRM, MeetingArrangementPermissions.REJECT,
                MeetingReviewPermissions.LIST);

        Set<String> unique = new HashSet<>(all);
        assertEquals(23, all.size());
        assertEquals(all.size(), unique.size());
        assertTrue(all.stream().allMatch(code -> code.startsWith("gad:meeting:")));
        assertEquals("gad:meeting:booking:list", MeetingBookingPermissions.LIST);
        assertEquals("gad:meeting:booking:complete", MeetingBookingPermissions.COMPLETE);
        assertEquals("gad:meeting:application:arrange", MeetingApplicationPermissions.ARRANGE);
        assertEquals("gad:meeting:arrangement:confirm", MeetingArrangementPermissions.CONFIRM);
        assertEquals("gad:meeting:review:list", MeetingReviewPermissions.LIST);
    }
}
