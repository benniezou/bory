package com.bory.gad.resource.allocation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationTxService;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 正式分配关系写事务守卫：ACTIVE 分配终止 CAS、共享部门失效、资源回收（仅无其他 ACTIVE 分配时）、
 * 分配历史快照（前后状态/validTo/endReason/source）、审计截断与幂等落键。
 */
class ResourceAllocationTxGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_ALLOCATION;

    private ResourceAllocationMapper allocationMapper;

    private ResourceAllocationDepartmentMapper departmentMapper;

    private ResourceAllocationHistoryMapper historyMapper;

    private ResourceArchiveMapper archiveMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceAllocationTxService txService;

    @BeforeEach
    void setUp() {
        allocationMapper = mock(ResourceAllocationMapper.class);
        departmentMapper = mock(ResourceAllocationDepartmentMapper.class);
        historyMapper = mock(ResourceAllocationHistoryMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceAllocationTxService(allocationMapper, departmentMapper, historyMapper,
                archiveMapper, auditTrail, idempotencyGuard);
    }

    private ResourceAllocation allocation(long id, long companyId, String status, LocalDateTime validTo) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("GAD-RA-000001");
        allocation.setResourceId(10L);
        allocation.setStatus(status);
        allocation.setValidTo(validTo);
        return allocation;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setStatus(AllocationConstants.RESOURCE_STATUS_IN_USE);
        resource.setAssignmentStatus(AllocationConstants.ASSIGNMENT_ALLOCATED);
        return resource;
    }

    @Test
    void terminate_persistsHistoryAuditAndIdempotencyWhenReleasingResource() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE,
                LocalDateTime.of(2026, 9, 1, 18, 0, 0));
        ResourceArchive toRelease = resource(10L, 1L);
        when(allocationMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.terminate(current, AllocationConstants.ALLOCATION_STATUS_CLOSED,
                AllocationConstants.CHANGE_TYPE_CLOSE, AllocationConstants.ACTION_END, "合同到期",
                toRelease, operator, "k", "fp");

        verify(allocationMapper).update(isNull(), any());
        verify(departmentMapper).update(isNull(), any());
        verify(archiveMapper).update(isNull(), any());
        ArgumentCaptor<ResourceAllocationHistory> captor = ArgumentCaptor.forClass(ResourceAllocationHistory.class);
        verify(historyMapper).insert(captor.capture());
        ResourceAllocationHistory history = captor.getValue();
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(300L, history.getAllocationId());
        assertEquals(AllocationConstants.CHANGE_TYPE_CLOSE, history.getChangeType());
        assertTrue(history.getBeforeSnapshot().contains("\"status\":\"ACTIVE\""));
        assertTrue(history.getBeforeSnapshot().contains("\"validTo\":\"2026-09-01 18:00:00\""));
        assertTrue(history.getAfterSnapshot().contains("\"status\":\"CLOSED\""));
        assertTrue(history.getAfterSnapshot().contains("\"endReason\":\"合同到期\""));
        assertTrue(history.getAfterSnapshot().contains("\"validTo\":\""));
        assertEquals("合同到期", history.getChangeReason());
        assertEquals(AllocationConstants.SOURCE_TYPE_ALLOCATION, history.getSourceType());
        assertEquals(300L, history.getSourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_CLOSED),
                eq(AllocationConstants.ACTION_END), eq(operator), eq("合同到期"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void terminate_skipsResourceReleaseWhenNoResourceToRelease() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null);
        when(allocationMapper.update(any(), any())).thenReturn(1);

        txService.terminate(current, AllocationConstants.ALLOCATION_STATUS_RECALLED,
                AllocationConstants.CHANGE_TYPE_RECALL, AllocationConstants.ACTION_RECALL, "人员离职",
                null, operator, "k", "fp");

        verify(archiveMapper, never()).update(any(), any());
        ArgumentCaptor<ResourceAllocationHistory> captor = ArgumentCaptor.forClass(ResourceAllocationHistory.class);
        verify(historyMapper).insert(captor.capture());
        ResourceAllocationHistory history = captor.getValue();
        assertTrue(history.getBeforeSnapshot().contains("\"status\":\"ACTIVE\""));
        assertTrue(history.getBeforeSnapshot().contains("\"validTo\":null"));
        assertTrue(history.getAfterSnapshot().contains("\"status\":\"RECALLED\""));
        assertTrue(history.getAfterSnapshot().contains("\"endReason\":\"人员离职\""));
        assertEquals(AllocationConstants.CHANGE_TYPE_RECALL, history.getChangeType());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_RECALLED),
                eq(AllocationConstants.ACTION_RECALL), eq(operator), eq("人员离职"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void terminate_rejectsStaleAllocationRow() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null);
        when(allocationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.terminate(current, AllocationConstants.ALLOCATION_STATUS_CLOSED,
                        AllocationConstants.CHANGE_TYPE_CLOSE, AllocationConstants.ACTION_END, "合同到期",
                        resource(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配关系已被他人修改或删除"));
        verify(departmentMapper, never()).update(any(), any());
        verify(archiveMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void terminate_rejectsStaleArchiveRow() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null);
        when(allocationMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.terminate(current, AllocationConstants.ALLOCATION_STATUS_RECALLED,
                        AllocationConstants.CHANGE_TYPE_RECALL, AllocationConstants.ACTION_RECALL, "人员离职",
                        resource(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(departmentMapper).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void terminate_truncatesOverlongReasonInAuditButKeepsFullHistoryReason() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null);
        String longReason = "超长结束原因".repeat(120);
        when(allocationMapper.update(any(), any())).thenReturn(1);

        txService.terminate(current, AllocationConstants.ALLOCATION_STATUS_EXPIRED,
                AllocationConstants.CHANGE_TYPE_EXPIRE, AllocationConstants.ACTION_EXPIRE, longReason,
                null, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_EXPIRED),
                eq(AllocationConstants.ACTION_EXPIRE), eq(operator), reasonCaptor.capture());
        assertEquals(AllocationConstants.STATUS_REASON_MAX_LEN, reasonCaptor.getValue().length());
        ArgumentCaptor<ResourceAllocationHistory> captor = ArgumentCaptor.forClass(ResourceAllocationHistory.class);
        verify(historyMapper).insert(captor.capture());
        ResourceAllocationHistory history = captor.getValue();
        assertEquals(AllocationConstants.CHANGE_TYPE_EXPIRE, history.getChangeType());
        assertEquals(longReason, history.getChangeReason());
        assertTrue(history.getAfterSnapshot().contains("\"status\":\"EXPIRED\""));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }
}
