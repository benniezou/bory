package com.bory.gad.meeting.execution;

import com.bory.gad.meeting.execution.constants.MeetingExceptionPermissions;
import com.bory.gad.meeting.execution.constants.MeetingExecutionLogPermissions;
import com.bory.gad.meeting.execution.constants.MeetingServiceExecutionPermissions;
import com.bory.gad.meeting.execution.constants.MeetingServiceRequestPermissions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限常量守卫：4 组权限码（34 个）与菜单 SQL 20261217_gad04_execution_menu.sql 一一对应，
 * 均以 gad:meeting: 开头且全局唯一。
 */
class MeetingExecutionPermissionGuardTest {

    @Test
    void permissionConstants_matchMenuConventionAndAreUnique() {
        List<String> all = List.of(
                MeetingServiceRequestPermissions.LIST, MeetingServiceRequestPermissions.QUERY,
                MeetingServiceRequestPermissions.ADD, MeetingServiceRequestPermissions.EDIT,
                MeetingServiceRequestPermissions.SUBMIT, MeetingServiceRequestPermissions.CONFIRM,
                MeetingServiceRequestPermissions.REJECT, MeetingServiceRequestPermissions.ASSIGN,
                MeetingServiceRequestPermissions.PROCESS, MeetingServiceRequestPermissions.COMPLETE,
                MeetingServiceRequestPermissions.CANCEL,
                MeetingServiceExecutionPermissions.LIST, MeetingServiceExecutionPermissions.QUERY,
                MeetingServiceExecutionPermissions.ADD, MeetingServiceExecutionPermissions.COMPLETE,
                MeetingServiceExecutionPermissions.ACCEPT,
                MeetingExecutionLogPermissions.LIST, MeetingExecutionLogPermissions.QUERY,
                MeetingExecutionLogPermissions.START, MeetingExecutionLogPermissions.PAUSE,
                MeetingExecutionLogPermissions.RESUME, MeetingExecutionLogPermissions.END,
                MeetingExecutionLogPermissions.POSTPONE, MeetingExecutionLogPermissions.CANCEL,
                MeetingExecutionLogPermissions.EXTEND, MeetingExecutionLogPermissions.EXCEPTION,
                MeetingExecutionLogPermissions.RECORD,
                MeetingExceptionPermissions.LIST, MeetingExceptionPermissions.QUERY,
                MeetingExceptionPermissions.ADD, MeetingExceptionPermissions.EDIT,
                MeetingExceptionPermissions.ASSIGN, MeetingExceptionPermissions.RESOLVE,
                MeetingExceptionPermissions.VERIFY);

        Set<String> unique = new HashSet<>(all);
        assertEquals(34, all.size());
        assertEquals(all.size(), unique.size());
        assertTrue(all.stream().allMatch(code -> code.startsWith("gad:meeting:")));
        assertEquals("gad:meeting:service-request:list", MeetingServiceRequestPermissions.LIST);
        assertEquals("gad:meeting:service-request:cancel", MeetingServiceRequestPermissions.CANCEL);
        assertEquals("gad:meeting:service-execution:accept", MeetingServiceExecutionPermissions.ACCEPT);
        assertEquals("gad:meeting:execution-log:exception", MeetingExecutionLogPermissions.EXCEPTION);
        assertEquals("gad:meeting:execution-log:record", MeetingExecutionLogPermissions.RECORD);
        assertEquals("gad:meeting:exception:verify", MeetingExceptionPermissions.VERIFY);
    }
}
