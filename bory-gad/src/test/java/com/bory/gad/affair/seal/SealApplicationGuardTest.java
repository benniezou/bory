package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationReviewRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUseRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.service.impl.SealApplicationServiceImpl;
import com.bory.gad.affair.seal.service.impl.SealApplicationTxService;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/**
 * 用印申请与实际用印：编号生成、提交需印章启用、审核角色分离（申请人/制单人不得自审）、
 * 仅申请人可确认、用印操作人不得为申请人或审核人、取消守卫与业务历史留痕。
 */
class SealApplicationGuardTest extends Affair2BGuardTestBase {

    private SealApplicationTxService txService;

    private SealApplicationMapper applicationMapper;

    private SealMapper sealMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IAffairHistoryService historyService;

    private ObjectMapper objectMapper;

    private SealApplicationServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() throws Exception {
        txService = mock(SealApplicationTxService.class);
        applicationMapper = mock(SealApplicationMapper.class);
        sealMapper = mock(SealMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IAffairHistoryService.class);
        objectMapper = mock(ObjectMapper.class);
        service = new SealApplicationServiceImpl(txService, applicationMapper, sealMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, historyService, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(SealApplicationConstants.NUMBER_APPLICATION, 1L)).thenReturn("GAD-SA-000001");
        when(numberGenerator.next(SealApplicationConstants.NUMBER_USAGE, 1L)).thenReturn("GAD-SU-000001");
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"snapshot\":true}");
        when(sealMapper.selectOne(any())).thenReturn(seal(100L, SealConstants.STATUS_ACTIVE));
    }

    private SealApplicationUpsertRequest createRequest() {
        SealApplicationUpsertRequest request = new SealApplicationUpsertRequest();
        request.setCompanyId(1L);
        request.setSealId(100L);
        request.setDocumentTitle("采购合同");
        request.setDocumentType("contract");
        request.setDocumentCount(2);
        request.setSealCount(3);
        request.setUsagePurpose("项目签约");
        return request;
    }

    private Seal seal(long id, String status) {
        Seal seal = new Seal();
        seal.setId(id);
        seal.setCompanyId(1L);
        seal.setSealCode("SEAL-001");
        seal.setSealName("公司公章");
        seal.setSealStatus(status);
        return seal;
    }

    private SealApplication application(long id, String status, long applicantId, Long reviewedBy) {
        SealApplication app = new SealApplication();
        app.setId(id);
        app.setCompanyId(1L);
        app.setSealApplicationNo("GAD-SA-000001");
        app.setSealId(100L);
        app.setApplicantId(applicantId);
        app.setApplicantName("user-" + applicantId);
        app.setDocumentTitle("采购合同");
        app.setDocumentType("CONTRACT");
        app.setDocumentCount(2);
        app.setSealCount(3);
        app.setApplicationStatus(status);
        app.setReviewedBy(reviewedBy);
        app.setCreatedBy(applicantId);
        return app;
    }

    private SealApplicationReviewRequest review(String decision, String comment) {
        SealApplicationReviewRequest request = new SealApplicationReviewRequest();
        request.setDecision(decision);
        request.setComment(comment);
        return request;
    }

    private SealApplicationActionRequest action(String reason) {
        SealApplicationActionRequest request = new SealApplicationActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesNumberDefaultsDraftAndRecordsHistory() throws Exception {
        when(txService.create(any(SealApplication.class), eq(operator), eq("k"), anyString())).thenReturn(30L);

        String result = service.create(createRequest(), "k");

        assertEquals("30", result);
        ArgumentCaptor<SealApplication> captor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        SealApplication saved = captor.getValue();
        assertEquals(SealApplicationConstants.STATUS_DRAFT, saved.getApplicationStatus());
        assertEquals("GAD-SA-000001", saved.getSealApplicationNo());
        assertEquals(2L, saved.getApplicantId());
        assertEquals("user-2", saved.getApplicantName());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals("CONTRACT", saved.getDocumentType());
        assertEquals(2, saved.getDocumentCount());
        assertEquals(3, saved.getSealCount());
        assertEquals(1L, saved.getCompanyId());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(30L),
                eq(AffairHistoryConstants.CHANGE_CREATE), isNull(), anyString(), isNull(), eq(2L));
    }

    @Test
    void create_validatesRequiredFieldsAndSeal() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        SealApplicationUpsertRequest noSeal = createRequest();
        noSeal.setSealId(null);
        ServiceException exSeal = assertThrows(ServiceException.class, () -> service.create(noSeal, "k"));
        assertTrue(exSeal.getMessage().contains("印章ID不能为空"));

        when(sealMapper.selectOne(any())).thenReturn(null);
        ServiceException exSealMissing = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exSealMissing.getMessage().contains("印章不存在或无权访问"));
        when(sealMapper.selectOne(any())).thenReturn(seal(100L, SealConstants.STATUS_ACTIVE));

        SealApplicationUpsertRequest noTitle = createRequest();
        noTitle.setDocumentTitle(" ");
        ServiceException exTitle = assertThrows(ServiceException.class, () -> service.create(noTitle, "k"));
        assertTrue(exTitle.getMessage().contains("用印文件名称不能为空"));

        SealApplicationUpsertRequest badType = createRequest();
        badType.setDocumentType("MEMO");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("文件类型不正确"));

        SealApplicationUpsertRequest zeroDocs = createRequest();
        zeroDocs.setDocumentCount(0);
        ServiceException exDocs = assertThrows(ServiceException.class, () -> service.create(zeroDocs, "k"));
        assertTrue(exDocs.getMessage().contains("用印份数必须大于等于 1"));

        SealApplicationUpsertRequest zeroSeals = createRequest();
        zeroSeals.setSealCount(0);
        ServiceException exSeals = assertThrows(ServiceException.class, () -> service.create(zeroSeals, "k"));
        assertTrue(exSeals.getMessage().contains("盖章次数必须大于等于 1"));

        SealApplicationUpsertRequest noPurpose = createRequest();
        noPurpose.setUsagePurpose(" ");
        ServiceException exPurpose = assertThrows(ServiceException.class, () -> service.create(noPurpose, "k"));
        assertTrue(exPurpose.getMessage().contains("用印用途不能为空"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_onlyDraftOrReturnedAllowed() {
        SealApplicationUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少用印申请ID"));

        SealApplicationUpsertRequest request = createRequest();
        request.setId(20L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_SUBMITTED, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿或已退回的用印申请可修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_returnedSucceedsAndRecordsHistory() throws Exception {
        SealApplicationUpsertRequest request = createRequest();
        request.setId(20L);
        request.setDocumentTitle("修订后的合同");
        SealApplication current = application(20L, SealApplicationConstants.STATUS_RETURNED, 9L, null);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);

        service.update(request, "k");

        verify(txService).update(eq(1L), eq(current), any(SealApplication.class), eq(operator), eq("k"),
                anyString());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void submit_requiresSubmittableAndActiveSeal() throws Exception {
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_SUBMITTED, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.submit(1L, 20L, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿或已退回的用印申请可提交，当前状态：SUBMITTED"));

        when(txService.selectInCompany(1L, 21L)).thenReturn(application(21L,
                SealApplicationConstants.STATUS_DRAFT, 9L, null));
        when(sealMapper.selectOne(any())).thenReturn(seal(100L, SealConstants.STATUS_DRAFT));
        ServiceException exSeal = assertThrows(ServiceException.class, () -> service.submit(1L, 21L, "k"));
        assertTrue(exSeal.getMessage().contains("印章未启用，不能提交用印申请"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(sealMapper.selectOne(any())).thenReturn(seal(100L, SealConstants.STATUS_ACTIVE));
        when(txService.selectInCompany(1L, 22L)).thenReturn(application(22L,
                SealApplicationConstants.STATUS_RETURNED, 9L, null));
        service.submit(1L, 22L, "k");
        ArgumentCaptor<SealApplication> captor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).transition(eq(1L), eq(22L), eq(SealApplicationConstants.STATUS_RETURNED),
                captor.capture(), eq(SealApplicationConstants.ACTION_SUBMIT), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(SealApplicationConstants.STATUS_SUBMITTED, captor.getValue().getApplicationStatus());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(22L),
                eq(AffairHistoryConstants.CHANGE_SUBMIT), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void review_validatesDecisionAndComment() {
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, review(" ", "意见"), "k"));
        assertTrue(exBlank.getMessage().contains("审核决定不能为空"));

        ServiceException exInvalid = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, review("OK", "意见"), "k"));
        assertTrue(exInvalid.getMessage().contains("审核决定不正确，仅支持 APPROVED/REJECTED/RETURNED"));

        ServiceException exReject = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, review("REJECTED", " "), "k"));
        assertTrue(exReject.getMessage().contains("驳回意见不能为空"));

        ServiceException exReturn = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, review("RETURNED", null), "k"));
        assertTrue(exReturn.getMessage().contains("退回意见不能为空"));
        verify(txService, never()).selectInCompany(any(), any());
    }

    @Test
    void review_rejectsSelfReviewAndWrongStatus() {
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_APPROVED, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.review(1L, 20L, review("APPROVED", "同意"), "k"));
        assertTrue(exStatus.getMessage().contains("仅已提交的用印申请可审核，当前状态：APPROVED"));

        when(txService.selectInCompany(1L, 21L)).thenReturn(application(21L,
                SealApplicationConstants.STATUS_SUBMITTED, 2L, null));
        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.review(1L, 21L, review("APPROVED", "同意"), "k"));
        assertTrue(exApplicant.getMessage().contains("审核人不能是申请人或制单人本人，请交由他人处理"));

        SealApplication createdBySelf = application(22L, SealApplicationConstants.STATUS_SUBMITTED, 9L, null);
        createdBySelf.setCreatedBy(2L);
        when(txService.selectInCompany(1L, 22L)).thenReturn(createdBySelf);
        ServiceException exCreator = assertThrows(ServiceException.class,
                () -> service.review(1L, 22L, review("APPROVED", "同意"), "k"));
        assertTrue(exCreator.getMessage().contains("审核人不能是申请人或制单人本人，请交由他人处理"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void review_approvedByOtherSucceeds() throws Exception {
        SealApplication current = application(20L, SealApplicationConstants.STATUS_SUBMITTED, 9L, null);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);

        service.review(1L, 20L, review("approved", "同意用印"), "k");

        ArgumentCaptor<SealApplication> captor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).review(eq(1L), eq(20L), eq("GAD-SA-000001"),
                eq(SealApplicationConstants.STATUS_SUBMITTED), captor.capture(), isNull(), eq("APPROVED"),
                eq("同意用印"), eq(SealApplicationConstants.ACTION_REVIEW), eq(operator), eq("k"), anyString());
        SealApplication patch = captor.getValue();
        assertEquals(SealApplicationConstants.STATUS_APPROVED, patch.getApplicationStatus());
        assertEquals(SealApplicationConstants.DECISION_APPROVED, patch.getReviewResult());
        assertEquals(2L, patch.getReviewedBy());
        assertNotNull(patch.getReviewedAt());
        assertEquals("同意用印", patch.getReviewComment());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_REVIEW), anyString(), anyString(), eq("同意用印"), eq(2L));
    }

    @Test
    void confirm_onlyApplicantCanConfirm() throws Exception {
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_SUBMITTED, 2L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.confirm(1L, 20L, "k"));
        assertTrue(exStatus.getMessage().contains("仅审核通过的用印申请可确认，当前状态：SUBMITTED"));

        when(txService.selectInCompany(1L, 21L)).thenReturn(application(21L,
                SealApplicationConstants.STATUS_APPROVED, 9L, 2L));
        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 21L, "k"));
        assertTrue(exApplicant.getMessage().contains("仅申请人本人可确认用印申请"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(txService.selectInCompany(1L, 22L)).thenReturn(application(22L,
                SealApplicationConstants.STATUS_APPROVED, 2L, 9L));
        service.confirm(1L, 22L, "k");
        ArgumentCaptor<SealApplication> captor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).transition(eq(1L), eq(22L), eq(SealApplicationConstants.STATUS_APPROVED),
                captor.capture(), eq(SealApplicationConstants.ACTION_CONFIRM), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(SealApplicationConstants.STATUS_APPROVED, captor.getValue().getApplicationStatus());
        assertNotNull(captor.getValue().getApplicantConfirmedAt());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(22L),
                eq(AffairHistoryConstants.CHANGE_CONFIRM), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void confirm_alreadyConfirmedReturnsSilently() throws Exception {
        SealApplication current = application(20L, SealApplicationConstants.STATUS_APPROVED, 2L, 9L);
        current.setApplicantConfirmedAt(LocalDateTime.now());
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);

        service.confirm(1L, 20L, "k");

        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(historyService, never()).record(any(), anyString(), any(), anyString(), any(), anyString(),
                any(), any());
    }

    @Test
    void use_requiresApprovedAndSeparatesRoles() {
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_DRAFT, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.use(1L, 20L, null, "k"));
        assertTrue(exStatus.getMessage().contains("仅审核通过的用印申请可实际用印，当前状态：DRAFT"));

        when(txService.selectInCompany(1L, 21L)).thenReturn(application(21L,
                SealApplicationConstants.STATUS_APPROVED, 9L, 2L));
        ServiceException exReviewer = assertThrows(ServiceException.class,
                () -> service.use(1L, 21L, null, "k"));
        assertTrue(exReviewer.getMessage().contains("用印操作人不能是审核人本人，请交由他人执行"));

        when(txService.selectInCompany(1L, 22L)).thenReturn(application(22L,
                SealApplicationConstants.STATUS_APPROVED, 2L, 9L));
        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.use(1L, 22L, null, "k"));
        assertTrue(exApplicant.getMessage().contains("用印操作人不能是申请人本人，请交由他人执行"));
        verify(txService, never()).use(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void use_generatesUsageNoAndTransitionsToUsed() throws Exception {
        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_APPROVED, 9L, 8L));
        when(txService.use(eq(1L), any(SealApplication.class), any(SealApplication.class),
                any(SealUsageRecord.class), eq(operator), eq("k"), anyString())).thenReturn(88L);
        SealApplicationUseRequest request = new SealApplicationUseRequest();
        request.setActualDocumentCount(2);
        request.setActualSealCount(3);
        request.setUsageResult("completed");
        request.setUsageRemark("已现场盖章");

        String result = service.use(1L, 20L, request, "k");

        assertEquals("88", result);
        ArgumentCaptor<SealUsageRecord> usageCaptor = ArgumentCaptor.forClass(SealUsageRecord.class);
        ArgumentCaptor<SealApplication> patchCaptor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).use(eq(1L), any(SealApplication.class), patchCaptor.capture(),
                usageCaptor.capture(), eq(operator), eq("k"), anyString());
        SealUsageRecord usage = usageCaptor.getValue();
        assertEquals("GAD-SU-000001", usage.getUsageNo());
        assertEquals(20L, usage.getApplicationId());
        assertEquals(100L, usage.getSealId());
        assertEquals("采购合同", usage.getDocumentTitle());
        assertEquals(2, usage.getActualDocumentCount());
        assertEquals(3, usage.getActualSealCount());
        assertEquals(2L, usage.getUsedBy());
        assertEquals(SealApplicationConstants.USAGE_RESULT_COMPLETED, usage.getUsageResult());
        assertEquals("已现场盖章", usage.getUsageRemark());
        assertNotNull(usage.getUsedAt());
        assertEquals(SealApplicationConstants.STATUS_USED, patchCaptor.getValue().getApplicationStatus());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_CONFIRM), anyString(), anyString(),
                eq("实际用印：GAD-SU-000001"), eq(2L));
    }

    @Test
    void use_defaultsCountsAndValidatesUsage() {
        ServiceException exResult = assertThrows(ServiceException.class,
                () -> service.use(1L, 20L, badUsageResult("BROKEN"), "k"));
        assertTrue(exResult.getMessage().contains("用印结果不正确，仅支持 COMPLETED/VOID/ABNORMAL"));

        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_APPROVED, 9L, 8L));

        SealApplicationUseRequest zeroDocs = new SealApplicationUseRequest();
        zeroDocs.setActualDocumentCount(0);
        ServiceException exDocs = assertThrows(ServiceException.class, () -> service.use(1L, 20L, zeroDocs, "k"));
        assertTrue(exDocs.getMessage().contains("实际用印份数必须大于等于 1"));

        SealApplicationUseRequest zeroSeals = new SealApplicationUseRequest();
        zeroSeals.setActualSealCount(0);
        ServiceException exSeals = assertThrows(ServiceException.class,
                () -> service.use(1L, 20L, zeroSeals, "k"));
        assertTrue(exSeals.getMessage().contains("实际盖章次数必须大于等于 1"));

        when(txService.use(eq(1L), any(SealApplication.class), any(SealApplication.class),
                any(SealUsageRecord.class), eq(operator), eq("k"), anyString())).thenReturn(89L);

        assertEquals("89", service.use(1L, 20L, null, "k"));

        ArgumentCaptor<SealUsageRecord> usageCaptor = ArgumentCaptor.forClass(SealUsageRecord.class);
        verify(txService).use(eq(1L), any(SealApplication.class), any(SealApplication.class),
                usageCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(2, usageCaptor.getValue().getActualDocumentCount());
        assertEquals(3, usageCaptor.getValue().getActualSealCount());
        assertEquals(SealApplicationConstants.USAGE_RESULT_COMPLETED, usageCaptor.getValue().getUsageResult());
        assertNotNull(usageCaptor.getValue().getUsedAt());
    }

    private SealApplicationUseRequest badUsageResult(String usageResult) {
        SealApplicationUseRequest request = new SealApplicationUseRequest();
        request.setUsageResult(usageResult);
        return request;
    }

    @Test
    void cancel_requiresReasonAndCancellableStatus() throws Exception {
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, null, "k"));
        assertTrue(exNull.getMessage().contains("取消原因不能为空"));

        when(txService.selectInCompany(1L, 20L)).thenReturn(application(20L,
                SealApplicationConstants.STATUS_USED, 9L, 8L));
        ServiceException exUsed = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, action("不需要了"), "k"));
        assertTrue(exUsed.getMessage().contains("当前状态不可取消，当前状态：USED"));

        when(txService.selectInCompany(1L, 21L)).thenReturn(application(21L,
                SealApplicationConstants.STATUS_APPROVED, 9L, 8L));
        service.cancel(1L, 21L, action("计划变更"), "k");
        ArgumentCaptor<SealApplication> captor = ArgumentCaptor.forClass(SealApplication.class);
        verify(txService).transition(eq(1L), eq(21L), eq(SealApplicationConstants.STATUS_APPROVED),
                captor.capture(), eq(SealApplicationConstants.ACTION_CANCEL), eq("计划变更"), eq(operator),
                eq("k"), anyString());
        assertEquals(SealApplicationConstants.STATUS_CANCELLED, captor.getValue().getApplicationStatus());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_SEAL), eq(21L),
                eq(AffairHistoryConstants.CHANGE_CANCEL), anyString(), anyString(), eq("计划变更"), eq(2L));
    }

    @Test
    void submit_companyIsolationAndIdempotentReplay() {
        when(txService.selectInCompany(2L, 20L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.submit(2L, 20L, "k"));
        assertTrue(exMissing.getMessage().contains("用印申请不存在或无权访问"));

        ServiceException exNoCompany = assertThrows(ServiceException.class, () -> service.submit(null, 20L, "k"));
        assertTrue(exNoCompany.getMessage().contains("缺少公司ID"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        assertEquals("7", service.create(createRequest(), "k"));
        verify(sealMapper, never()).selectOne(any());
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void historyFailureDoesNotBlockCreate() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("serialize boom"));
        when(txService.create(any(SealApplication.class), eq(operator), eq("k"), anyString())).thenReturn(31L);

        assertEquals("31", service.create(createRequest(), "k"));
        verify(txService).create(any(SealApplication.class), eq(operator), eq("k"), anyString());
    }
}
