package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionAcceptRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCompleteRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCreateRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionQuery;
import com.bory.gad.meeting.execution.mapper.MeetingServiceExecutionMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceExecutionServiceImpl;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceExecutionTxService;
import com.bory.gad.meeting.execution.vo.MeetingServiceExecutionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 会议服务执行记录编排守卫：编号自动发放与防手工、申请联动状态门禁、公司隔离（经所属申请）、
 * 完成/验收前置条件、验收人不得为执行人、验收驳回重开前置、幂等重放与查询映射。
 */
class MeetingServiceExecutionGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ = MeetingExecutionConstants.BIZ_SERVICE_EXECUTION;

    private MeetingServiceExecutionTxService txService;

    private MeetingServiceExecutionMapper executionMapper;

    private MeetingServiceRequestMapper requestMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingServiceExecutionServiceImpl service;

    private final LocalDateTime startedAt = LocalDateTime.of(2026, 12, 20, 9, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingServiceExecutionTxService.class);
        executionMapper = mock(MeetingServiceExecutionMapper.class);
        requestMapper = mock(MeetingServiceRequestMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingServiceExecutionServiceImpl(txService, executionMapper, requestMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingExecutionConstants.NUMBER_SERVICE_EXECUTION, null))
                .thenReturn("GAD-MSE000001");
    }

    private MeetingServiceRequest requestEntity(long id, long companyId, String status, Long assignedTo) {
        MeetingServiceRequest entity = new MeetingServiceRequest();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setServiceNo("GAD-MS000001");
        entity.setMeetingId(10L);
        entity.setServiceType("CATERING");
        entity.setStatus(status);
        entity.setAssignedTo(assignedTo);
        return entity;
    }

    private MeetingServiceExecution executionEntity(long id, long requestId, Long executorId,
                                                    String acceptanceStatus, LocalDateTime completedAt) {
        MeetingServiceExecution execution = new MeetingServiceExecution();
        execution.setId(id);
        execution.setRequestId(requestId);
        execution.setExecutionNo("GAD-MSE000001");
        execution.setExecutorId(executorId);
        execution.setStartedAt(startedAt);
        execution.setAcceptanceStatus(acceptanceStatus);
        execution.setCompletedAt(completedAt);
        return execution;
    }

    private MeetingServiceExecutionCreateRequest createReq(Long requestId) {
        MeetingServiceExecutionCreateRequest request = new MeetingServiceExecutionCreateRequest();
        request.setCompanyId(1L);
        request.setRequestId(requestId);
        return request;
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_generatesNumberDefaultsExecutorAndDelegates() {
        MeetingServiceRequest serviceRequest = requestEntity(20L, 1L, "CONFIRMED", null);
        when(requestMapper.selectById(20L)).thenReturn(serviceRequest);
        when(txService.create(any(MeetingServiceRequest.class), any(MeetingServiceExecution.class),
                eq(operator), eq("key"), anyString())).thenReturn(100L);

        String result = service.create(createReq(20L), "key");

        assertEquals("100", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(MeetingExecutionConstants.NUMBER_SERVICE_EXECUTION, null);
        ArgumentCaptor<MeetingServiceRequest> requestCaptor =
                ArgumentCaptor.forClass(MeetingServiceRequest.class);
        ArgumentCaptor<MeetingServiceExecution> executionCaptor =
                ArgumentCaptor.forClass(MeetingServiceExecution.class);
        verify(txService).create(requestCaptor.capture(), executionCaptor.capture(), eq(operator),
                eq("key"), anyString());
        MeetingServiceExecution saved = executionCaptor.getValue();
        assertEquals(20L, saved.getRequestId());
        assertEquals("GAD-MSE000001", saved.getExecutionNo());
        assertEquals(2L, saved.getExecutorId());
        assertNull(saved.getStartedAt());
        assertNull(saved.getAcceptanceStatus());
    }

    @Test
    void create_rejectsInvalidFieldsManualNumberAndStatus() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.create(null, "key")).getMessage());

        MeetingServiceExecutionCreateRequest manualNo = createReq(20L);
        manualNo.setExecutionNo("GAD-MSE999999");
        assertEquals("执行记录编号由系统自动生成，不允许手工指定",
                assertThrows(ServiceException.class, () -> service.create(manualNo, "key")).getMessage());

        MeetingServiceExecutionCreateRequest missingRequest = createReq(null);
        assertEquals("服务申请ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingRequest, "key")).getMessage());

        MeetingServiceExecutionCreateRequest badExecutor = createReq(20L);
        badExecutor.setExecutorId(0L);
        assertEquals("执行人不能为空",
                assertThrows(ServiceException.class, () -> service.create(badExecutor, "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "DRAFT", null));
        assertEquals("会议服务申请当前状态不允许创建执行记录：DRAFT",
                assertThrows(ServiceException.class, () -> service.create(createReq(20L), "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 2L, "CONFIRMED", null));
        assertEquals("会议服务申请不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(createReq(20L), "key")).getMessage());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_blankGeneratedNumberFailsAndReplaySkipsSideEffects() {
        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "PROCESSING", 8L));
        when(numberGenerator.next(MeetingExecutionConstants.NUMBER_SERVICE_EXECUTION, null)).thenReturn("  ");
        assertEquals("服务执行记录编号生成失败",
                assertThrows(ServiceException.class, () -> service.create(createReq(20L), "key")).getMessage());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());

        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("key"), anyString())).thenReturn(99L);
        org.mockito.Mockito.clearInvocations(requestMapper, numberGenerator, txService);
        assertEquals("99", service.create(createReq(20L), "key"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
        verify(requestMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    // ------------------------------------------------------------ 完成

    @Test
    void complete_validatesAndDelegatesToTx() {
        MeetingServiceRequest request = requestEntity(20L, 1L, "PROCESSING", 8L);
        MeetingServiceExecution execution = executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, null);
        when(executionMapper.selectById(30L)).thenReturn(execution);
        when(requestMapper.selectById(20L)).thenReturn(request);
        MeetingServiceExecutionCompleteRequest body = new MeetingServiceExecutionCompleteRequest();
        body.setExecutionResult(" 完成服务 ");
        body.setActualCost(new BigDecimal("12.50"));
        body.setCurrencyCode("CNY");
        LocalDateTime completedAt = LocalDateTime.of(2026, 12, 20, 11, 0);
        body.setCompletedAt(completedAt);

        service.complete(1L, 30L, body, "key");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).complete(eq(request), eq(execution), eq("完成服务"), eq(new BigDecimal("12.50")),
                eq("CNY"), eq(completedAt), eq(operator), eq("key"), anyString());

        service.complete(null, 30L, bodyWithCompany(1L), "key");
        verify(txService).complete(eq(request), eq(execution), eq("完成服务"), isNull(), eq("CNY"),
                any(LocalDateTime.class), eq(operator), eq("key"), anyString());
    }

    private MeetingServiceExecutionCompleteRequest bodyWithCompany(long companyId) {
        MeetingServiceExecutionCompleteRequest body = new MeetingServiceExecutionCompleteRequest();
        body.setCompanyId(companyId);
        body.setExecutionResult("完成服务");
        body.setCurrencyCode("CNY");
        return body;
    }

    @Test
    void complete_acceptsResultDescriptionAliasAndDefaultsCompletedAt() {
        MeetingServiceRequest request = requestEntity(20L, 1L, "PROCESSING", 8L);
        MeetingServiceExecution execution = executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, null);
        when(executionMapper.selectById(30L)).thenReturn(execution);
        when(requestMapper.selectById(20L)).thenReturn(request);
        MeetingServiceExecutionCompleteRequest body = new MeetingServiceExecutionCompleteRequest();
        body.setResultDescription("别名结果");

        service.complete(1L, 30L, body, "key");

        ArgumentCaptor<LocalDateTime> completedCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(txService).complete(eq(request), eq(execution), eq("别名结果"), eq(null), eq(null),
                completedCaptor.capture(), eq(operator), eq("key"), anyString());
        assertTrue(completedCaptor.getValue() != null);
    }

    @Test
    void complete_enforcesRequiredFieldsAndStateGuards() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, null, "key")).getMessage());

        MeetingServiceExecutionCompleteRequest missingResult = new MeetingServiceExecutionCompleteRequest();
        assertEquals("执行结果不能为空",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, missingResult, "key"))
                        .getMessage());

        MeetingServiceExecutionCompleteRequest negativeCost = new MeetingServiceExecutionCompleteRequest();
        negativeCost.setExecutionResult("完成");
        negativeCost.setActualCost(new BigDecimal("-0.01"));
        assertEquals("实际费用不能为负数",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, negativeCost, "key"))
                        .getMessage());

        MeetingServiceExecutionCompleteRequest ok = new MeetingServiceExecutionCompleteRequest();
        ok.setExecutionResult("完成");

        assertEquals("服务执行记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.complete(1L, null, ok, "key")).getMessage());

        when(executionMapper.selectById(30L)).thenReturn(null);
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, ok, "key")).getMessage());

        when(executionMapper.selectById(30L)).thenReturn(
                executionEntity(30L, 20L, 8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null));
        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 2L, "PROCESSING", 8L));
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, ok, "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "CONFIRMED", 8L));
        assertEquals("会议服务申请当前状态不允许完成执行记录：CONFIRMED",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, ok, "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "PROCESSING", 8L));
        when(executionMapper.selectById(30L)).thenReturn(executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, startedAt));
        assertEquals("执行记录已完成，不允许重复完成",
                assertThrows(ServiceException.class, () -> service.complete(1L, 30L, ok, "key")).getMessage());
        verify(txService, never()).complete(any(), any(), anyString(), any(), any(), any(), any(),
                anyString(), anyString());
    }

    @Test
    void complete_replaySkipsTx() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("key"), anyString())).thenReturn(30L);
        MeetingServiceExecutionCompleteRequest body = new MeetingServiceExecutionCompleteRequest();
        body.setExecutionResult("完成");
        service.complete(1L, 30L, body, "key");
        verify(txService, never()).complete(any(), any(), anyString(), any(), any(), any(), any(),
                anyString(), anyString());
        verify(executionMapper, never()).selectById(any());
    }

    // ------------------------------------------------------------ 验收

    @Test
    void accept_acceptedDelegatesToTxAndRejectedRequiresRequestCompleted() {
        LocalDateTime completedAt = LocalDateTime.of(2026, 12, 20, 11, 0);
        MeetingServiceExecution execution = executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt);
        MeetingServiceRequest request = requestEntity(20L, 1L, "COMPLETED", 8L);
        when(executionMapper.selectById(30L)).thenReturn(execution);
        when(requestMapper.selectById(20L)).thenReturn(request);
        MeetingServiceExecutionAcceptRequest body = acceptReq("accepted", "验收通过");

        service.accept(1L, 30L, body, "key");

        verify(txService).accept(eq(1L), eq(request), eq(execution),
                eq(MeetingExecutionConstants.ACCEPTANCE_ACCEPTED), eq("验收通过"), eq(operator),
                eq("key"), anyString());

        MeetingServiceExecutionAcceptRequest reject = acceptReq("REJECTED", "需要返工");
        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "PROCESSING", 8L));
        assertEquals("会议服务申请当前状态不允许验收驳回重开：PROCESSING",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, reject, "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(request);
        service.accept(1L, 30L, reject, "key");
        verify(txService).accept(eq(1L), eq(request), eq(execution),
                eq(MeetingExecutionConstants.ACCEPTANCE_REJECTED), eq("需要返工"), eq(operator),
                eq("key"), anyString());
    }

    private MeetingServiceExecutionAcceptRequest acceptReq(String decision, String reason) {
        MeetingServiceExecutionAcceptRequest body = new MeetingServiceExecutionAcceptRequest();
        body.setAcceptanceStatus(decision);
        body.setReason(reason);
        return body;
    }

    @Test
    void accept_enforcesDecisionStatusCompletionAndExecutorMutex() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, null, "key")).getMessage());

        MeetingServiceExecutionAcceptRequest badDecision = acceptReq("PENDING", null);
        assertEquals("验收结论不正确：PENDING",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, badDecision, "key"))
                        .getMessage());
        MeetingServiceExecutionAcceptRequest missingDecision = acceptReq(null, null);
        assertEquals("验收结论不能为空",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, missingDecision, "key"))
                        .getMessage());

        MeetingServiceExecutionAcceptRequest ok = acceptReq("ACCEPTED", null);
        LocalDateTime completedAt = LocalDateTime.of(2026, 12, 20, 11, 0);

        when(executionMapper.selectById(30L)).thenReturn(null);
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, ok, "key")).getMessage());

        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "PROCESSING", 8L));
        when(executionMapper.selectById(30L)).thenReturn(executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_ACCEPTED, completedAt));
        assertEquals("仅待验收状态的执行记录允许验收，当前状态：ACCEPTED",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, ok, "key")).getMessage());

        when(executionMapper.selectById(30L)).thenReturn(executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, null));
        assertEquals("执行记录尚未完成，不允许验收",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, ok, "key")).getMessage());

        when(executionMapper.selectById(30L)).thenReturn(executionEntity(30L, 20L, 2L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt));
        assertEquals("验收人不得为执行人",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, ok, "key")).getMessage());

        when(executionMapper.selectById(30L)).thenReturn(executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt));
        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 2L, "COMPLETED", 8L));
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.accept(1L, 30L, ok, "key")).getMessage());
        verify(txService, never()).accept(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());
    }

    @Test
    void accept_replaySkipsTx() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("key"), anyString())).thenReturn(30L);
        service.accept(1L, 30L, acceptReq("ACCEPTED", null), "key");
        verify(txService, never()).accept(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());
        verify(executionMapper, never()).selectById(any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_validatesAndIsolatesByCompanyRequestIds() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());
        MeetingServiceExecutionQuery missingCompany = new MeetingServiceExecutionQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(missingCompany)).getMessage());

        MeetingServiceExecutionQuery badStatus = new MeetingServiceExecutionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setAcceptanceStatus("BAD");
        assertEquals("验收状态不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badStatus)).getMessage());

        MeetingServiceExecutionQuery query = new MeetingServiceExecutionQuery();
        query.setCompanyId(1L);
        query.setRequestId(20L);
        query.setAcceptanceStatus("pending");
        query.setKeyword(" GAD-MSE ");
        MeetingServiceRequest ref = requestEntity(20L, 1L, "PROCESSING", 8L);
        when(requestMapper.selectList(any())).thenReturn(List.of(ref));
        Page<MeetingServiceExecution> source = new Page<>(1, 10);
        MeetingServiceExecution execution = executionEntity(30L, 20L, 8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, null);
        execution.setActualCost(new BigDecimal("12.50"));
        source.setRecords(List.of(execution));
        source.setTotal(1L);
        when(executionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingServiceExecutionVO vo = result.getRecords().get(0);
        assertEquals("30", vo.getId());
        assertEquals("20", vo.getRequestId());
        assertEquals("GAD-MSE000001", vo.getExecutionNo());
        assertEquals("8", vo.getExecutorId());
        assertEquals("2026-12-20 09:00:00", vo.getStartedAt());
        assertEquals("12.50", vo.getActualCost());
        assertEquals("PENDING", vo.getAcceptanceStatus());

        when(executionMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var nullSource = service.page(query);
        assertEquals(0L, nullSource.getTotal());
        assertTrue(nullSource.getRecords().isEmpty());
    }

    @Test
    void page_returnsEmptyWhenNoCompanyRequestsOrRequestOutsideCompany() {
        MeetingServiceExecutionQuery query = new MeetingServiceExecutionQuery();
        query.setCompanyId(1L);
        when(requestMapper.selectList(any())).thenReturn(List.of());
        var empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
        verify(executionMapper, never()).selectPage(any(Page.class), any());

        query.setRequestId(99L);
        when(requestMapper.selectList(any())).thenReturn(List.of(requestEntity(20L, 1L, "PROCESSING", 8L)));
        var outside = service.page(query);
        assertEquals(0L, outside.getTotal());
        assertTrue(outside.getRecords().isEmpty());
        verify(executionMapper, never()).selectPage(any(Page.class), any());
    }

    @Test
    void detail_enforcesCompanyIsolationAndMapsVo() {
        when(executionMapper.selectById(30L)).thenReturn(
                executionEntity(30L, 20L, 8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null));
        when(requestMapper.selectById(20L)).thenReturn(requestEntity(20L, 1L, "PROCESSING", 8L));

        MeetingServiceExecutionVO vo = service.detail(1L, 30L);
        assertEquals("30", vo.getId());
        assertEquals("GAD-MSE000001", vo.getExecutionNo());

        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(2L, 30L)).getMessage());

        when(executionMapper.selectById(31L)).thenReturn(null);
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 31L)).getMessage());

        when(executionMapper.selectById(32L)).thenReturn(
                executionEntity(32L, 21L, 8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null));
        when(requestMapper.selectById(21L)).thenReturn(null);
        assertEquals("服务执行记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 32L)).getMessage());
    }
}
