package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.vehicle.operation.constants.VehicleApplicationConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationQuery;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationReviewRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationReviewMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleApplicationServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleApplicationTxService;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用车申请：编号默认草稿、仅草稿可改/可提交、审核角色分离（申请人/制单人不得审核自己）、
 * 审核级别防重与退回/驳回分支、仅申请人本人可撤回、可取消状态守卫、详情含审核记录。
 */
class VehicleApplicationGuardTest extends VehicleOperationGuardTestBase {

    private VehicleApplicationTxService txService;

    private VehicleApplicationReviewMapper reviewMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private ObjectMapper objectMapper;

    private VehicleApplicationServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        txService = mock(VehicleApplicationTxService.class);
        reviewMapper = mock(VehicleApplicationReviewMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        objectMapper = mock(ObjectMapper.class);
        service = new VehicleApplicationServiceImpl(txService, reviewMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleApplicationConstants.NUMBER_APPLICATION, null))
                .thenReturn("GAD-VAP-000001");
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"snapshot\":true}");
    }

    private VehicleApplicationUpsertRequest createRequest() {
        VehicleApplicationUpsertRequest request = new VehicleApplicationUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setApplicantId(100L);
        request.setApplicantName("张三");
        request.setDepartmentId(20L);
        request.setDepartmentName("行政部");
        request.setContactMobile("13800000000");
        request.setApplicationType("official");
        request.setTravelPurpose("客户拜访");
        request.setPassengerCount(2);
        request.setDepartureLocationId(301L);
        request.setDepartureAddress("总部");
        request.setDestinationLocationId(302L);
        request.setDestinationAddress("客户处");
        request.setPlannedDepartureAt(LocalDateTime.now().plusDays(1));
        request.setPlannedReturnAt(LocalDateTime.now().plusDays(1).plusHours(4));
        request.setVehicleCategoryId(401L);
        request.setRemark("备注");
        return request;
    }

    private VehicleApplication application(long id, String status) {
        VehicleApplication application = new VehicleApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setSiteId(10L);
        application.setApplicationNo("GAD-VAP-000001");
        application.setApplicantId(100L);
        application.setApplicantName("张三");
        application.setApplicationType("OFFICIAL");
        application.setTravelPurpose("客户拜访");
        application.setPassengerCount(2);
        application.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        application.setPlannedReturnAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        application.setApplicationStatus(status);
        application.setReviewLevel(0);
        application.setReviewResult(VehicleApplicationConstants.REVIEW_PENDING);
        application.setVersion(0);
        application.setCreatedBy(100L);
        application.setUpdatedBy(100L);
        return application;
    }

    private VehicleApplicationReviewRequest reviewRequest(String result, String comment) {
        VehicleApplicationReviewRequest request = new VehicleApplicationReviewRequest();
        request.setReviewResult(result);
        request.setReviewComment(comment);
        return request;
    }

    private VehicleActionRequest actionRequest(String reason) {
        VehicleActionRequest request = new VehicleActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesNumberAndDefaultsDraft() {
        when(txService.create(any(VehicleApplication.class), eq(operator), eq("k"), anyString()))
                .thenReturn(10L);

        String result = service.create(createRequest(), "k");

        assertEquals("10", result);
        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleApplication saved = captor.getValue();
        assertEquals(VehicleApplicationConstants.STATUS_DRAFT, saved.getApplicationStatus());
        assertEquals(VehicleApplicationConstants.REVIEW_PENDING, saved.getReviewResult());
        assertEquals(0, saved.getReviewLevel());
        assertNull(saved.getSubmittedAt());
        assertEquals(0, saved.getVersion());
        assertEquals("GAD-VAP-000001", saved.getApplicationNo());
        assertEquals("OFFICIAL", saved.getApplicationType());
        assertEquals(100L, saved.getApplicantId());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());
        assertEquals(1L, saved.getCompanyId());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_replaysIdempotentResultWithoutGeneratingNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(99L);

        String result = service.create(createRequest(), "k");

        assertEquals("99", result);
        verify(txService, never()).create(any(VehicleApplication.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesBasicRequiredFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleApplicationUpsertRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleApplicationUpsertRequest noApplicant = createRequest();
        noApplicant.setApplicantId(null);
        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.create(noApplicant, "k"));
        assertTrue(exApplicant.getMessage().contains("申请人ID不能为空"));

        VehicleApplicationUpsertRequest noName = createRequest();
        noName.setApplicantName(" ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertTrue(exName.getMessage().contains("申请人姓名不能为空"));

        VehicleApplicationUpsertRequest noPurpose = createRequest();
        noPurpose.setTravelPurpose("");
        ServiceException exPurpose = assertThrows(ServiceException.class,
                () -> service.create(noPurpose, "k"));
        assertTrue(exPurpose.getMessage().contains("用车事由不能为空"));

        VehicleApplicationUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_validatesScheduleTypeAndPassengerCount() {
        VehicleApplicationUpsertRequest noDeparture = createRequest();
        noDeparture.setPlannedDepartureAt(null);
        ServiceException exDeparture = assertThrows(ServiceException.class,
                () -> service.create(noDeparture, "k"));
        assertTrue(exDeparture.getMessage().contains("计划出发时间不能为空"));

        VehicleApplicationUpsertRequest badReturn = createRequest();
        LocalDateTime depart = LocalDateTime.now().plusDays(1);
        badReturn.setPlannedDepartureAt(depart);
        badReturn.setPlannedReturnAt(depart);
        ServiceException exReturn = assertThrows(ServiceException.class,
                () -> service.create(badReturn, "k"));
        assertTrue(exReturn.getMessage().contains("计划返回时间必须晚于计划出发时间"));

        VehicleApplicationUpsertRequest badType = createRequest();
        badType.setApplicationType("UNKNOWN");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("用车申请类型不正确"));

        VehicleApplicationUpsertRequest badPassengers = createRequest();
        badPassengers.setPassengerCount(0);
        ServiceException exPassengers = assertThrows(ServiceException.class,
                () -> service.create(badPassengers, "k"));
        assertTrue(exPassengers.getMessage().contains("乘车人数必须大于等于 1"));
    }

    @Test
    void update_onlyDraftAllowedAndApplicantImmutable() {
        VehicleApplicationUpsertRequest request = createRequest();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(ex.getMessage().contains("仅草稿状态的用车申请可修改"));

        VehicleApplication draft = application(10L, VehicleApplicationConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(draft);

        service.update(request, "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).updateDraft(eq(1L), eq(draft), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleApplication patch = captor.getValue();
        assertNull(patch.getApplicantId());
        assertNull(patch.getApplicantName());
        assertEquals("客户拜访", patch.getTravelPurpose());
        assertEquals("OFFICIAL", patch.getApplicationType());
        assertEquals(2L, patch.getUpdatedBy());
    }

    @Test
    void update_rejectsMissingIdAndMissingApplication() {
        VehicleApplicationUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少用车申请ID"));

        VehicleApplicationUpsertRequest missing = createRequest();
        missing.setId(404L);
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(missing, "k"));
        assertTrue(exMissing.getMessage().contains("用车申请不存在或无权访问"));
    }

    @Test
    void submit_movesDraftToSubmitted() {
        VehicleApplication draft = application(10L, VehicleApplicationConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(draft);

        service.submit(1L, 10L, "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleApplicationConstants.STATUS_DRAFT),
                captor.capture(), eq(VehicleApplicationConstants.ACTION_SUBMIT), eq(null), eq(operator),
                eq("k"), anyString());
        VehicleApplication patch = captor.getValue();
        assertEquals(VehicleApplicationConstants.STATUS_SUBMITTED, patch.getApplicationStatus());
        assertNotNull(patch.getSubmittedAt());
        assertEquals(VehicleApplicationConstants.REVIEW_PENDING, patch.getReviewResult());
        assertEquals(2L, patch.getUpdatedBy());
    }

    @Test
    void submit_rejectsNonDraft() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的用车申请可提交"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }

    @Test
    void review_approvesSubmittedApplicationAndRecordsReview() {
        VehicleApplication submitted = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        submitted.setCreatedBy(100L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(submitted);
        when(reviewMapper.selectCount(any())).thenReturn(0L);

        service.review(1L, 10L, reviewRequest("approved", " 同意 "), "k");

        ArgumentCaptor<VehicleApplication> patchCaptor = ArgumentCaptor.forClass(VehicleApplication.class);
        ArgumentCaptor<VehicleApplicationReview> reviewCaptor =
                ArgumentCaptor.forClass(VehicleApplicationReview.class);
        verify(txService).review(eq(1L), eq(submitted), patchCaptor.capture(), reviewCaptor.capture(),
                eq(operator), eq("k"), anyString());
        VehicleApplication patch = patchCaptor.getValue();
        assertEquals(VehicleApplicationConstants.STATUS_APPROVED, patch.getApplicationStatus());
        assertEquals(1, patch.getReviewLevel());
        assertEquals(VehicleApplicationConstants.REVIEW_APPROVED, patch.getReviewResult());
        assertEquals("同意", patch.getReviewComment());
        assertEquals(2L, patch.getReviewedBy());
        assertNotNull(patch.getReviewedAt());
        assertEquals(2L, patch.getUpdatedBy());
        VehicleApplicationReview review = reviewCaptor.getValue();
        assertEquals(1L, review.getCompanyId());
        assertEquals(10L, review.getApplicationId());
        assertEquals(1, review.getReviewLevel());
        assertEquals(2L, review.getReviewerId());
        assertEquals("user-2", review.getReviewerName());
        assertEquals(VehicleApplicationConstants.REVIEW_APPROVED, review.getReviewResult());
        assertEquals("同意", review.getReviewComment());
        assertEquals("{\"snapshot\":true}", review.getReviewSnapshot());
        assertNotNull(review.getReviewedAt());
    }

    @Test
    void review_rejectedResultMovesToRejected() {
        VehicleApplication submitted = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(submitted);
        when(reviewMapper.selectCount(any())).thenReturn(0L);

        service.review(1L, 10L, reviewRequest("REJECTED", "预算不足"), "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).review(eq(1L), eq(submitted), captor.capture(), any(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleApplicationConstants.STATUS_REJECTED, captor.getValue().getApplicationStatus());
        assertEquals(VehicleApplicationConstants.REVIEW_REJECTED, captor.getValue().getReviewResult());
    }

    @Test
    void review_returnedResultMovesBackToDraftWithNextLevel() {
        VehicleApplication underReview = application(10L, VehicleApplicationConstants.STATUS_UNDER_REVIEW);
        underReview.setReviewLevel(1);
        when(txService.selectInCompany(1L, 10L)).thenReturn(underReview);
        when(reviewMapper.selectCount(any())).thenReturn(0L);

        service.review(1L, 10L, reviewRequest("RETURNED", "补充事由"), "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).review(eq(1L), eq(underReview), captor.capture(), any(), eq(operator), eq("k"),
                anyString());
        VehicleApplication patch = captor.getValue();
        assertEquals(VehicleApplicationConstants.STATUS_DRAFT, patch.getApplicationStatus());
        assertEquals(2, patch.getReviewLevel());
        assertEquals(VehicleApplicationConstants.REVIEW_RETURNED, patch.getReviewResult());
    }

    @Test
    void review_rejectsSelfReviewByApplicantOrCreator() {
        VehicleApplication ownAsApplicant = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        ownAsApplicant.setApplicantId(2L);
        ownAsApplicant.setCreatedBy(100L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(ownAsApplicant);

        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest("APPROVED", "同意"), "k"));
        assertTrue(exApplicant.getMessage().contains("申请人不得审核自己的申请"));

        VehicleApplication ownAsCreator = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        ownAsCreator.setApplicantId(100L);
        ownAsCreator.setCreatedBy(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(ownAsCreator);

        ServiceException exCreator = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest("APPROVED", "同意"), "k"));
        assertTrue(exCreator.getMessage().contains("申请人不得审核自己的申请"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void review_rejectsNonReviewableStatus() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_APPROVED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest("APPROVED", "同意"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交或审核中的用车申请可审核"));
    }

    @Test
    void review_rejectsDuplicateLevelAndInvalidResult() {
        VehicleApplication submitted = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(submitted);

        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest(" ", "同意"), "k"));
        assertTrue(exBlank.getMessage().contains("审核结果不能为空"));

        ServiceException exInvalid = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest("OK", "同意"), "k"));
        assertTrue(exInvalid.getMessage().contains("审核结果不正确"));

        when(reviewMapper.selectCount(any())).thenReturn(1L);
        ServiceException exDup = assertThrows(ServiceException.class,
                () -> service.review(1L, 10L, reviewRequest("APPROVED", "同意"), "k"));
        assertTrue(exDup.getMessage().contains("该审核级别的审核记录已存在，不能重复审核"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void withdraw_onlyApplicantCanWithdraw() {
        VehicleApplication submitted = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        submitted.setApplicantId(100L);
        submitted.setCreatedBy(100L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(submitted);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.withdraw(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("仅申请人本人可撤回用车申请"));

        setOperator(100L);
        service.withdraw(1L, 10L, "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleApplicationConstants.STATUS_SUBMITTED),
                captor.capture(), eq(VehicleApplicationConstants.ACTION_WITHDRAW), eq(null), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleApplicationConstants.STATUS_WITHDRAWN, captor.getValue().getApplicationStatus());
        assertEquals(100L, captor.getValue().getUpdatedBy());
    }

    @Test
    void withdraw_rejectsNonWithdrawableStatus() {
        setOperator(100L);
        VehicleApplication draft = application(10L, VehicleApplicationConstants.STATUS_DRAFT);
        draft.setCreatedBy(100L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(draft);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.withdraw(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("仅已提交或审核中的用车申请可撤回"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }

    @Test
    void cancel_allowsCancellableStatusesAndPassesReason() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_APPROVED));

        service.cancel(1L, 10L, actionRequest("行程取消"), "k");

        ArgumentCaptor<VehicleApplication> captor = ArgumentCaptor.forClass(VehicleApplication.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleApplicationConstants.STATUS_APPROVED),
                captor.capture(), eq(VehicleApplicationConstants.ACTION_CANCEL), eq("行程取消"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleApplicationConstants.STATUS_CANCELLED, captor.getValue().getApplicationStatus());
    }

    @Test
    void cancel_rejectsDispatchedOrCompleted() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_DISPATCHED));
        ServiceException exDispatched = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, null, "k"));
        assertTrue(exDispatched.getMessage().contains("当前状态不可取消"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_COMPLETED));
        ServiceException exCompleted = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, null, "k"));
        assertTrue(exCompleted.getMessage().contains("当前状态不可取消"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }

    @Test
    void detail_returnsApplicationWithReviews() {
        VehicleApplication app = application(10L, VehicleApplicationConstants.STATUS_APPROVED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(app);
        VehicleApplicationReview review = new VehicleApplicationReview();
        review.setId(77L);
        review.setApplicationId(10L);
        review.setReviewLevel(1);
        review.setReviewerId(2L);
        review.setReviewerName("user-2");
        review.setReviewResult(VehicleApplicationConstants.REVIEW_APPROVED);
        review.setReviewedAt(LocalDateTime.of(2026, 12, 10, 9, 30, 0));
        when(txService.listReviews(10L)).thenReturn(Collections.singletonList(review));

        VehicleApplicationDetailVO detail = service.detail(1L, 10L);

        assertEquals("10", detail.getId());
        assertEquals("1", detail.getCompanyId());
        assertEquals("100", detail.getApplicantId());
        assertEquals("2026-12-20 08:00:00", detail.getPlannedDepartureAt());
        assertEquals("GAD-VAP-000001", detail.getApplicationNo());
        assertEquals(1, detail.getReviews().size());
        assertEquals("77", detail.getReviews().get(0).getId());
        assertEquals("2026-12-10 09:30:00", detail.getReviews().get(0).getReviewedAt());
        assertEquals(VehicleApplicationConstants.REVIEW_APPROVED, detail.getReviews().get(0).getReviewResult());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleApplicationQuery noCompany = new VehicleApplicationQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleApplicationQuery query = new VehicleApplicationQuery();
        query.setCompanyId(1L);
        query.setKeyword("张三");
        query.setPageSize(500L);
        Page<VehicleApplication> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                application(10L, VehicleApplicationConstants.STATUS_DRAFT)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        VehicleApplicationVO vo = result.getRecords().get(0);
        assertEquals("10", vo.getId());
        assertEquals("张三", vo.getApplicantName());
        assertEquals(VehicleApplicationConstants.STATUS_DRAFT, vo.getApplicationStatus());
    }

    @Test
    void actions_replayIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(10L);

        service.submit(1L, 10L, "k");
        service.withdraw(1L, 10L, "k");
        service.cancel(1L, 10L, actionRequest("取消"), "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }
}
