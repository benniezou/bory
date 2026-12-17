package com.bory.gad.resource.allocation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.domain.ResourceRecovery;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceRecoveryMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceRecoveryTxService;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源回收写事务守卫：建单唯一键翻译、草稿修改 CAS、提交/驳回/取消审计截断与幂等落键；
 * 确认时若关联分配 ACTIVE 则同步召回（ALLOCATION 历史 + RECALLED 审计）、资源档案回写、
 * 旧归属失效、可选 STORAGE 地点历史与回收确认审计。
 */
class ResourceRecoveryTxGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_RECOVERY;

    private ResourceRecoveryMapper recoveryMapper;

    private ResourceAllocationMapper allocationMapper;

    private ResourceAllocationDepartmentMapper departmentMapper;

    private ResourceAllocationHistoryMapper historyMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceOwnershipMapper ownershipMapper;

    private ResourceLocationHistoryMapper locationHistoryMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceRecoveryTxService txService;

    @BeforeEach
    void setUp() {
        recoveryMapper = mock(ResourceRecoveryMapper.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        departmentMapper = mock(ResourceAllocationDepartmentMapper.class);
        historyMapper = mock(ResourceAllocationHistoryMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        ownershipMapper = mock(ResourceOwnershipMapper.class);
        locationHistoryMapper = mock(ResourceLocationHistoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceRecoveryTxService(recoveryMapper, allocationMapper, departmentMapper,
                historyMapper, archiveMapper, ownershipMapper, locationHistoryMapper, auditTrail, idempotencyGuard);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceRecovery recovery(long id, long companyId, String status) {
        ResourceRecovery recovery = new ResourceRecovery();
        recovery.setId(id);
        recovery.setCompanyId(companyId);
        recovery.setRecoveryNo("GAD-RR-000001");
        recovery.setResourceId(10L);
        recovery.setAllocationId(300L);
        recovery.setRecoveryType(AllocationConstants.RECOVERY_TYPE_VOLUNTARY);
        recovery.setRecoveryReason("不再使用");
        recovery.setRecoveryLocationId(20L);
        recovery.setResourceCondition("完好");
        recovery.setStatus(status);
        return recovery;
    }

    private ResourceArchive resource(long id, long companyId, Long currentLocationId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setStatus(AllocationConstants.RESOURCE_STATUS_IN_USE);
        resource.setAssignmentStatus(AllocationConstants.ASSIGNMENT_ALLOCATED);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_PERSON);
        resource.setCurrentLocationId(currentLocationId);
        return resource;
    }

    private ResourceAllocation allocation(long id, long companyId, long resourceId, String status,
                                          LocalDateTime validTo) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setResourceId(resourceId);
        allocation.setStatus(status);
        allocation.setValidTo(validTo);
        return allocation;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsAuditAndIdempotency() {
        ResourceRecovery recovery = recovery(0L, 1L, null);
        recovery.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceRecovery>getArgument(0).setId(320L);
            return 1;
        }).when(recoveryMapper).insert(any(ResourceRecovery.class));

        Long result = txService.create(recovery, operator, "k", "fp");

        assertEquals(320L, result);
        verify(recoveryMapper).insert(recovery);
        assertEquals(AllocationConstants.RECOVERY_STATUS_DRAFT, recovery.getStatus());
        assertNotNull(recovery.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(AllocationConstants.RECOVERY_STATUS_DRAFT), eq(AllocationConstants.ACTION_CREATE),
                eq(operator), eq("不再使用"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(recoveryMapper.insert(any(ResourceRecovery.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(recovery(0L, 1L, null), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("回收单号已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        ResourceRecovery patch = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源回收记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsAuditAndIdempotency() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        ResourceRecovery patch = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(recoveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_DRAFT), eq(AllocationConstants.RECOVERY_STATUS_DRAFT),
                eq(AllocationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ submit

    @Test
    void submit_rejectsStaleRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源回收记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(recoveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_DRAFT), eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED),
                eq(AllocationConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ confirm

    @Test
    void confirm_rejectsStaleRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, resource(10L, 1L, 15L),
                        allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源回收记录已被他人修改或删除"));
        verify(allocationMapper, never()).update(any(), any());
        verify(departmentMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).update(any(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleAllocationRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(allocationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, resource(10L, 1L, 15L),
                        allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配关系已被他人修改或删除"));
        verify(departmentMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).update(any(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleArchiveRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(allocationMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, resource(10L, 1L, 15L),
                        allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(historyMapper).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail).logStatus(eq(1L), eq(AllocationConstants.BIZ_ALLOCATION), eq(300L),
                eq(StatusLog.DIM_BUSINESS), eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_RECALLED), eq(AllocationConstants.ACTION_RECALL),
                eq(operator), eq("不再使用"));
        verify(auditTrail, times(1)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(ownershipMapper, never()).update(any(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_withActiveAllocationRecallsAndWritesHistoryArchiveOwnershipLocation() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        ResourceArchive resource = resource(10L, 1L, 15L);
        ResourceAllocation active = allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE,
                LocalDateTime.of(2026, 9, 1, 18, 0));
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(allocationMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, resource, active, operator, "k", "fp");

        verify(recoveryMapper).update(isNull(), any());
        verify(allocationMapper).update(isNull(), any());
        verify(departmentMapper).update(isNull(), any());
        ArgumentCaptor<ResourceAllocationHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceAllocationHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        ResourceAllocationHistory history = historyCaptor.getValue();
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(300L, history.getAllocationId());
        assertEquals(AllocationConstants.CHANGE_TYPE_RECALL, history.getChangeType());
        assertTrue(history.getBeforeSnapshot().contains("\"status\":\"ACTIVE\""));
        assertTrue(history.getBeforeSnapshot().contains("\"validTo\":\"2026-09-01 18:00:00\""));
        assertTrue(history.getAfterSnapshot().contains("\"status\":\"RECALLED\""));
        assertTrue(history.getAfterSnapshot().contains("\"recoveryNo\":\"GAD-RR-000001\""));
        assertTrue(history.getAfterSnapshot().contains("\"endReason\":\"不再使用\""));
        assertEquals("不再使用", history.getChangeReason());
        assertEquals(AllocationConstants.SOURCE_TYPE_RECOVERY, history.getSourceType());
        assertEquals(320L, history.getSourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(archiveMapper).update(isNull(), any());
        verify(ownershipMapper).update(isNull(), any());
        ArgumentCaptor<ResourceLocationHistory> locationCaptor =
                ArgumentCaptor.forClass(ResourceLocationHistory.class);
        verify(locationHistoryMapper).insert(locationCaptor.capture());
        ResourceLocationHistory locationHistory = locationCaptor.getValue();
        assertEquals(1L, locationHistory.getCompanyId());
        assertEquals(10L, locationHistory.getResourceId());
        assertEquals(ResourceArchiveConstants.LOCATION_ROLE_STORAGE, locationHistory.getLocationRole());
        assertEquals(15L, locationHistory.getBeforeLocationId());
        assertEquals(20L, locationHistory.getAfterLocationId());
        assertEquals("不再使用", locationHistory.getChangeReason());
        assertEquals(2L, locationHistory.getOperatorId());
        assertEquals(2L, locationHistory.getConfirmerId());
        assertNotNull(locationHistory.getConfirmedAt());
        assertNotNull(locationHistory.getEffectiveAt());
        assertNotNull(locationHistory.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(AllocationConstants.BIZ_ALLOCATION), eq(300L),
                eq(StatusLog.DIM_BUSINESS), eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_RECALLED), eq(AllocationConstants.ACTION_RECALL),
                eq(operator), eq("不再使用"));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_RECOVERY_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void confirm_withoutActiveAllocationSkipsRecallAndLocationHistory() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        current.setRecoveryLocationId(null);
        ResourceArchive resource = resource(10L, 1L, null);
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, resource, null, operator, "k", "fp");

        verify(allocationMapper, never()).update(any(), any());
        verify(departmentMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper).update(isNull(), any());
        verify(ownershipMapper).update(isNull(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_RECOVERY_CONFIRM_REASON));
        verify(auditTrail, times(1)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void confirm_skipsLocationHistoryWhenRecoveryLocationUnchanged() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, resource(10L, 1L, 20L), null, operator, "k", "fp");

        verify(ownershipMapper).update(isNull(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(auditTrail, times(1)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void confirm_withActiveAllocationButNoRecoveryLocationStillRecalls() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        current.setRecoveryLocationId(null);
        ResourceArchive resource = resource(10L, 1L, 15L);
        ResourceAllocation active = allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE, null);
        when(recoveryMapper.update(any(), any())).thenReturn(1);
        when(allocationMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, resource, active, operator, "k", "fp");

        verify(allocationMapper).update(isNull(), any());
        verify(departmentMapper).update(isNull(), any());
        verify(historyMapper).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper).update(isNull(), any());
        verify(ownershipMapper).update(isNull(), any());
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(auditTrail).logStatus(eq(1L), eq(AllocationConstants.BIZ_ALLOCATION), eq(300L),
                eq(StatusLog.DIM_BUSINESS), eq(AllocationConstants.ALLOCATION_STATUS_ACTIVE),
                eq(AllocationConstants.ALLOCATION_STATUS_RECALLED), eq(AllocationConstants.ACTION_RECALL),
                eq(operator), eq("不再使用"));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_RECOVERY_CONFIRM_REASON));
        verify(auditTrail, times(2)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ reject / cancel

    @Test
    void reject_rejectsStaleRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.reject(current, "物品损坏", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源回收记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void reject_persistsAuditAndIdempotency() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, "物品损坏", operator, "k", "fp");

        verify(recoveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_REJECTED),
                eq(AllocationConstants.ACTION_REJECT), eq(operator), eq("物品损坏"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void reject_truncatesOverlongReasonInAudit() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        String longReason = "驳回原因".repeat(200);
        when(recoveryMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_REJECTED),
                eq(AllocationConstants.ACTION_REJECT), eq(operator), reasonCaptor.capture());
        assertEquals(AllocationConstants.STATUS_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleRow() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "取消回收", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源回收记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_persistsAuditAndIdempotency() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "取消回收", operator, "k", "fp");

        verify(recoveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(320L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.RECOVERY_STATUS_SUBMITTED), eq(AllocationConstants.RECOVERY_STATUS_CANCELLED),
                eq(AllocationConstants.ACTION_CANCEL), eq(operator), eq("取消回收"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(320L), eq(1L), eq(2L));
    }
}
