package com.bory.gad.affair.service;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.AffairTestSupport;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.mapper.ServiceItemMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemRequirementMapper;
import com.bory.gad.affair.service.constants.ServiceRequestConstants;
import com.bory.gad.affair.service.domain.ServiceEvaluation;
import com.bory.gad.affair.service.domain.ServiceHandlingRecord;
import com.bory.gad.affair.service.domain.ServiceRequest;
import com.bory.gad.affair.service.domain.ServiceRequestLine;
import com.bory.gad.affair.service.dto.ServiceEvaluationRequest;
import com.bory.gad.affair.service.dto.ServiceRequestLineInput;
import com.bory.gad.affair.service.dto.ServiceRequestUpsertRequest;
import com.bory.gad.affair.service.mapper.ServiceRequestMapper;
import com.bory.gad.affair.service.service.impl.ServiceRequestServiceImpl;
import com.bory.gad.affair.service.service.impl.ServiceRequestTxService;
import com.bory.gad.affair.service.vo.ServiceRequestDetailVO;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/**
 * 行政服务申请：服务项目必须启用、期望完成时间校验、仅草稿可改/提交需明细、
 * 自审隔离（申请人/制单人不得审核）、处理动作状态机、完成按项目要求确认或直接完成、
 * 仅申请人确认/撤回/评价、评价 1-5 分且仅一次、退回重开/取消/详情可用动作。
 */
class ServiceRequestGuardTest extends BaseGuardTestBase {

    private ServiceRequestTxService txService;

    private ServiceRequestMapper requestMapper;

    private ServiceItemMapper serviceItemMapper;

    private ServiceItemRequirementMapper requirementMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private ServiceRequestServiceImpl service;

