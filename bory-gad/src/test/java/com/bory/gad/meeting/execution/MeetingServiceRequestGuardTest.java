package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestLineRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestQuery;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestUpsertRequest;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceRequestServiceImpl;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceRequestTxService;
import com.bory.gad.meeting.execution.vo.MeetingServiceRequestVO;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议服务申请编排守卫：编号防手工与自动发号、枚举/必填/明细行号校验与默认数量、
 * 跨公司正式会议门禁、草稿态独占编辑与明细整单替换、状态机各动作来源白名单、
 * 确认人不得为申请人、驳回/取消必填原因、幂等重放与 VO 映射。
 */
class MeetingServiceRequestGuardTest extends MeetingExecutionGuardTestBase {

    private MeetingServiceRequestTxService txService;

    private MeetingServiceRequestMapper requestMapper;

    private MeetingServiceRequestLineMapper lineMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingServiceRequestServiceImpl service;

    private final LocalDateTime requiredAt = LocalDateTime.of(2026, 12, 20, 9, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingServiceRequestTxService.class);
        requestMapper = mock(MeetingServiceRequestMapper.class);
        lineMapper = mock(MeetingServiceRequestLineMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingServiceRequestServiceImpl(txService, requestMapper, lineMapper,
                meetingInfoMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingExecutionConstants.NUMBER_SERVICE, null)).thenReturn("GAD-MS000001");
    }

    private MeetingInfo meeting(long id, long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus("PLANNED");
        return meeting;
    }

    private MeetingServiceRequest requestEntity(long id, long companyId, String status, Long requestedBy) {
        MeetingServiceRequest entity = new MeetingServiceRequest();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setServiceNo("GAD-MS000001");
        entity.setMeetingId(10L);
        entity.setServiceType("CATERING");
        entity.setRequestedBy(requestedBy);
        entity.setRequiredAt(requiredAt);
        entity.setServiceDescription("会议茶歇服务");
        entity.setEstimatedCost(new BigDecimal("10.50"));
        entity.setStatus(status);
        return entity;
    }

    private MeetingServiceRequestLineRequest lineReq(Integer lineNo, String itemType, String itemName) {
        MeetingServiceRequestLineRequest line = new MeetingServiceRequestLineRequest();
        line.setLineNo(lineNo);
        line.setItemType(itemType);
        line.setItemName(itemName);
        return line;
    }

    private MeetingServiceRequestUpsertRequest upsertReq(Long meetingId) {
        MeetingServiceRequestUpsertRequest request = new MeetingServiceRequestUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(meetingId);
        request.setServiceType("catering");
        request.setRequiredAt(requiredAt);
        request.setServiceDescription(" 会议茶歇服务 ");
        request.setEstimatedCost(new BigDecimal("100"));
        request.setCurrencyCode("CNY");
        List<MeetingServiceRequestLineRequest> lines = new ArrayList<>();
        lines.add(lineReq(null, "consumable", "矿泉水"));
        request.setLines(lines);
        return request;
    }

    private MeetingServiceRequestActionRequest actionReq() {
        return new MeetingServiceRequestActionRequest();
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesDefaultsGeneratesNumberAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingServiceRequest.class), anyList(), eq(operator), eq("key"), anyString()))
                .thenReturn(100L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("100", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(MeetingExecutionConstants.NUMBER_SERVICE, null);
        ArgumentCaptor<MeetingServiceRequest> requestCaptor = ArgumentCaptor.forClass(MeetingServiceRequest.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingServiceRequestLine>> lineCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(requestCaptor.capture(), lineCaptor.capture(), eq(operator), eq("key"),
                anyString());
        MeetingServiceRequest saved = requestCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-MS000001", saved.getServiceNo());
        assertEquals(10L, saved.getMeetingId());
        assertEquals("CATERING", saved.getServiceType());
        assertEquals(2L, saved.getRequestedBy());
        assertEquals("会议茶歇服务", saved.getServiceDescription());
        assertEquals(requiredAt, saved.getRequiredAt());
        assertEquals("CNY", saved.getCurrencyCode());
        assertNull(saved.getStatus());
        List<MeetingServiceRequestLine> lines = lineCaptor.getValue();
        assertEquals(1, lines.size());
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals("CONSUMABLE", lines.get(0).getItemType());
        assertEquals("矿泉水", lines.get(0).getItemName());
        assertEquals(BigDecimal.ONE, lines.get(0).getQuantity());
    }

    @Test
    void create_rejectsManualNumberAndInvalidFields() {
        MeetingServiceRequestUpsertRequest manualNo = upsertReq(10L);
        manualNo.setServiceNo("GAD-MS999999");
        assertEquals("服务申请单号由系统自动生成，不允许手工指定",
                assertThrows(ServiceException.class, () -> service.create(manualNo, "key")).getMessage());

        MeetingServiceRequestUpsertRequest badType = upsertReq(10L);
        badType.setServiceType("BAD");
        assertEquals("服务类型不正确：BAD",
                assertThrows(ServiceException.class, () -> service.create(badType, "key")).getMessage());

        MeetingServiceRequestUpsertRequest missingRequiredAt = upsertReq(10L);
        missingRequiredAt.setRequiredAt(null);
        assertEquals("要求完成时间不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingRequiredAt, "key")).getMessage());

        MeetingServiceRequestUpsertRequest missingMeeting = upsertReq(null);
        assertEquals("正式会议不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingMeeting, "key")).getMessage());

        MeetingServiceRequestUpsertRequest negativeCost = upsertReq(10L);
        negativeCost.setEstimatedCost(new BigDecimal("-1"));
        assertEquals("预计费用不能为负数",
                assertThrows(ServiceException.class, () -> service.create(negativeCost, "key")).getMessage());

        MeetingServiceRequestUpsertRequest badLine = upsertReq(10L);
        badLine.setLines(List.of(lineReq(1, "consumable", "矿泉水"), lineReq(1, "food", "水果")));
        assertEquals("服务申请明细行号重复：1",
                assertThrows(ServiceException.class, () -> service.create(badLine, "key")).getMessage());

        MeetingServiceRequestUpsertRequest badQuantity = upsertReq(10L);
        MeetingServiceRequestLineRequest zeroQty = lineReq(null, "consumable", "矿泉水");
        zeroQty.setQuantity(BigDecimal.ZERO);
        badQuantity.setLines(List.of(zeroQty));
        assertEquals("数量必须大于 0",
                assertThrows(ServiceException.class, () -> service.create(badQuantity, "key")).getMessage());

        verify(txService, never()).create(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsCrossCompanyMeetingAndReplaysIdempotentResult() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(upsertReq(10L), "key")).getMessage());
        verify(numberGenerator, never()).next(anyString(), any());

        when(idempotencyGuard.findReplayResult(eq("GAD_MEETING_SERVICE_REQUEST"), eq("key"), anyString()))
                .thenReturn(100L);
        assertEquals("100", service.create(upsertReq(10L), "key"));
        verify(txService, never()).create(any(), anyList(), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_assignsLineNumbersWhenMissing() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingServiceRequest.class), anyList(), eq(operator), eq("key"), anyString()))
                .thenReturn(101L);
        MeetingServiceRequestUpsertRequest request = upsertReq(10L);
        request.setLines(List.of(lineReq(2, "consumable", "矿泉水"), lineReq(null, "food", "水果")));

        service.create(request, "key");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingServiceRequestLine>> lineCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(any(MeetingServiceRequest.class), lineCaptor.capture(), eq(operator),
                eq("key"), anyString());
        assertEquals(2, lineCaptor.getValue().get(0).getLineNo());
        assertEquals(3, lineCaptor.getValue().get(1).getLineNo());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_validatesCompanyAndMapsVo() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());
        MeetingServiceRequestQuery missingCompany = new MeetingServiceRequestQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(missingCompany)).getMessage());

        MeetingServiceRequestQuery query = new MeetingServiceRequestQuery();
        query.setCompanyId(1L);
        query.setStatus("draft");
        query.setServiceType("catering");
        Page<MeetingServiceRequest> source = new Page<>(1, 10);
        source.setRecords(List.of(requestEntity(100L, 1L, "DRAFT", 5L)));
        source.setTotal(1L);
        when(requestMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingServiceRequestVO vo = result.getRecords().get(0);
        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-MS000001", vo.getServiceNo());
        assertEquals("10.50", vo.getEstimatedCost());
        assertEquals("2026-12-20 09:00:00", vo.getRequiredAt());
        assertEquals("DRAFT", vo.getStatus());

        when(requestMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    @Test
    void detail_checksCompanyAndLoadsLines() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "DRAFT", 5L));
        MeetingServiceRequestLine line = new MeetingServiceRequestLine();
        line.setId(200L);
        line.setRequestId(100L);
        line.setLineNo(1);
        line.setItemType("CONSUMABLE");
        line.setItemName("矿泉水");
        line.setQuantity(new BigDecimal("2"));
        line.setEstimatedUnitPrice(new BigDecimal("2.50"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        MeetingServiceRequestVO vo = service.detail(1L, 100L);

        assertEquals("100", vo.getId());
        assertNotNull(vo.getLines());
        assertEquals(1, vo.getLines().size());
        assertEquals("200", vo.getLines().get(0).getId());
        assertEquals("2", vo.getLines().get(0).getQuantity());
        assertEquals("2.50", vo.getLines().get(0).getEstimatedUnitPrice());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 2L, "DRAFT", 5L));
        assertEquals("会议服务申请不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 100L)).getMessage());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_rejectsNonDraftAndDelegatesDraftPatchWithReplacedLines() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "SUBMITTED", 5L));
        assertEquals("会议服务申请当前状态不允许编辑：SUBMITTED",
                assertThrows(ServiceException.class, () -> service.update(100L, upsertReq(10L), "key")).getMessage());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "DRAFT", 5L));
        service.update(100L, upsertReq(10L), "key");

        ArgumentCaptor<MeetingServiceRequest> patchCaptor = ArgumentCaptor.forClass(MeetingServiceRequest.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingServiceRequestLine>> lineCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(any(MeetingServiceRequest.class), patchCaptor.capture(), lineCaptor.capture(),
                eq(operator), eq("key"), anyString());
        MeetingServiceRequest patch = patchCaptor.getValue();
        assertEquals("CATERING", patch.getServiceType());
        assertEquals(5L, patch.getRequestedBy());
        assertEquals("会议茶歇服务", patch.getServiceDescription());
        assertEquals(1, lineCaptor.getValue().size());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 2L, "DRAFT", 5L));
        assertEquals("会议服务申请不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(100L, upsertReq(10L), "key")).getMessage());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void submit_delegatesOnlyFromDraft() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "DRAFT", 2L));
        service.submit(1L, 100L, "key");
        verify(txService).submit(any(MeetingServiceRequest.class), eq(operator), eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "SUBMITTED", 2L));
        assertEquals("会议服务申请当前状态不允许提交：SUBMITTED",
                assertThrows(ServiceException.class, () -> service.submit(1L, 100L, "key")).getMessage());

        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.submit(null, 100L, "key")).getMessage());
    }

    @Test
    void confirm_enforcesConfirmerNotRequesterAndSubmittedStatus() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "SUBMITTED", 2L));
        assertEquals("确认人不得为申请人",
                assertThrows(ServiceException.class,
                        () -> service.confirm(1L, 100L, actionReq(), "key")).getMessage());
        verify(txService, never()).confirm(any(), any(), anyString(), anyString());

        setOperator(3L);
        service.confirm(1L, 100L, actionReq(), "key");
        verify(txService).confirm(any(MeetingServiceRequest.class), eq(operator), eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "CONFIRMED", 2L));
        assertEquals("会议服务申请当前状态不允许确认：CONFIRMED",
                assertThrows(ServiceException.class,
                        () -> service.confirm(1L, 100L, actionReq(), "key")).getMessage());
    }

    @Test
    void reject_requiresReasonAndSubmittedStatus() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "SUBMITTED", 2L));
        assertEquals("驳回原因不能为空",
                assertThrows(ServiceException.class, () -> service.reject(1L, 100L, null, "key")).getMessage());
        MeetingServiceRequestActionRequest blank = actionReq();
        blank.setReason("   ");
        assertEquals("驳回原因不能为空",
                assertThrows(ServiceException.class, () -> service.reject(1L, 100L, blank, "key")).getMessage());

        MeetingServiceRequestActionRequest reject = actionReq();
        reject.setChangeReason(" 物料不足 ");
        service.reject(1L, 100L, reject, "key");
        verify(txService).reject(any(MeetingServiceRequest.class), eq("物料不足"), eq(operator),
                eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "DRAFT", 2L));
        assertEquals("会议服务申请当前状态不允许驳回：DRAFT",
                assertThrows(ServiceException.class, () -> service.reject(1L, 100L, reject, "key")).getMessage());
    }

    @Test
    void assign_requiresAssigneeAndAllowedStatuses() {
        assertEquals("执行责任人不能为空",
                assertThrows(ServiceException.class, () -> service.assign(1L, 100L, actionReq(), "key")).getMessage());

        MeetingServiceRequestActionRequest assign = actionReq();
        assign.setAssignedTo(9L);
        assign.setReason("指派后勤组");
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "DRAFT", 2L));
        assertEquals("会议服务申请当前状态不允许指派：DRAFT",
                assertThrows(ServiceException.class, () -> service.assign(1L, 100L, assign, "key")).getMessage());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "CONFIRMED", 2L));
        service.assign(1L, 100L, assign, "key");
        verify(txService).assign(any(MeetingServiceRequest.class), eq(9L), eq("指派后勤组"),
                eq(operator), eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "PROCESSING", 2L));
        service.assign(1L, 100L, assign, "key");
        verify(txService, org.mockito.Mockito.times(2)).assign(any(MeetingServiceRequest.class), eq(9L),
                eq("指派后勤组"), eq(operator), eq("key"), anyString());
    }

    @Test
    void process_allowsConfirmedOrRejectedOnly() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "CONFIRMED", 2L));
        service.process(1L, 100L, actionReq(), "key");
        verify(txService).process(any(MeetingServiceRequest.class), isNull(), eq(operator), eq("key"),
                anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "REJECTED", 2L));
        service.process(1L, 100L, actionReq(), "key");
        verify(txService, org.mockito.Mockito.times(2)).process(any(MeetingServiceRequest.class), isNull(),
                eq(operator), eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "PROCESSING", 2L));
        assertEquals("会议服务申请当前状态不允许开始处理：PROCESSING",
                assertThrows(ServiceException.class, () -> service.process(1L, 100L, actionReq(), "key")).getMessage());
    }

    @Test
    void complete_requiresResultAndProcessingStatus() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "PROCESSING", 2L));
        assertEquals("执行结果不能为空",
                assertThrows(ServiceException.class, () -> service.complete(1L, 100L, null, "key")).getMessage());

        MeetingServiceRequestActionRequest complete = actionReq();
        complete.setExecutionResult(" 茶歇已布置完成 ");
        service.complete(1L, 100L, complete, "key");
        verify(txService).complete(any(MeetingServiceRequest.class), eq("茶歇已布置完成"), eq(operator),
                eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "CONFIRMED", 2L));
        assertEquals("会议服务申请当前状态不允许完成：CONFIRMED",
                assertThrows(ServiceException.class, () -> service.complete(1L, 100L, complete, "key")).getMessage());
    }

    @Test
    void cancel_requiresReasonAndAllowedStatuses() {
        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "PROCESSING", 2L));
        assertEquals("取消原因不能为空",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 100L, actionReq(), "key")).getMessage());

        MeetingServiceRequestActionRequest cancel = actionReq();
        cancel.setReason("会议取消不再需要服务");
        service.cancel(1L, 100L, cancel, "key");
        verify(txService).cancel(any(MeetingServiceRequest.class), eq("会议取消不再需要服务"),
                eq(operator), eq("key"), anyString());

        when(requestMapper.selectById(100L)).thenReturn(requestEntity(100L, 1L, "COMPLETED", 2L));
        assertEquals("会议服务申请当前状态不允许取消：COMPLETED",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 100L, cancel, "key")).getMessage());
    }

    @Test
    void submit_replaysIdempotentResultWithoutTouchingMappersOrTx() {
        when(idempotencyGuard.findReplayResult(eq("GAD_MEETING_SERVICE_REQUEST"), eq("key"), anyString()))
                .thenReturn(100L);

        service.submit(1L, 100L, "key");

        verify(requestMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }
}
