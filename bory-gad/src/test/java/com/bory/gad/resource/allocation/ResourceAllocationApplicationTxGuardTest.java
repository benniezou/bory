package com.bory.gad.resource.allocation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplication;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplicationLine;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationApplicationTxService;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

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
 * 资源分配申请写事务守卫：建单唯一键翻译与明细落地、草稿修改 CAS 与明细替换、
 * 提交/撤回/取消状态与审计截断、审核状态日志+审核留痕（默认理由/明细 CAS）、
 * 交付确认时正式分配/共享部门/分配历史/资源档案回写同事务与幂等落键。
 */
class ResourceAllocationApplicationTxGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_APPLICATION;

    private ResourceAllocationApplicationMapper applicationMapper;

    private ResourceAllocationApplicationLineMapper lineMapper;

    private ResourceAllocationMapper allocationMapper;

    private ResourceAllocationDepartmentMapper departmentMapper;

    private ResourceAllocationHistoryMapper historyMapper;

    private ResourceArchiveMapper archiveMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceAllocationApplicationTxService txService;

    @BeforeEach
    void setUp() {
        applicationMapper = mock(ResourceAllocationApplicationMapper.class);
        lineMapper = mock(ResourceAllocationApplicationLineMapper.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        departmentMapper = mock(ResourceAllocationDepartmentMapper.class);
        historyMapper = mock(ResourceAllocationHistoryMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceAllocationApplicationTxService(applicationMapper, lineMapper, allocationMapper,
                departmentMapper, historyMapper, archiveMapper, auditTrail, idempotencyGuard);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceAllocationApplication application(long id, long companyId, String status) {
        ResourceAllocationApplication app = new ResourceAllocationApplication();
        app.setId(id);
        app.setCompanyId(companyId);
        app.setApplicationNo("GAD-RAP-000001");
        app.setApplicationType(AllocationConstants.APPLICATION_TYPE_LONG_TERM);
        app.setApplicantId(5L);
        app.setApplicantDeptId(6L);
        app.setTargetType(AllocationConstants.TARGET_PERSON);
        app.setTargetEmployeeId(8L);
        app.setPurpose("办公用途");
        app.setExpectedStartAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        app.setExpectedEndAt(LocalDateTime.of(2027, 12, 20, 9, 0));
        app.setStatus(status);
        return app;
    }

    private ResourceAllocationApplicationLine line(long resourceId) {
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(7L);
        line.setLineNo(1);
        line.setResourceId(resourceId);
        line.setRequestedQty(new BigDecimal("2"));
        return line;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setStatus(AllocationConstants.RESOURCE_STATUS_AVAILABLE);
        return resource;
    }

    private ResourceAllocation allocation(String allocationNo, long resourceId) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(99L);
        allocation.setCompanyId(9L);
        allocation.setAllocationNo(allocationNo);
        allocation.setResourceId(resourceId);
        allocation.setStatus(AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        return allocation;
    }

    private ResourceAllocationHistory history(long resourceId) {
        ResourceAllocationHistory history = new ResourceAllocationHistory();
        history.setId(66L);
        history.setCompanyId(9L);
        history.setResourceId(999L);
        history.setAllocationId(998L);
        history.setChangeType(AllocationConstants.CHANGE_TYPE_ALLOCATE);
        history.setOperatorId(99L);
        history.setOperatedAt(LocalDateTime.of(2020, 1, 1, 0, 0));
        history.setCreatedAt(LocalDateTime.of(2020, 1, 1, 0, 0));
        return history;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsLinesAuditAndIdempotency() {
        ResourceAllocationApplication app = application(0L, 1L, null);
        app.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceAllocationApplication>getArgument(0).setId(300L);
            return 1;
        }).when(applicationMapper).insert(any(ResourceAllocationApplication.class));
        ResourceAllocationApplicationLine line = line(10L);

        Long result = txService.create(app, List.of(line), operator, "k", "fp");

        assertEquals(300L, result);
        verify(applicationMapper).insert(app);
        assertEquals(AllocationConstants.APP_STATUS_DRAFT, app.getStatus());
        assertEquals(2L, app.getCreatedBy());
        assertEquals(2L, app.getUpdatedBy());
        assertNotNull(app.getCreatedAt());
        assertNotNull(app.getUpdatedAt());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(300L, line.getApplicationId());
        assertEquals(AllocationConstants.LINE_STATUS_PENDING, line.getLineStatus());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(AllocationConstants.APP_STATUS_DRAFT), eq(AllocationConstants.ACTION_CREATE),
                eq(operator), eq("办公用途"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(applicationMapper.insert(any(ResourceAllocationApplication.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(application(0L, 1L, null), List.of(line(10L)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("分配申请单号已存在"));
        verify(lineMapper, never()).insert(any(ResourceAllocationApplicationLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        ResourceAllocationApplication patch = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(line(10L)), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceAllocationApplicationLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replacesLinesAndAudits() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        ResourceAllocationApplication patch = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        ResourceAllocationApplicationLine line = line(10L);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, List.of(line), true, operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(300L, line.getApplicationId());
        assertEquals(AllocationConstants.LINE_STATUS_PENDING, line.getLineStatus());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_DRAFT), eq(AllocationConstants.APP_STATUS_DRAFT),
                eq(AllocationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void update_skipsLinesWhenNotReplacing() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_RETURNED);
        ResourceAllocationApplication patch = application(300L, 1L, AllocationConstants.APP_STATUS_RETURNED);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, null, false, operator, "k", "fp");

        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceAllocationApplicationLine.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_RETURNED), eq(AllocationConstants.APP_STATUS_RETURNED),
                eq(AllocationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ submit

    @Test
    void submit_rejectsStaleRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_DRAFT), eq(AllocationConstants.APP_STATUS_SUBMITTED),
                eq(AllocationConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ review

    @Test
    void review_rejectsStaleRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(current, AllocationConstants.APP_STATUS_APPROVED, "同意", null,
                        AllocationConstants.REVIEW_ACTION_APPROVE, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logReview(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void review_logsStatusReviewAndLineUpdatesForApproval() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        ResourceAllocationApplicationLine approved = new ResourceAllocationApplicationLine();
        approved.setId(7L);
        approved.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        approved.setApprovedQty(new BigDecimal("2"));
        ResourceAllocationApplicationLine rejectedLine = new ResourceAllocationApplicationLine();
        rejectedLine.setId(8L);
        rejectedLine.setLineStatus(AllocationConstants.LINE_STATUS_REJECTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);

        txService.review(current, AllocationConstants.APP_STATUS_APPROVED, "同意", List.of(approved, rejectedLine),
                AllocationConstants.REVIEW_ACTION_APPROVE, operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(lineMapper, times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(AllocationConstants.ACTION_REVIEW), eq(operator), eq("同意"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RAP-000001"),
                eq(AllocationConstants.REVIEW_ACTION_APPROVE),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(operator), eq("同意"), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void review_usesDefaultReasonWhenCommentMissingForApproval() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.review(current, AllocationConstants.APP_STATUS_APPROVED, null, null,
                AllocationConstants.REVIEW_ACTION_APPROVE, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(AllocationConstants.ACTION_REVIEW), eq(operator), eq("审核通过"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RAP-000001"),
                eq(AllocationConstants.REVIEW_ACTION_APPROVE),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(operator), isNull(), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void review_usesCommentAsAuditReasonForRejection() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.review(current, AllocationConstants.APP_STATUS_REJECTED, "资料不全", null,
                AllocationConstants.REVIEW_ACTION_REJECT, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_REJECTED),
                eq(AllocationConstants.ACTION_REVIEW), eq(operator), eq("资料不全"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RAP-000001"),
                eq(AllocationConstants.REVIEW_ACTION_REJECT),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_REJECTED),
                eq(operator), eq("资料不全"), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void review_usesDefaultReturnedReasonAndAction() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.review(current, AllocationConstants.APP_STATUS_RETURNED, null, null,
                AllocationConstants.REVIEW_ACTION_RETURN, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_RETURNED),
                eq(AllocationConstants.ACTION_REVIEW), eq(operator), eq("审核退回"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RAP-000001"),
                eq(AllocationConstants.REVIEW_ACTION_RETURN),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_RETURNED),
                eq(operator), isNull(), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void review_rejectsStaleLineRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        ResourceAllocationApplicationLine approved = new ResourceAllocationApplicationLine();
        approved.setId(7L);
        approved.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        approved.setApprovedQty(new BigDecimal("2"));
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(current, AllocationConstants.APP_STATUS_APPROVED, "同意", List.of(approved),
                        AllocationConstants.REVIEW_ACTION_APPROVE, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请明细已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logReview(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void review_truncatesOverlongCommentInStatusLog() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        String longComment = "审核意见".repeat(150);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.review(current, AllocationConstants.APP_STATUS_APPROVED, longComment, null,
                AllocationConstants.REVIEW_ACTION_APPROVE, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(AllocationConstants.ACTION_REVIEW), eq(operator), reasonCaptor.capture());
        assertEquals(AllocationConstants.STATUS_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RAP-000001"),
                eq(AllocationConstants.REVIEW_ACTION_APPROVE),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_APPROVED),
                eq(operator), eq(longComment), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ confirm

    @Test
    void confirm_persistsAllocationDepartmentsHistoryAndArchive() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(7L);
        line.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        line.setApprovedQty(new BigDecimal("1"));
        ResourceArchive resource = resource(10L, 1L);
        ResourceAllocation allocation = allocation("GAD-RA-000001", 10L);
        ResourceAllocationDepartment dept = new ResourceAllocationDepartment();
        dept.setId(88L);
        dept.setAllocationId(77L);
        dept.setCompanyId(9L);
        dept.setDeptId(6L);
        dept.setStatus(AllocationConstants.DEPT_STATUS_ACTIVE);
        dept.setCreatedAt(LocalDateTime.of(2020, 1, 1, 0, 0));
        ResourceAllocationHistory history = history(10L);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        doAnswer(invocation -> {
            invocation.<ResourceAllocation>getArgument(0).setId(301L);
            return 1;
        }).when(allocationMapper).insert(any(ResourceAllocation.class));
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line), List.of(resource), List.of(allocation),
                List.of(List.of(dept)), List.of(history), operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(allocationMapper).insert(allocation);
        assertEquals(301L, allocation.getId());
        assertEquals(1L, allocation.getCompanyId());
        assertNotNull(allocation.getCreatedAt());
        verify(departmentMapper).insert(dept);
        assertNull(dept.getId());
        assertEquals(301L, dept.getAllocationId());
        assertEquals(1L, dept.getCompanyId());
        assertNotNull(dept.getCreatedAt());
        verify(historyMapper).insert(history);
        assertNull(history.getId());
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(301L, history.getAllocationId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_APPROVED), eq(AllocationConstants.APP_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_ALLOCATE_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void confirm_rejectsStaleApplicationRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(), List.of(), List.of(), List.of(), List.of(),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(allocationMapper, never()).insert(any(ResourceAllocation.class));
        verify(departmentMapper, never()).insert(any(ResourceAllocationDepartment.class));
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_translatesDuplicateAllocationNo() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(7L);
        line.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(allocationMapper.insert(any(ResourceAllocation.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(resource(10L, 1L)),
                        List.of(allocation("GAD-RA-000001", 10L)),
                        Arrays.asList((List<ResourceAllocationDepartment>) null),
                        List.of(history(10L)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("分配单号已存在"));
        verify(departmentMapper, never()).insert(any(ResourceAllocationDepartment.class));
        verify(historyMapper, never()).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleLineRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(7L);
        line.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(resource(10L, 1L)),
                        List.of(allocation("GAD-RA-000001", 10L)),
                        Arrays.asList((List<ResourceAllocationDepartment>) null),
                        List.of(history(10L)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请明细已被他人修改或删除"));
        verify(allocationMapper, never()).insert(any(ResourceAllocation.class));
        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleArchiveRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(7L);
        line.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(resource(10L, 1L)),
                        List.of(allocation("GAD-RA-000001", 10L)),
                        Arrays.asList((List<ResourceAllocationDepartment>) null),
                        List.of(history(10L)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(historyMapper).insert(any(ResourceAllocationHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_handlesMultipleAllocationsAndNullDepartments() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        ResourceAllocationApplicationLine line1 = new ResourceAllocationApplicationLine();
        line1.setId(7L);
        line1.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        ResourceAllocationApplicationLine line2 = new ResourceAllocationApplicationLine();
        line2.setId(8L);
        line2.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
        ResourceAllocationDepartment dept = new ResourceAllocationDepartment();
        dept.setDeptId(6L);
        AtomicLong ids = new AtomicLong(301L);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        doAnswer(invocation -> {
            invocation.<ResourceAllocation>getArgument(0).setId(ids.getAndIncrement());
            return 1;
        }).when(allocationMapper).insert(any(ResourceAllocation.class));
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line1, line2), List.of(resource(10L, 1L), resource(11L, 1L)),
                List.of(allocation("GAD-RA-000001", 10L), allocation("GAD-RA-000002", 11L)),
                Arrays.asList(null, List.of(dept)),
                List.of(history(10L), history(11L)), operator, "k", "fp");

        verify(allocationMapper, times(2)).insert(any(ResourceAllocation.class));
        verify(departmentMapper, times(1)).insert(dept);
        assertEquals(302L, dept.getAllocationId());
        verify(historyMapper, times(2)).insert(any(ResourceAllocationHistory.class));
        verify(archiveMapper, times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_APPROVED), eq(AllocationConstants.APP_STATUS_CONFIRMED),
                eq(AllocationConstants.ACTION_CONFIRM), eq(operator),
                eq(AllocationConstants.DEFAULT_ALLOCATE_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ withdraw / cancel

    @Test
    void withdraw_persistsAuditAndIdempotency() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.withdraw(current, "不需要了", operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_WITHDRAWN),
                eq(AllocationConstants.ACTION_WITHDRAW), eq(operator), eq("不需要了"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void withdraw_rejectsStaleRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.withdraw(current, "不需要了", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void withdraw_truncatesOverlongReasonInAudit() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        String longReason = "撤回原因".repeat(200);
        when(applicationMapper.update(any(), any())).thenReturn(1);

        txService.withdraw(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_WITHDRAWN),
                eq(AllocationConstants.ACTION_WITHDRAW), eq(operator), reasonCaptor.capture());
        assertEquals(AllocationConstants.STATUS_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void cancel_marksLinesCancelledAndAudits() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(3);

        txService.cancel(current, "需求取消", operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(AllocationConstants.APP_STATUS_SUBMITTED), eq(AllocationConstants.APP_STATUS_CANCELLED),
                eq(AllocationConstants.ACTION_CANCEL), eq(operator), eq("需求取消"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "需求取消", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分配申请单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