    @BeforeAll
    static void initTables() {
        AffairTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(ServiceRequestTxService.class);
        requestMapper = mock(ServiceRequestMapper.class);
        serviceItemMapper = mock(ServiceItemMapper.class);
        requirementMapper = mock(ServiceItemRequirementMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new ServiceRequestServiceImpl(txService, requestMapper, serviceItemMapper, requirementMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(ServiceRequestConstants.NUMBER_REQUEST, 1L)).thenReturn("GAD-SR-000001");
        when(numberGenerator.next(ServiceRequestConstants.NUMBER_HANDLING, 1L)).thenReturn("GAD-SH-000001");
    }

    private ServiceItem item(long id, String status, int requireConfirmation) {
        ServiceItem item = new ServiceItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setServiceCode("SRV-001");
        item.setServiceName("工牌补办");
        item.setCategoryId(3L);
        item.setStatus(status);
        item.setRequireConfirmation(requireConfirmation);
        return item;
    }

    private ServiceItem activeItem() {
        return item(10L, ServiceCatalogConstants.STATUS_ACTIVE, 1);
    }

    private ServiceRequestUpsertRequest upsertRequest() {
        ServiceRequestUpsertRequest request = new ServiceRequestUpsertRequest();
        request.setCompanyId(1L);
        request.setServiceItemId(10L);
        request.setRequestTitle("补办工牌");
        ServiceRequestLineInput line = new ServiceRequestLineInput();
        line.setLineName("工牌");
        line.setRequestedQuantity(new BigDecimal("1"));
        request.setLines(new ArrayList<>(List.of(line)));
        return request;
    }

    private ServiceRequest requestEntity(long id, String status, long applicantId) {
        ServiceRequest request = new ServiceRequest();
        request.setId(id);
        request.setCompanyId(1L);
        request.setRequestNo("GAD-SR-000001");
        request.setServiceItemId(10L);
        request.setServiceCodeSnapshot("SRV-001");
        request.setServiceNameSnapshot("工牌补办");
        request.setApplicantId(applicantId);
        request.setApplicantName("user-" + applicantId);
        request.setRequestTitle("补办工牌");
        request.setPriority(ServiceRequestConstants.PRIORITY_NORMAL);
        request.setRequestStatus(status);
        request.setVersion(1);
        request.setCreatedBy(applicantId);
        return request;
    }

    private ServiceRequestLine pendingLine() {
        ServiceRequestLine line = new ServiceRequestLine();
        line.setId(1L);
        line.setRequestId(10L);
        line.setLineNo(1);
        line.setLineName("工牌");
        line.setLineStatus(ServiceRequestConstants.LINE_STATUS_PENDING);
        return line;
    }

    private ServiceHandlingRecord latestHandlingRecord(Long nextHandlerId) {
        ServiceHandlingRecord record = new ServiceHandlingRecord();
        record.setId(50L);
        record.setRequestId(10L);
        record.setHandlerId(2L);
        record.setNextHandlerId(nextHandlerId);
        record.setHandledAt(LocalDateTime.now());
        return record;
    }

    private ServiceEvaluationRequest evaluationRequest(Integer serviceScore) {
        ServiceEvaluationRequest request = new ServiceEvaluationRequest();
        request.setServiceScore(serviceScore);
        request.setResponseScore(4);
        request.setQualityScore(5);
        request.setEvaluationContent("很好");
        return request;
    }

    @Test
    void create_rejectsInactiveItem() {
        when(serviceItemMapper.selectOne(any()))
                .thenReturn(item(10L, ServiceCatalogConstants.STATUS_INACTIVE, 1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(upsertRequest(), "k"));

        assertTrue(ex.getMessage().contains("服务项目已停用，不能发起申请"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsExpectedBeforeRequested() {
        when(serviceItemMapper.selectOne(any())).thenReturn(activeItem());
        ServiceRequestUpsertRequest request = upsertRequest();
        request.setRequestedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        request.setExpectedCompleteAt(LocalDateTime.of(2026, 12, 16, 10, 0));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("期望完成时间不能早于申请时间"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNoAndDraftWithLines() {
        when(serviceItemMapper.selectOne(any())).thenReturn(activeItem());
        when(txService.create(any(ServiceRequest.class), any(), eq(operator), eq("k"), anyString()))
                .thenReturn(100L);

        String result = service.create(upsertRequest(), "k");

        assertEquals("100", result);
        ArgumentCaptor<ServiceRequest> entityCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ServiceRequestLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(entityCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"),
                anyString());
        ServiceRequest saved = entityCaptor.getValue();
        assertEquals(ServiceRequestConstants.STATUS_DRAFT, saved.getRequestStatus());
        assertEquals("GAD-SR-000001", saved.getRequestNo());
        assertEquals(2L, saved.getApplicantId());
        assertEquals("SRV-001", saved.getServiceCodeSnapshot());
        assertEquals("工牌补办", saved.getServiceNameSnapshot());
        assertEquals(ServiceRequestConstants.PRIORITY_NORMAL, saved.getPriority());
        List<ServiceRequestLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals(ServiceRequestConstants.LINE_STATUS_PENDING, lines.get(0).getLineStatus());
    }

    @Test
    void update_rejectsNonDraft() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 2L));
        ServiceRequestUpsertRequest request = upsertRequest();
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿申请可修改"));
        verify(txService, never()).updateDraft(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void submit_requiresLinesThenTransitionsToSubmitted() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_DRAFT, 2L));
        when(txService.listLines(10L)).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("请至少填写一条申请明细"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.listLines(10L)).thenReturn(List.of(pendingLine()));
        when(serviceItemMapper.selectOne(any())).thenReturn(activeItem());

        service.submit(1L, 10L, "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_DRAFT),
                patchCaptor.capture(), eq(ServiceRequestConstants.ACTION_SUBMIT), isNull(), eq(operator),
                eq("k"), anyString());
        ServiceRequest patch = patchCaptor.getValue();
        assertEquals(ServiceRequestConstants.STATUS_SUBMITTED, patch.getRequestStatus());
        assertEquals(2, patch.getVersion());
    }

    @Test
    void accept_rejectsApplicantAndCreatorThenAccepts() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 2L));

        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.accept(1L, 10L, "同意", "k"));
        assertTrue(exApplicant.getMessage().contains("不能由申请人/制单人本人审核"));

