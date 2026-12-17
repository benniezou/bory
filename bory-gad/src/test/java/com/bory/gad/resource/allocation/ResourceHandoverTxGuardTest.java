package com.bory.gad.resource.allocation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.domain.ResourceHandover;
import com.bory.gad.resource.allocation.domain.ResourceHandoverLine;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceHandoverTxService;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 资源交接写事务守卫：建单唯一键翻译与明细落地、草稿修改 CAS 与明细替换、提交 CAS、
 * 接收确认时旧管理归属失效 + 新归属落库（人员/部门目标）+ 档案管理归属回写 + 关联分配 TRANSFER 历史、
 * 驳回/取消审计截断与幂等落键。
 */
class ResourceHandoverTxGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_HANDOVER;

    private ResourceHandoverMapper handoverMapper;

    private ResourceHandoverLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceOwnershipMapper ownershipMapper;

    private ResourceAllocationHistoryMapper historyMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceHandoverTxService txService;

    @BeforeEach
    void setUp() {
        handoverMapper = mock(ResourceHandoverMapper.class);
        lineMapper = mock(ResourceHandoverLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        ownershipMapper = mock(ResourceOwnershipMapper.class);
        historyMapper = mock(ResourceAllocationHistoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceHandoverTxService(handoverMapper, lineMapper, archiveMapper, ownershipMapper,
                historyMapper, auditTrail, idempotencyGuard);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceHandover handover(long id, long companyId, String status) {
        ResourceHandover handover = new ResourceHandover();
        handover.setId(id);
        handover.setCompanyId(companyId);
        handover.setHandoverNo("GAD-RH-000001");
        handover.setHandoverType(AllocationConstants.HANDOVER_TYPE_PERSON_CHANGE);
        handover.setHandoverDate(LocalDateTime.of(2026, 12, 18, 10, 0));
        handover.setFromEmployeeId(4L);
        handover.setToEmployeeId(8L);
        handover.setFromDeptId(3L);
        handover.setToDeptId(6L);
        handover.setReason("人员离职交接");
        handover.setStatus(status);
        return handover;
    }

    private ResourceHandoverLine line(long id, long resourceId, Long allocationId) {
        ResourceHandoverLine line = new ResourceHandoverLine();
        line.setId(id);
        line.setLineNo(1);
        line.setResourceId(resourceId);
        line.setAllocationId(allocationId);
        line.setHandoverQty(BigDecimal.ONE);
        line.setReceiverConfirmed(0);
        return line;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setManagerDeptId(3L);
        resource.setManagerEmployeeId(4L);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_PERSON);
        resource.setStatus(AllocationConstants.RESOURCE_STATUS_IN_USE);
        return resource;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsLinesAuditAndIdempotency() {
        ResourceHandover handover = handover(0L, 1L, null);
        handover.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceHandover>getArgument(0).setId(310L);
            return 1;
        }).when(handoverMapper).insert(any(ResourceHandover.class));
        ResourceHandoverLine line = line(700L, 10L, 300L);

        Long result = txService.create(handover, List.of(line), operator, "k", "fp");

        assertEquals(310L, result);
        verify(handoverMapper).insert(handover);
        assertEquals(AllocationConstants.HANDOVER_STATUS_DRAFT, handover.getStatus());
        assertNotNull(handover.getCreatedAt());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(310L, line.getHandoverId());
        assertEquals(0, line.getReceiverConfirmed());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(AllocationConstants.HANDOVER_STATUS_DRAFT), eq(AllocationConstants.ACTION_CREATE),
                eq(operator), eq("人员离职交接"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(handoverMapper.insert(any(ResourceHandover.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(handover(0L, 1L, null), List.of(line(700L, 10L, 300L)),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("交接单号已存在"));
        verify(lineMapper, never()).insert(any(ResourceHandoverLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        ResourceHandover patch = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(line(700L, 10L, 300L)), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接单已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceHandoverLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replacesLinesAndAudits() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        ResourceHandover patch = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        ResourceHandoverLine line = line(700L, 10L, 300L);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, List.of(line), true, operator, "k", "fp");

        verify(handoverMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(310L, line.getHandoverId());
        assertEquals(0, line.getReceiverConfirmed());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_DRAFT), eq(AllocationConstants.HANDOVER_STATUS_DRAFT),
                eq(AllocationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void update_skipsLinesWhenNotReplacing() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        ResourceHandover patch = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, null, false, operator, "k", "fp");

        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceHandoverLine.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_DRAFT), eq(AllocationConstants.HANDOVER_STATUS_DRAFT),
                eq(AllocationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ submit

    @Test
    void submit_rejectsStaleRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(handoverMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_DRAFT), eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ confirm

    @Test
    void confirm_rejectsStaleRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(), List.of(), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).insert(any(ResourceOwnership.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleLineRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line(700L, 10L, 300L)), List.of(resource(10L, 1L)),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接明细已被他人修改或删除"));
        verify(ownershipMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).insert(any(ResourceOwnership.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleArchiveRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line(700L, 10L, 300L)), List.of(resource(10L, 1L)),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(ownershipMapper).update(isNull(), any());
        verify(ownershipMapper, never()).insert(any(ResourceOwnership.class));
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_employeeTargetWritesOwnershipHistoryAndArchive() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        current.setSubmittedBy(5L);
        ResourceHandoverLine line = line(700L, 10L, 300L);
        ResourceArchive resource = resource(10L, 1L);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line), List.of(resource), operator, "k", "fp");

        verify(handoverMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(ownershipMapper).update(isNull(), any());
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(ownershipMapper).insert(ownershipCaptor.capture());
        ResourceOwnership ownership = ownershipCaptor.getValue();
        assertEquals(1L, ownership.getCompanyId());
        assertEquals(10L, ownership.getResourceId());
        assertEquals(ResourceArchiveConstants.RELATION_MANAGEMENT, ownership.getRelationType());
        assertEquals(ResourceArchiveConstants.OWNER_PERSON, ownership.getOwnerType());
        assertEquals(8L, ownership.getOwnerId());
        assertEquals(8L, ownership.getEmployeeId());
        assertEquals(6L, ownership.getDeptId());
        assertEquals(1, ownership.getIsCurrent());
        assertEquals("人员离职交接", ownership.getChangeReason());
        assertEquals(AllocationConstants.SOURCE_TYPE_HANDOVER, ownership.getSourceType());
        assertEquals(310L, ownership.getSourceId());
        assertEquals(2L, ownership.getConfirmedBy());
        assertNotNull(ownership.getConfirmedAt());
        assertNotNull(ownership.getValidFrom());
        assertNull(ownership.getValidTo());
        assertNotNull(ownership.getCreatedAt());
        ArgumentCaptor<ResourceAllocationHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceAllocationHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        ResourceAllocationHistory history = historyCaptor.getValue();
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(300L, history.getAllocationId());
        assertEquals(AllocationConstants.CHANGE_TYPE_TRANSFER, history.getChangeType());
        assertTrue(history.getBeforeSnapshot().contains("\"managerDeptId\":3"));
        assertTrue(history.getBeforeSnapshot().contains("\"managerEmployeeId\":4"));
        assertTrue(history.getBeforeSnapshot().contains("\"allocationId\":300"));
        assertTrue(history.getAfterSnapshot().contains("\"managerDeptId\":6"));
        assertTrue(history.getAfterSnapshot().contains("\"managerEmployeeId\":8"));
        assertEquals("人员离职交接", history.getChangeReason());
        assertEquals(AllocationConstants.SOURCE_TYPE_HANDOVER, history.getSourceType());
        assertEquals(310L, history.getSourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void confirm_departmentTargetWritesDepartmentOwnershipWithoutHistory() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        current.setToEmployeeId(null);
        current.setToDeptId(6L);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line(700L, 10L, null)), List.of(resource(10L, 1L)),
                operator, "k", "fp");

        verify(ownershipMapper).update(isNull(), any());
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(ownershipMapper).insert(ownershipCaptor.capture());
        ResourceOwnership ownership = ownershipCaptor.getValue();
        assertEquals(ResourceArchiveConstants.RELATION_MANAGEMENT, ownership.getRelationType());
        assertEquals(ResourceArchiveConstants.OWNER_DEPARTMENT, ownership.getOwnerType());
        assertEquals(6L, ownership.getOwnerId());
        assertEquals(6L, ownership.getDeptId());
        assertNull(ownership.getEmployeeId());
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void confirm_withoutTargetSkipsOwnershipAndHistory() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        current.setToEmployeeId(null);
        current.setToDeptId(null);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line(700L, 10L, null)), List.of(resource(10L, 1L)),
                operator, "k", "fp");

        verify(ownershipMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).insert(any(ResourceOwnership.class));
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void confirm_processesMultipleLinesAndSkipsHistoryWithoutAllocation() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line(700L, 10L, 300L), line(701L, 11L, null)),
                List.of(resource(10L, 1L), resource(11L, 1L)), operator, "k", "fp");

        verify(lineMapper, times(2)).update(isNull(), any());
        verify(ownershipMapper, times(2)).update(isNull(), any());
        verify(ownershipMapper, times(2)).insert(any(ResourceOwnership.class));
        verify(archiveMapper, times(2)).update(isNull(), any());
        verify(historyMapper, times(1)).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ reject / cancel

    @Test
    void reject_rejectsStaleRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.reject(current, "物品不符", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void reject_persistsAuditAndIdempotency() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, "物品不符", operator, "k", "fp");

        verify(handoverMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_REJECTED),
                eq(AllocationConstants.ACTION_REJECT), eq(operator), eq("物品不符"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void reject_truncatesOverlongReasonInAudit() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        String longReason = "驳回原因".repeat(200);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_REJECTED),
                eq(AllocationConstants.ACTION_REJECT), eq(operator), reasonCaptor.capture());
        assertEquals(AllocationConstants.STATUS_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleRow() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "取消交接", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源交接单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_persistsAuditAndIdempotency() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "取消交接", operator, "k", "fp");

        verify(handoverMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(310L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.HANDOVER_STATUS_SUBMITTED),
                eq(AllocationConstants.HANDOVER_STATUS_CANCELLED),
                eq(AllocationConstants.ACTION_CANCEL), eq(operator), eq("取消交接"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(310L), eq(1L), eq(2L));
    }
}
