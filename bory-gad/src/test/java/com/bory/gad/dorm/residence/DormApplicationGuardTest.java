package com.bory.gad.dorm.residence;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.dto.DormApplicationActionRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationReviewMapper;
import com.bory.gad.dorm.residence.service.impl.DormApplicationServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormApplicationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 住宿申请守卫：状态机、单号系统生成、人工确认与审核记录分离、有效分配禁取消、公司隔离与 CAS。 */
class DormApplicationGuardTest extends DormResidenceGuardTestBase {

    private DormApplicationTxService txMock;

    private DormApplicationTxService realTx;

    private DormApplicationMapper applicationMapper;

    private DormApplicationReviewMapper reviewMapper;

    private DormAllocationMapper allocationMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormApplicationTxService.class);
        applicationMapper = mock(DormApplicationMapper.class);
        reviewMapper = mock(DormApplicationReviewMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormApplicationServiceImpl(txMock, applicationMapper, allocationMapper,
                idempotencyGuard, companyScopeResolver);
        realTx = new DormApplicationTxService(applicationMapper, reviewMapper, businessHistoryService,
                auditTrail, idempotencyGuard, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormResidenceConstants.NUMBER_APPLICATION), isNull()))
                .thenReturn("GAD-DA000001");
    }

    @Test
    void stateTransitionMatrixProtectsTerminalAndReviewOnlyStates() {
        assertTrue(DormResidenceConstants.canTransitApplication("DRAFT", "SUBMITTED"));
        assertTrue(DormResidenceConstants.canTransitApplication("DRAFT", "CANCELLED"));
        assertTrue(DormResidenceConstants.canTransitApplication("SUBMITTED", "CONFIRMED"));
        assertTrue(DormResidenceConstants.canTransitApplication("SUBMITTED", "REJECTED"));
        assertTrue(DormResidenceConstants.canTransitApplication("SUBMITTED", "DRAFT"));
        assertTrue(DormResidenceConstants.canTransitApplication("SUBMITTED", "CANCELLED"));
        assertTrue(DormResidenceConstants.canTransitApplication("CONFIRMED", "ALLOCATED"));
        assertTrue(DormResidenceConstants.canTransitApplication("CONFIRMED", "CANCELLED"));
        assertTrue(DormResidenceConstants.canTransitApplication("REJECTED", "SUBMITTED"));
        assertTrue(DormResidenceConstants.canTransitApplication("REJECTED", "CANCELLED"));
        assertFalse(DormResidenceConstants.canTransitApplication("CONFIRMED", "SUBMITTED"));
        assertFalse(DormResidenceConstants.canTransitApplication("ALLOCATED", "CANCELLED"));
        assertFalse(DormResidenceConstants.canTransitApplication("CANCELLED", "DRAFT"));
        assertFalse(DormResidenceConstants.canTransitApplication("DRAFT", "CONFIRMED"));
    }

    private DormApplicationUpsertRequest request() {
        DormApplicationUpsertRequest request = new DormApplicationUpsertRequest();
        request.setCompanyId(1L);
        request.setEmployeeId(9L);
        request.setEmployeeName(" 张三 ");
        request.setDepartmentId(3L);
        request.setDepartmentName(" 行政部 ");
        request.setEmployeeType("FULL_TIME");
        request.setGender("male");
        request.setApplicationType("new");
        request.setRequestedBuildingId(20L);
        request.setRequestedRoomTypeId(30L);
        request.setRequestedCheckinDate(LocalDate.of(2026, 4, 1));
        request.setRequestedCheckoutDate(LocalDate.of(2026, 12, 31));
        request.setApplicationReason(" 新员工入住 ");
        request.setEmergencyContact("李四");
        request.setEmergencyMobile("13800000000");
        return request;
    }

    private DormApplication application(long id, long companyId, String status) {
        DormApplication application = new DormApplication();
        application.setId(id);
        application.setCompanyId(companyId);
        application.setApplicationNo("GAD-DA000009");
        application.setEmployeeId(9L);
        application.setEmployeeName("张三");
        application.setApplicationType("NEW");
        application.setGender("MALE");
        application.setStatus(status);
        application.setCreatedBy(1L);
        application.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        application.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        return application;
    }

    @Test
    void create_rejectsManualApplicationNo() {
        DormApplicationUpsertRequest request = request();
        request.setApplicationNo("GAD-DA999999");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertEquals("住宿申请编号由系统生成，不允许手工指定", ex.getMessage());
        verify(txMock, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_normalizesFieldsAndDelegatesToTx() {
        when(txMock.create(any(DormApplication.class), anyString(), any(), eq("k"), anyString()))
                .thenReturn(501L);
        String result = service.create(request(), "k");
        assertEquals("501", result);
        ArgumentCaptor<DormApplication> captor = ArgumentCaptor.forClass(DormApplication.class);
        verify(txMock).create(captor.capture(), anyString(), eq(operator), eq("k"), anyString());
        DormApplication saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(9L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals("行政部", saved.getDepartmentName());
        assertEquals("MALE", saved.getGender());
        assertEquals("NEW", saved.getApplicationType());
        assertEquals("新员工入住", saved.getApplicationReason());
        assertNull(saved.getApplicationNo());
        assertNull(saved.getStatus());
    }

    @Test
    void txCreate_generatesNumberInTransactionAndWritesHistoryAuditAndIdempotency() {
        when(applicationMapper.insert(any(DormApplication.class))).thenAnswer(inv -> {
            DormApplication app = inv.getArgument(0);
            app.setId(501L);
            return 1;
        });
        DormApplication application = new DormApplication();
        application.setCompanyId(1L);
        application.setEmployeeId(9L);
        application.setEmployeeName("张三");
        application.setApplicationType("NEW");
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_CREATE_REASON;
        Long id = realTx.create(application, reason, operator, "k", "fp-create");
        assertEquals(501L, id);
        assertEquals("GAD-DA000001", application.getApplicationNo());
        assertEquals("DRAFT", application.getStatus());
        assertEquals(2L, application.getCreatedBy());
        verify(numberGenerator).next(DormResidenceConstants.NUMBER_APPLICATION, null);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_APPLICATION), eq(501L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_APPLICATION), eq(501L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq(DormResidenceConstants.ACTION_CREATE),
                eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_APPLICATION), eq("k"), eq("fp-create"),
                eq(501L), eq(1L), eq(2L));
    }

    @Test
    void update_onlyDraftAllowedAndKeepsSystemFields() {
        DormApplication current = application(10L, 1L, "DRAFT");
        when(applicationMapper.selectById(10L)).thenReturn(current);
        DormApplicationUpsertRequest request = request();
        request.setEmployeeName(" 王五 ");
        service.update(10L, request, "k");
        ArgumentCaptor<DormApplication> currentCaptor = ArgumentCaptor.forClass(DormApplication.class);
        ArgumentCaptor<DormApplication> patchCaptor = ArgumentCaptor.forClass(DormApplication.class);
        verify(txMock).update(currentCaptor.capture(), patchCaptor.capture(), anyString(), eq(operator),
                eq("k"), anyString());
        DormApplication patch = patchCaptor.getValue();
        assertEquals("王五", patch.getEmployeeName());
        assertEquals("GAD-DA000009", patch.getApplicationNo());
        assertEquals("DRAFT", patch.getStatus());
        assertEquals(current.getCreatedBy(), patch.getCreatedBy());

        when(applicationMapper.selectById(11L)).thenReturn(application(11L, 1L, "SUBMITTED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(11L, request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的住宿申请可修改", ex.getMessage());
    }

    @Test
    void txUpdate_casZeroRowsThrowsAndSkipsHistory() {
        DormApplication current = application(10L, 1L, "DRAFT");
        DormApplication patch = application(10L, 1L, "DRAFT");
        patch.setEmployeeName("王五");
        when(applicationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, "修改", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("住宿申请"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void submit_allowedFromDraftOrRejectedOnly() {
        DormApplication draft = application(10L, 1L, "DRAFT");
        when(applicationMapper.selectById(10L)).thenReturn(draft);
        service.submit(1L, 10L, "k");
        verify(txMock).submit(eq(draft), anyString(), eq(operator), eq("k"), anyString());

        when(applicationMapper.selectById(12L)).thenReturn(application(12L, 1L, "SUBMITTED"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 12L, "k"));
        assertEquals("当前状态不允许提交住宿申请", ex.getMessage());
    }

    @Test
    void confirm_normalizesResultAndTxAppendsReviewRecordSeparately() {
        DormApplication submitted = application(10L, 1L, "SUBMITTED");
        when(applicationMapper.selectById(10L)).thenReturn(submitted);
        DormApplicationConfirmRequest request = new DormApplicationConfirmRequest();
        request.setReviewResult("approved");
        request.setReviewComment(" 同意入住 ");
        service.confirm(1L, 10L, request, "k");
        ArgumentCaptor<String> resultCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> commentCaptor = ArgumentCaptor.forClass(String.class);
        verify(txMock).confirm(eq(submitted), resultCaptor.capture(), commentCaptor.capture(), anyString(),
                eq(operator), eq("k"), anyString());
        assertEquals("APPROVED", resultCaptor.getValue());
        assertEquals("同意入住", commentCaptor.getValue());
    }

    @Test
    void txConfirm_casUpdatesMainAndInsertsReviewRecordWithAudit() {
        DormApplication submitted = application(10L, 1L, "SUBMITTED");
        when(applicationMapper.update(isNull(), any())).thenReturn(1);
        when(reviewMapper.insert(any(DormApplicationReview.class))).thenAnswer(inv -> {
            DormApplicationReview review = inv.getArgument(0);
            review.setId(601L);
            return 1;
        });
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_CONFIRM_REASON;
        realTx.confirm(submitted, "APPROVED", "同意入住", reason, operator, "k", "fp-confirm");

        ArgumentCaptor<DormApplicationReview> reviewCaptor =
                ArgumentCaptor.forClass(DormApplicationReview.class);
        verify(reviewMapper).insert(reviewCaptor.capture());
        DormApplicationReview review = reviewCaptor.getValue();
        assertEquals(1L, review.getCompanyId());
        assertEquals(10L, review.getApplicationId());
        assertEquals("APPROVED", review.getReviewResult());
        assertEquals(2L, review.getReviewerId());
        assertEquals("同意入住", review.getReviewComment());
        assertTrue(review.getReviewedAt() != null && review.getCreatedAt() != null);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_APPLICATION), eq(10L),
                eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_APPLICATION), eq(10L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("CONFIRMED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_APPLICATION), eq("k"),
                eq("fp-confirm"), eq(10L), eq(1L), eq(2L));
    }

    @Test
    void txConfirm_returnedMapsBackToDraftAndRejectedMapsToRejected() {
        DormApplication submitted = application(10L, 1L, "SUBMITTED");
        when(applicationMapper.update(isNull(), any())).thenReturn(1);

        realTx.confirm(submitted, "RETURNED", "补充材料", "退回", operator, "k", "fp-1");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_APPLICATION), eq(10L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("退回"));

        realTx.confirm(submitted, "REJECTED", "不符合条件", "拒绝", operator, "k", "fp-2");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_APPLICATION), eq(10L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("REJECTED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("拒绝"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.confirm(submitted, "UNKNOWN", null, "x", operator, "k", "fp-3"));
        assertEquals("确认结果不正确：UNKNOWN", ex.getMessage());
    }

    @Test
    void cancel_confirmedBlockedWhenActiveAllocationExists() {
        when(applicationMapper.selectById(10L)).thenReturn(application(10L, 1L, "CONFIRMED"));
        when(allocationMapper.selectCount(any())).thenReturn(1L);
        DormApplicationActionRequest request = new DormApplicationActionRequest();
        request.setReason("取消申请");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, request, "k"));
        assertEquals("住宿申请已存在有效入住分配，不能取消", ex.getMessage());
        verify(txMock, never()).cancel(any(), anyString(), any(), anyString(), anyString());

        when(allocationMapper.selectCount(any())).thenReturn(0L);
        service.cancel(1L, 10L, request, "k");
        verify(txMock).cancel(any(DormApplication.class), eq("取消申请"), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void cancel_terminalStateRejected() {
        when(applicationMapper.selectById(13L)).thenReturn(application(13L, 1L, "CANCELLED"));
        DormApplicationActionRequest request = new DormApplicationActionRequest();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 13L, request, "k"));
        assertEquals("当前状态不允许取消住宿申请", ex.getMessage());
    }

    @Test
    void detail_crossCompanyDenied() {
        when(applicationMapper.selectById(99L)).thenReturn(application(99L, 2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 99L));
        assertEquals("住宿申请不存在或无权访问", ex.getMessage());
    }

    @Test
    void page_requiresCompanyScope() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new com.bory.gad.dorm.residence.dto.DormApplicationQuery()));
        assertTrue(ex.getMessage() != null && !ex.getMessage().isBlank());
    }

    @Test
    void submitAndCancel_fingerprintReplaySkipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(10L);
        service.submit(1L, 10L, "k");
        DormApplicationActionRequest request = new DormApplicationActionRequest();
        service.cancel(1L, 10L, request, "k");
        verify(txMock, never()).submit(any(), anyString(), any(), anyString(), anyString());
        verify(txMock, never()).cancel(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_invalidDateRangeRejected() {
        DormApplicationUpsertRequest request = request();
        request.setRequestedCheckoutDate(request.getRequestedCheckinDate().minusDays(1));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertEquals("预计退宿日期不能早于预计入住日期", ex.getMessage());
    }

    @Test
    void allocationEntityUsedOnlyForGuardServiceWiring() {
        DormAllocation allocation = new DormAllocation();
        allocation.setApplicationId(10L);
        assertEquals(10L, allocation.getApplicationId());
    }
}