        ServiceRequest createdByOther = requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 8L);
        createdByOther.setCreatedBy(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(createdByOther);
        ServiceException exCreator = assertThrows(ServiceException.class,
                () -> service.accept(1L, 10L, "同意", "k"));
        assertTrue(exCreator.getMessage().contains("不能由申请人/制单人本人审核"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 5L));
        setOperator(3L);

        service.accept(1L, 10L, "同意受理", "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> recordCaptor = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).review(eq(1L), eq(10L), eq("GAD-SR-000001"),
                eq(ServiceRequestConstants.STATUS_SUBMITTED), patchCaptor.capture(),
                eq(ServiceRequestConstants.LINE_STATUS_PENDING),
                eq(ServiceRequestConstants.LINE_STATUS_ACCEPTED), recordCaptor.capture(),
                eq(ServiceRequestConstants.ACTION_ACCEPT), isNull(),
                eq(ServiceRequestConstants.REVIEW_APPROVED), eq("同意受理"), eq(operator), eq("k"), anyString());
        ServiceRequest patch = patchCaptor.getValue();
        assertEquals(ServiceRequestConstants.STATUS_ACCEPTED, patch.getRequestStatus());
        assertEquals(ServiceRequestConstants.REVIEW_APPROVED, patch.getReviewResult());
        assertEquals(3L, patch.getReviewedBy());
        assertNotNull(patch.getReviewedAt());
        assertEquals(2, patch.getVersion());
        ServiceHandlingRecord record = recordCaptor.getValue();
        assertEquals(ServiceRequestConstants.HANDLING_ACCEPT, record.getHandlingType());
        assertEquals("GAD-SH-000001", record.getHandlingNo());
        assertEquals(3L, record.getHandlerId());
    }

    @Test
    void reject_requiresReasonThenRejects() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 5L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.reject(1L, 10L, "   ", "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));

        setOperator(3L);
        service.reject(1L, 10L, "材料不齐全", "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> recordCaptor = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).review(eq(1L), eq(10L), eq("GAD-SR-000001"),
                eq(ServiceRequestConstants.STATUS_SUBMITTED), patchCaptor.capture(),
                eq(ServiceRequestConstants.LINE_STATUS_PENDING),
                eq(ServiceRequestConstants.LINE_STATUS_REJECTED), recordCaptor.capture(),
                eq(ServiceRequestConstants.ACTION_REJECT), isNull(),
                eq(ServiceRequestConstants.REVIEW_REJECTED), eq("材料不齐全"), eq(operator), eq("k"),
                anyString());
        assertEquals(ServiceRequestConstants.STATUS_REJECTED, patchCaptor.getValue().getRequestStatus());
        assertEquals(ServiceRequestConstants.REVIEW_REJECTED, patchCaptor.getValue().getReviewResult());
        assertEquals("驳回：材料不齐全", recordCaptor.getValue().getHandlingResult());
    }

    @Test
    void assign_requiresNextHandlerAndAcceptedStatus() {
        ServiceException exHandler = assertThrows(ServiceException.class,
                () -> service.assign(1L, 10L, null, "请处理", "k"));
        assertTrue(exHandler.getMessage().contains("新处理人不能为空"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_PROCESSING, 5L));

        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.assign(1L, 10L, 7L, "请处理", "k"));
        assertTrue(exStatus.getMessage().contains("仅已受理的申请可指派处理人"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_ACCEPTED, 5L));
        when(txService.latestHandling(10L)).thenReturn(null);

        service.assign(1L, 10L, 7L, "请处理", "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> recordCaptor = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).handle(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_ACCEPTED),
                patchCaptor.capture(), recordCaptor.capture(), eq(false), isNull(),
                eq(ServiceRequestConstants.ACTION_ASSIGN), eq("请处理"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_PROCESSING, patchCaptor.getValue().getRequestStatus());
        ServiceHandlingRecord record = recordCaptor.getValue();
        assertEquals(ServiceRequestConstants.HANDLING_ASSIGN, record.getHandlingType());
        assertNull(record.getPreviousHandlerId());
        assertEquals(7L, record.getNextHandlerId());
    }

    @Test
    void transfer_rejectsSelfAndSameHandlerThenTransfers() {
        ServiceException exSelf = assertThrows(ServiceException.class,
                () -> service.transfer(1L, 10L, 2L, null, "k"));
        assertTrue(exSelf.getMessage().contains("不能将申请转交给自己"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_ACCEPTED, 5L));
        when(txService.latestHandling(10L)).thenReturn(latestHandlingRecord(7L));

        ServiceException exSame = assertThrows(ServiceException.class,
                () -> service.transfer(1L, 10L, 7L, null, "k"));
        assertTrue(exSame.getMessage().contains("新处理人与当前处理人相同"));

        service.transfer(1L, 10L, 8L, "请协助处理", "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> recordCaptor = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).handle(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_ACCEPTED),
                patchCaptor.capture(), recordCaptor.capture(), eq(false), isNull(),
                eq(ServiceRequestConstants.ACTION_TRANSFER), eq("请协助处理"), eq(operator), eq("k"),
                anyString());
        assertEquals(ServiceRequestConstants.STATUS_ACCEPTED, patchCaptor.getValue().getRequestStatus());
        ServiceHandlingRecord record = recordCaptor.getValue();
        assertEquals(ServiceRequestConstants.HANDLING_TRANSFER, record.getHandlingType());
        assertEquals(7L, record.getPreviousHandlerId());
        assertEquals(8L, record.getNextHandlerId());
    }

    @Test
    void complete_respectsRequireConfirmationFlag() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_PROCESSING, 5L));
        when(txService.latestHandling(10L)).thenReturn(null);
        when(serviceItemMapper.selectOne(any())).thenReturn(item(10L, ServiceCatalogConstants.STATUS_ACTIVE, 0));

        service.complete(1L, 10L, "已补办", "现场领取", "已制作新工牌", "k");

        ArgumentCaptor<ServiceRequest> directCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> directRecord = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).handle(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_PROCESSING),
                directCaptor.capture(), directRecord.capture(), eq(true), eq("已制作新工牌"),
                eq(ServiceRequestConstants.ACTION_COMPLETE), eq("已补办"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_COMPLETED, directCaptor.getValue().getRequestStatus());
        assertNotNull(directCaptor.getValue().getCompletedAt());
        assertEquals(ServiceRequestConstants.HANDLING_COMPLETE, directRecord.getValue().getHandlingType());
        assertEquals("已补办", directRecord.getValue().getHandlingResult());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(requestEntity(11L, ServiceRequestConstants.STATUS_PROCESSING, 5L));
        when(serviceItemMapper.selectOne(any())).thenReturn(item(10L, ServiceCatalogConstants.STATUS_ACTIVE, 1));

        service.complete(1L, 11L, "已补办", null, null, "k");

        ArgumentCaptor<ServiceRequest> confirmCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(txService).handle(eq(1L), eq(11L), eq(ServiceRequestConstants.STATUS_PROCESSING),
                confirmCaptor.capture(), any(ServiceHandlingRecord.class), eq(true), isNull(),
                eq(ServiceRequestConstants.ACTION_COMPLETE), eq("已补办"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_WAITING_CONFIRM,
                confirmCaptor.getValue().getRequestStatus());
        assertNull(confirmCaptor.getValue().getCompletedAt());
    }

    @Test
    void confirm_rejectsNonApplicantThenConfirms() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_WAITING_CONFIRM, 5L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 10L, "确认", "k"));
        assertTrue(ex.getMessage().contains("仅申请人本人可确认完成"));

        setOperator(5L);
        service.confirm(1L, 10L, "确认完成", "k");

        ArgumentCaptor<ServiceRequest> patchCaptor = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_WAITING_CONFIRM),
                patchCaptor.capture(), eq(ServiceRequestConstants.ACTION_CONFIRM), eq("确认完成"), eq(operator),
                eq("k"), anyString());
        ServiceRequest patch = patchCaptor.getValue();
        assertEquals(ServiceRequestConstants.STATUS_COMPLETED, patch.getRequestStatus());
        assertEquals(5L, patch.getConfirmedBy());
        assertNotNull(patch.getConfirmedAt());
        assertNotNull(patch.getCompletedAt());
    }

    @Test
    void reopenWithdrawCancel_guards() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 2L));

        ServiceException exReopen = assertThrows(ServiceException.class,
                () -> service.reopen(1L, 10L, "处理不完整", "k"));
        assertTrue(exReopen.getMessage().contains("仅待确认的申请可退回重开"));

        ServiceRequest waitingConfirm = requestEntity(10L, ServiceRequestConstants.STATUS_WAITING_CONFIRM, 2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(waitingConfirm);
        when(txService.latestHandling(10L)).thenReturn(null);

        service.reopen(1L, 10L, "处理不完整", "k");

        ArgumentCaptor<ServiceRequest> reopenPatch = ArgumentCaptor.forClass(ServiceRequest.class);
        ArgumentCaptor<ServiceHandlingRecord> reopenRecord = ArgumentCaptor.forClass(ServiceHandlingRecord.class);
        verify(txService).reopen(eq(1L), eq(10L), reopenPatch.capture(), reopenRecord.capture(),
                eq("处理不完整"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_PROCESSING, reopenPatch.getValue().getRequestStatus());
        assertEquals(ServiceRequestConstants.HANDLING_REOPEN, reopenRecord.getValue().getHandlingType());

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_SUBMITTED, 5L));
        ServiceException exWithdraw = assertThrows(ServiceException.class,
                () -> service.withdraw(1L, 10L, "信息填错", "k"));
        assertTrue(exWithdraw.getMessage().contains("仅申请人本人可撤回申请"));

        setOperator(5L);
        service.withdraw(1L, 10L, "信息填错", "k");

        ArgumentCaptor<ServiceRequest> withdrawPatch = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_SUBMITTED),
                withdrawPatch.capture(), eq(ServiceRequestConstants.ACTION_WITHDRAW), eq("信息填错"),
                eq(operator), eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_WITHDRAWN, withdrawPatch.getValue().getRequestStatus());

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_COMPLETED, 5L));
        ServiceException exCancelStatus = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, "不再需要", "k"));
        assertTrue(exCancelStatus.getMessage().contains("当前状态不可取消：COMPLETED"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_PROCESSING, 5L));
        ServiceException exCancelReason = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, "   ", "k"));
        assertTrue(exCancelReason.getMessage().contains("取消原因不能为空"));

        service.cancel(1L, 10L, "不再需要", "k");

        ArgumentCaptor<ServiceRequest> cancelPatch = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ServiceRequestConstants.STATUS_PROCESSING),
                cancelPatch.capture(), eq(ServiceRequestConstants.ACTION_CANCEL), eq("不再需要"), eq(operator),
                eq("k"), anyString());
        assertEquals(ServiceRequestConstants.STATUS_CANCELLED, cancelPatch.getValue().getRequestStatus());
    }

    @Test
    void evaluate_rejectsNonApplicantInvalidScoreDuplicateThenCreates() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_COMPLETED, 2L));

        setOperator(9L);
        ServiceException exApplicant = assertThrows(ServiceException.class,
                () -> service.evaluate(1L, 10L, evaluationRequest(5), "k"));
        assertTrue(exApplicant.getMessage().contains("仅申请人本人可评价"));

        setOperator(2L);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.evaluate(1L, 10L, evaluationRequest(null), "k"));
        assertTrue(exMissing.getMessage().contains("服务评分不能为空"));

        ServiceException exRange = assertThrows(ServiceException.class,
                () -> service.evaluate(1L, 10L, evaluationRequest(6), "k"));
        assertTrue(exRange.getMessage().contains("服务评分必须在 1-5 之间"));

        ServiceEvaluation existing = new ServiceEvaluation();
        existing.setId(70L);
        when(txService.findEvaluation(10L)).thenReturn(existing);
        ServiceException exDuplicate = assertThrows(ServiceException.class,
                () -> service.evaluate(1L, 10L, evaluationRequest(5), "k"));
        assertTrue(exDuplicate.getMessage().contains("该申请单已评价"));

        when(txService.findEvaluation(10L)).thenReturn(null);
        when(txService.createEvaluation(eq(1L), any(ServiceEvaluation.class), eq(operator), eq("k"), anyString()))
                .thenReturn(77L);

        String result = service.evaluate(1L, 10L, evaluationRequest(5), "k");

        assertEquals("77", result);
        ArgumentCaptor<ServiceEvaluation> captor = ArgumentCaptor.forClass(ServiceEvaluation.class);
        verify(txService).createEvaluation(eq(1L), captor.capture(), eq(operator), eq("k"), anyString());
        ServiceEvaluation saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getRequestId());
        assertEquals(2L, saved.getEvaluatorId());
        assertEquals(5, saved.getServiceScore());
        assertEquals(4, saved.getResponseScore());
        assertEquals(5, saved.getQualityScore());
        assertEquals("很好", saved.getEvaluationContent());
        assertNull(saved.getId());
    }

    @Test
    void detail_exposesAvailableActionsByStatusAndApplicant() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(requestEntity(10L, ServiceRequestConstants.STATUS_DRAFT, 2L));
        when(txService.listLines(10L)).thenReturn(List.of(pendingLine()));
        when(txService.listHandlingRecords(10L)).thenReturn(List.of());
        when(txService.findEvaluation(10L)).thenReturn(null);

        ServiceRequestDetailVO draft = service.detail(1L, 10L);

        assertEquals("10", draft.getId());
        assertEquals(1, draft.getLines().size());
        assertTrue(draft.getHandlingRecords().isEmpty());
        assertNull(draft.getEvaluation());
        assertEquals(List.of(ServiceRequestConstants.ACTION_EDIT, ServiceRequestConstants.ACTION_SUBMIT,
                ServiceRequestConstants.ACTION_CANCEL), draft.getAvailableActions());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(requestEntity(11L, ServiceRequestConstants.STATUS_COMPLETED, 5L));

        ServiceRequestDetailVO completed = service.detail(1L, 11L);

        assertTrue(completed.getAvailableActions().contains(ServiceRequestConstants.ACTION_VIEW));
        assertTrue(!completed.getAvailableActions().contains(ServiceRequestConstants.ACTION_EVALUATE));
    }
}
