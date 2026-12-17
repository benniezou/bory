package com.bory.gad.affair.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCancelRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCompleteRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationProcessRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationQuery;
import com.bory.gad.affair.inspection.dto.InspectionRectificationRecheckRequest;
import com.bory.gad.affair.inspection.mapper.InspectionRectificationMapper;
import com.bory.gad.affair.inspection.service.impl.InspectionRectificationServiceImpl;
import com.bory.gad.affair.inspection.service.impl.InspectionTxService;
import com.bory.gad.affair.inspection.vo.InspectionRectificationVO;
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
 * 巡检整改记录：OPEN/PROCESSING 可开始处理、仅 PROCESSING 可提交完成并进入 WAITING_RECHECK、
 * 复查人不得为整改责任人本人、复查 PASS 完成 / FAIL 重回处理中、取消原因必填与终态守卫、公司隔离。
 */
class InspectionRectificationGuardTest extends Affair2BGuardTestBase {

    private InspectionTxService txService;

    private InspectionRectificationMapper rectificationMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private IAffairHistoryService historyService;

    private ObjectMapper objectMapper;

    private InspectionRectificationServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() throws Exception {
        txService = mock(InspectionTxService.class);
        rectificationMapper = mock(InspectionRectificationMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        historyService = mock(IAffairHistoryService.class);
        objectMapper = mock(ObjectMapper.class);
        service = new InspectionRectificationServiceImpl(txService, rectificationMapper, idempotencyGuard,
                companyScopeResolver, historyService, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"snapshot\":true}");
    }

    private InspectionRectification rectification(long id, String status, Long responsibleEmployeeId) {
        InspectionRectification rectification = new InspectionRectification();
        rectification.setId(id);
        rectification.setCompanyId(1L);
        rectification.setRectificationNo("GAD-RC-000001");
        rectification.setInspectionResultId(501L);
        rectification.setRectificationDescription("通道被货物占用");
        rectification.setRectificationStatus(status);
        rectification.setResponsibleEmployeeId(responsibleEmployeeId);
        return rectification;
    }

    private InspectionRectificationProcessRequest processRequest() {
        InspectionRectificationProcessRequest request = new InspectionRectificationProcessRequest();
        request.setResponsibleDepartmentId(70L);
        request.setResponsibleEmployeeId(80L);
        request.setExpectedCompleteAt(LocalDateTime.of(2026, 12, 31, 18, 0));
        return request;
    }

    private InspectionRectificationCompleteRequest completeRequest(String description) {
        InspectionRectificationCompleteRequest request = new InspectionRectificationCompleteRequest();
        request.setCompletionDescription(description);
        return request;
    }

    private InspectionRectificationRecheckRequest recheckRequest(String decision, String remark) {
        InspectionRectificationRecheckRequest request = new InspectionRectificationRecheckRequest();
        request.setDecision(decision);
        request.setRemark(remark);
        return request;
    }

    private InspectionRectificationCancelRequest cancelRequest(String reason) {
        InspectionRectificationCancelRequest request = new InspectionRectificationCancelRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void process_transitionsOpenOrProcessing() throws Exception {
        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_WAITING_RECHECK, 80L));
        ServiceException exWait = assertThrows(ServiceException.class,
                () -> service.process(1L, 60L, processRequest(), "k"));
        assertTrue(exWait.getMessage().contains("仅待处理或处理中的整改记录可开始处理，当前状态：WAITING_RECHECK"));

        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_OPEN, null));
        service.process(1L, 61L, processRequest(), "k");
        ArgumentCaptor<InspectionRectification> captor = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(61L), eq(InspectionConstants.RECTIFICATION_OPEN),
                captor.capture(), eq(InspectionConstants.ACTION_PROCESS), isNull(), eq(operator), eq("k"),
                anyString());
        InspectionRectification patch = captor.getValue();
        assertEquals(InspectionConstants.RECTIFICATION_PROCESSING, patch.getRectificationStatus());
        assertEquals(70L, patch.getResponsibleDepartmentId());
        assertEquals(80L, patch.getResponsibleEmployeeId());
        assertNotNull(patch.getExpectedCompleteAt());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(61L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), anyString(), anyString(), isNull(), eq(2L));

        when(txService.selectRectificationInCompany(1L, 62L)).thenReturn(rectification(62L,
                InspectionConstants.RECTIFICATION_PROCESSING, 80L));
        service.process(1L, 62L, null, "k");
        ArgumentCaptor<InspectionRectification> second = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(62L),
                eq(InspectionConstants.RECTIFICATION_PROCESSING), second.capture(),
                eq(InspectionConstants.ACTION_PROCESS), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(InspectionConstants.RECTIFICATION_PROCESSING, second.getValue().getRectificationStatus());
        assertNull(second.getValue().getResponsibleDepartmentId());
        assertNull(second.getValue().getResponsibleEmployeeId());
    }

    @Test
    void process_validatesIdsAndCompany() {
        ServiceException exId = assertThrows(ServiceException.class, () -> service.process(1L, null, null, "k"));
        assertTrue(exId.getMessage().contains("整改记录ID不能为空"));

        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.process(null, 60L, null, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        InspectionRectificationProcessRequest badDept = processRequest();
        badDept.setResponsibleDepartmentId(0L);
        ServiceException exDept = assertThrows(ServiceException.class,
                () -> service.process(1L, 60L, badDept, "k"));
        assertTrue(exDept.getMessage().contains("责任部门ID不能为空"));

        InspectionRectificationProcessRequest badEmp = processRequest();
        badEmp.setResponsibleEmployeeId(-1L);
        ServiceException exEmp = assertThrows(ServiceException.class,
                () -> service.process(1L, 60L, badEmp, "k"));
        assertTrue(exEmp.getMessage().contains("责任人ID不能为空"));

        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.process(1L, 60L, null, "k"));
        assertTrue(exMissing.getMessage().contains("巡检整改记录不存在或无权访问"));
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_requiresProcessingAndDescription() throws Exception {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.complete(1L, 60L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.complete(1L, 60L, completeRequest(" "), "k"));
        assertTrue(exBlank.getMessage().contains("整改说明不能为空"));

        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_OPEN, 80L));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.complete(1L, 60L, completeRequest("已清理"), "k"));
        assertTrue(exStatus.getMessage().contains("仅处理中的整改记录可提交完成，当前状态：OPEN"));
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_PROCESSING, 80L));
        service.complete(1L, 61L, completeRequest("已清理并复核"), "k");
        ArgumentCaptor<InspectionRectification> captor = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(61L),
                eq(InspectionConstants.RECTIFICATION_PROCESSING), captor.capture(),
                eq(InspectionConstants.ACTION_COMPLETE), isNull(), eq(operator), eq("k"), anyString());
        InspectionRectification patch = captor.getValue();
        assertEquals(InspectionConstants.RECTIFICATION_WAITING_RECHECK, patch.getRectificationStatus());
        assertEquals("已清理并复核", patch.getCompletionDescription());
        assertNotNull(patch.getCompletedAt());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(61L),
                eq(AffairHistoryConstants.CHANGE_SUBMIT), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void recheck_validatesDecisionAndStatus() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.recheck(1L, 60L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.recheck(1L, 60L, recheckRequest(" ", "说明"), "k"));
        assertTrue(exBlank.getMessage().contains("复查结论不能为空"));

        ServiceException exInvalid = assertThrows(ServiceException.class,
                () -> service.recheck(1L, 60L, recheckRequest("OK", "说明"), "k"));
        assertTrue(exInvalid.getMessage().contains("复查结论不正确，仅支持 PASS/FAIL"));

        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_PROCESSING, 80L));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.recheck(1L, 60L, recheckRequest("PASS", "说明"), "k"));
        assertTrue(exStatus.getMessage().contains("仅待复查的整改记录可复查，当前状态：PROCESSING"));
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void recheck_rejectsResponsibleSelf() {
        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_WAITING_RECHECK, 2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recheck(1L, 60L, recheckRequest("PASS", "已复查"), "k"));

        assertTrue(ex.getMessage().contains("复查人不能是整改责任人本人，请交由他人复查"));
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void recheck_passCompletesAndFailReopens() throws Exception {
        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_WAITING_RECHECK, 80L));

        service.recheck(1L, 60L, recheckRequest("pass", "现场已整改"), "k");

        ArgumentCaptor<InspectionRectification> captor = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(60L),
                eq(InspectionConstants.RECTIFICATION_WAITING_RECHECK), captor.capture(),
                eq(InspectionConstants.ACTION_RECHECK), eq("现场已整改"), eq(operator), eq("k"), anyString());
        InspectionRectification patch = captor.getValue();
        assertEquals(InspectionConstants.RECTIFICATION_COMPLETED, patch.getRectificationStatus());
        assertEquals(InspectionConstants.RECHECK_PASS, patch.getRecheckResult());
        assertEquals(2L, patch.getRecheckedBy());
        assertNotNull(patch.getRecheckedAt());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(60L),
                eq(AffairHistoryConstants.CHANGE_REVIEW), anyString(), anyString(), eq("现场已整改"), eq(2L));

        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_WAITING_RECHECK, null));
        service.recheck(1L, 61L, recheckRequest("FAIL", "仍有杂物"), "k");
        ArgumentCaptor<InspectionRectification> second = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(61L),
                eq(InspectionConstants.RECTIFICATION_WAITING_RECHECK), second.capture(),
                eq(InspectionConstants.ACTION_RECHECK), eq("仍有杂物"), eq(operator), eq("k"), anyString());
        assertEquals(InspectionConstants.RECTIFICATION_PROCESSING, second.getValue().getRectificationStatus());
        assertEquals(InspectionConstants.RECHECK_FAIL, second.getValue().getRecheckResult());
    }

    @Test
    void cancel_validatesReasonAndStatus() throws Exception {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.cancel(1L, 60L, null, "k"));
        assertTrue(exNull.getMessage().contains("取消原因不能为空"));

        InspectionRectificationCancelRequest blank = new InspectionRectificationCancelRequest();
        blank.setReason(" ");
        blank.setComment(" ");
        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 60L, blank, "k"));
        assertTrue(exBlank.getMessage().contains("取消原因不能为空"));

        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(rectification(60L,
                InspectionConstants.RECTIFICATION_COMPLETED, 80L));
        ServiceException exCompleted = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 60L, cancelRequest("误报"), "k"));
        assertTrue(exCompleted.getMessage().contains("当前状态不可取消，当前状态：COMPLETED"));

        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_PROCESSING, 80L));
        InspectionRectificationCancelRequest commentOnly = new InspectionRectificationCancelRequest();
        commentOnly.setComment("重复生成");
        service.cancel(1L, 61L, commentOnly, "k");
        ArgumentCaptor<InspectionRectification> captor = ArgumentCaptor.forClass(InspectionRectification.class);
        verify(txService).transitionRectification(eq(1L), eq(61L),
                eq(InspectionConstants.RECTIFICATION_PROCESSING), captor.capture(),
                eq(InspectionConstants.ACTION_CANCEL), eq("重复生成"), eq(operator), eq("k"), anyString());
        assertEquals(InspectionConstants.RECTIFICATION_CANCELLED, captor.getValue().getRectificationStatus());
        verify(historyService).record(eq(1L), eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(61L),
                eq(AffairHistoryConstants.CHANGE_CANCEL), anyString(), anyString(), eq("重复生成"), eq(2L));

        when(txService.selectRectificationInCompany(1L, 62L)).thenReturn(rectification(62L,
                InspectionConstants.RECTIFICATION_WAITING_RECHECK, 80L));
        InspectionRectificationCancelRequest remarkOnly = new InspectionRectificationCancelRequest();
        remarkOnly.setRemark("任务取消");
        service.cancel(1L, 62L, remarkOnly, "k");
        verify(txService).transitionRectification(eq(1L), eq(62L),
                eq(InspectionConstants.RECTIFICATION_WAITING_RECHECK), any(InspectionRectification.class),
                eq(InspectionConstants.ACTION_CANCEL), eq("任务取消"), eq(operator), eq("k"), anyString());
    }

    @Test
    void idempotentReplaySkipsDuplicateAndHistoryFailureDoesNotBlock() throws Exception {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        service.process(1L, 60L, null, "k");
        verify(txService, never()).selectRectificationInCompany(any(), any());
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("serialize boom"));
        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_OPEN, null));

        service.process(1L, 61L, null, "k");

        verify(txService).transitionRectification(eq(1L), eq(61L), eq(InspectionConstants.RECTIFICATION_OPEN),
                any(InspectionRectification.class), eq(InspectionConstants.ACTION_PROCESS), isNull(),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void pageAndDetailValidation() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> service.page(new InspectionRectificationQuery()));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        ServiceException exDetailCompany = assertThrows(ServiceException.class, () -> service.detail(null, 60L));
        assertTrue(exDetailCompany.getMessage().contains("缺少公司ID"));

        when(txService.selectRectificationInCompany(1L, 60L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.detail(1L, 60L));
        assertTrue(exMissing.getMessage().contains("巡检整改记录不存在或无权访问"));

        when(txService.selectRectificationInCompany(1L, 61L)).thenReturn(rectification(61L,
                InspectionConstants.RECTIFICATION_OPEN, 80L));
        InspectionRectificationVO vo = service.detail(1L, 61L);
        assertEquals("61", vo.getId());
        assertEquals("GAD-RC-000001", vo.getRectificationNo());
        assertEquals(InspectionConstants.RECTIFICATION_OPEN, vo.getRectificationStatus());
        assertEquals("80", vo.getResponsibleEmployeeId());
    }

    @Test
    void companyIsolation_missingRectificationRejected() {
        when(txService.selectRectificationInCompany(2L, 60L)).thenReturn(null);

        ServiceException exRecheck = assertThrows(ServiceException.class,
                () -> service.recheck(2L, 60L, recheckRequest("PASS", "说明"), "k"));
        assertTrue(exRecheck.getMessage().contains("巡检整改记录不存在或无权访问"));

        ServiceException exComplete = assertThrows(ServiceException.class,
                () -> service.complete(2L, 60L, completeRequest("已整改"), "k"));
        assertTrue(exComplete.getMessage().contains("巡检整改记录不存在或无权访问"));

        ServiceException exCancel = assertThrows(ServiceException.class,
                () -> service.cancel(2L, 60L, cancelRequest("取消"), "k"));
        assertTrue(exCancel.getMessage().contains("巡检整改记录不存在或无权访问"));
        verify(txService, never()).transitionRectification(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }
}
