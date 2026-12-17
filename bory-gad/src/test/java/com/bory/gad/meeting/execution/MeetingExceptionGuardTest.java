package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingException;
import com.bory.gad.meeting.execution.dto.MeetingExceptionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExceptionQuery;
import com.bory.gad.meeting.execution.dto.MeetingExceptionUpsertRequest;
import com.bory.gad.meeting.execution.mapper.MeetingExceptionMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingExceptionServiceImpl;
import com.bory.gad.meeting.execution.service.impl.MeetingExceptionTxService;
import com.bory.gad.meeting.execution.vo.MeetingExceptionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议现场异常编排守卫：编号自动发放与防手工、字段枚举/必填/默认严重程度、跨公司正式会议门禁、
 * 所属会议不可变更、仅 OPEN/PROCESSING 可编辑与指派、解决仅 PROCESSING、复核关闭仅 RESOLVED 且
 * 复核人不得为解决人、幂等重放与查询/详情公司隔离。
 */
class MeetingExceptionGuardTest extends MeetingExecutionGuardTestBase {

    private MeetingExceptionTxService txService;

    private MeetingExceptionMapper exceptionMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingExceptionServiceImpl service;

    private final LocalDateTime ten = LocalDateTime.of(2026, 12, 20, 10, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingExceptionTxService.class);
        exceptionMapper = mock(MeetingExceptionMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingExceptionServiceImpl(txService, exceptionMapper, meetingInfoMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingExecutionConstants.NUMBER_EXCEPTION, null)).thenReturn("GAD-MEX000001");
    }

    private MeetingInfo meeting(long id, long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus("IN_PROGRESS");
        return meeting;
    }

    private MeetingException exceptionEntity(long id, long companyId, String status) {
        MeetingException entity = new MeetingException();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setExceptionNo("GAD-MEX000001");
        entity.setMeetingId(10L);
        entity.setExceptionType("EQUIPMENT");
        entity.setSeverity("HIGH");
        entity.setDescription("投影仪故障");
        entity.setOccurredAt(ten);
        entity.setReportedBy(2L);
        entity.setStatus(status);
        return entity;
    }

    private MeetingExceptionUpsertRequest upsertReq() {
        MeetingExceptionUpsertRequest request = new MeetingExceptionUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(10L);
        request.setExceptionType("room");
        request.setDescription(" 投影仪故障 ");
        request.setAssignedTo(9L);
        return request;
    }

    private MeetingExceptionActionRequest actionReq() {
        return new MeetingExceptionActionRequest();
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesDefaultsGeneratesNumberAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingException.class), eq(operator), eq("key"), anyString()))
                .thenReturn(200L);

        String result = service.create(upsertReq(), "key");

        assertEquals("200", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(MeetingExecutionConstants.NUMBER_EXCEPTION, null);
        ArgumentCaptor<MeetingException> captor = ArgumentCaptor.forClass(MeetingException.class);
        verify(txService).create(captor.capture(), eq(operator), eq("key"), anyString());
        MeetingException saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-MEX000001", saved.getExceptionNo());
        assertEquals(10L, saved.getMeetingId());
        assertEquals("ROOM", saved.getExceptionType());
        assertEquals("MEDIUM", saved.getSeverity());
        assertEquals("投影仪故障", saved.getDescription());
        assertNotNull(saved.getOccurredAt());
        assertEquals(2L, saved.getReportedBy());
        assertEquals(9L, saved.getAssignedTo());
        assertNull(saved.getStatus());
    }

    @Test
    void create_rejectsManualNumberInvalidFieldsAndCrossCompanyMeeting() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.create(null, "key")).getMessage());

        MeetingExceptionUpsertRequest manualNo = upsertReq();
        manualNo.setExceptionNo("GAD-MEX999999");
        assertEquals("异常编号由系统自动生成，不允许手工指定",
                assertThrows(ServiceException.class, () -> service.create(manualNo, "key")).getMessage());

        MeetingExceptionUpsertRequest missingMeeting = upsertReq();
        missingMeeting.setMeetingId(null);
        assertEquals("正式会议不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingMeeting, "key")).getMessage());

        MeetingExceptionUpsertRequest badType = upsertReq();
        badType.setExceptionType("BAD");
        assertEquals("异常类型不正确：BAD",
                assertThrows(ServiceException.class, () -> service.create(badType, "key")).getMessage());

        MeetingExceptionUpsertRequest badSeverity = upsertReq();
        badSeverity.setSeverity("BAD");
        assertEquals("严重程度不正确：BAD",
                assertThrows(ServiceException.class, () -> service.create(badSeverity, "key")).getMessage());

        MeetingExceptionUpsertRequest missingDescription = upsertReq();
        missingDescription.setDescription("   ");
        assertEquals("异常描述不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingDescription, "key"))
                        .getMessage());

        MeetingExceptionUpsertRequest badReporter = upsertReq();
        badReporter.setReportedBy(0L);
        assertEquals("报告人不能为空",
                assertThrows(ServiceException.class, () -> service.create(badReporter, "key")).getMessage());

        MeetingExceptionUpsertRequest badAssignee = upsertReq();
        badAssignee.setAssignedTo(0L);
        assertEquals("处理责任人ID格式不正确",
                assertThrows(ServiceException.class, () -> service.create(badAssignee, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(upsertReq(), "key")).getMessage());
        verify(numberGenerator, never()).next(anyString(), any());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(numberGenerator.next(MeetingExecutionConstants.NUMBER_EXCEPTION, null)).thenReturn(" ");
        assertEquals("异常编号生成失败",
                assertThrows(ServiceException.class, () -> service.create(upsertReq(), "key")).getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_replaySkipsMeetingLookupNumberAndTx() {
        when(idempotencyGuard.findReplayResult(eq(MeetingExecutionConstants.BIZ_EXCEPTION), eq("key"),
                anyString())).thenReturn(200L);
        assertEquals("200", service.create(upsertReq(), "key"));
        verify(meetingInfoMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_keepsSeverityAndOccurredAtWhenOmittedAndDelegatesPatch() {
        MeetingException current = exceptionEntity(200L, 1L, "OPEN");
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        MeetingExceptionUpsertRequest request = upsertReq();
        request.setExceptionType("equipment");
        request.setDescription(" 更新描述 ");

        service.update(200L, request, "key");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingException> patchCaptor = ArgumentCaptor.forClass(MeetingException.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingException patch = patchCaptor.getValue();
        assertEquals("EQUIPMENT", patch.getExceptionType());
        assertEquals("HIGH", patch.getSeverity());
        assertEquals("更新描述", patch.getDescription());
        assertEquals(ten, patch.getOccurredAt());
    }

    @Test
    void update_appliesExplicitSeverityOccurredAtAndDefaultsNullCurrentSeverity() {
        MeetingException current = exceptionEntity(200L, 1L, "PROCESSING");
        current.setSeverity(null);
        current.setOccurredAt(null);
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        MeetingExceptionUpsertRequest request = upsertReq();
        request.setSeverity("critical");
        LocalDateTime occurredAt = ten.plusMinutes(5);
        request.setOccurredAt(occurredAt);

        service.update(200L, request, "key");

        ArgumentCaptor<MeetingException> patchCaptor = ArgumentCaptor.forClass(MeetingException.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("key"), anyString());
        assertEquals("CRITICAL", patchCaptor.getValue().getSeverity());
        assertEquals(occurredAt, patchCaptor.getValue().getOccurredAt());

        MeetingException another = exceptionEntity(201L, 1L, "OPEN");
        another.setSeverity(null);
        when(exceptionMapper.selectById(201L)).thenReturn(another);
        service.update(201L, upsertReq(), "key");
        ArgumentCaptor<MeetingException> secondCaptor = ArgumentCaptor.forClass(MeetingException.class);
        verify(txService).update(eq(another), secondCaptor.capture(), eq(operator), eq("key"), anyString());
        assertEquals("MEDIUM", secondCaptor.getValue().getSeverity());
    }

    @Test
    void update_rejectsMeetingChangeNonEditableStatusAndMissingRecord() {
        MeetingException current = exceptionEntity(200L, 1L, "OPEN");
        when(exceptionMapper.selectById(200L)).thenReturn(current);

        MeetingExceptionUpsertRequest changeMeeting = upsertReq();
        changeMeeting.setMeetingId(11L);
        assertEquals("会议现场异常不允许变更所属会议",
                assertThrows(ServiceException.class, () -> service.update(200L, changeMeeting, "key")).getMessage());

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "RESOLVED"));
        assertEquals("会议现场异常当前状态不允许编辑：RESOLVED",
                assertThrows(ServiceException.class, () -> service.update(200L, upsertReq(), "key")).getMessage());

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "CLOSED"));
        assertEquals("会议现场异常当前状态不允许编辑：CLOSED",
                assertThrows(ServiceException.class, () -> service.update(200L, upsertReq(), "key")).getMessage());

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 2L, "OPEN"));
        assertEquals("会议现场异常不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(200L, upsertReq(), "key")).getMessage());

        assertEquals("会议现场异常ID不能为空",
                assertThrows(ServiceException.class, () -> service.update(null, upsertReq(), "key")).getMessage());
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.update(200L, null, "key")).getMessage());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_replaySkipsLookupAndTx() {
        when(idempotencyGuard.findReplayResult(eq(MeetingExecutionConstants.BIZ_EXCEPTION), eq("key"),
                anyString())).thenReturn(200L);
        service.update(200L, upsertReq(), "key");
        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 指派

    @Test
    void assign_validatesAssigneeStatusAndDelegates() {
        MeetingExceptionActionRequest missingAssignee = actionReq();
        assertEquals("处理责任人不能为空",
                assertThrows(ServiceException.class, () -> service.assign(1L, 200L, missingAssignee, "key"))
                        .getMessage());

        MeetingException current = exceptionEntity(200L, 1L, "OPEN");
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        MeetingExceptionActionRequest request = actionReq();
        request.setAssignedTo(9L);
        request.setReason(" 指派设备组 ");

        service.assign(1L, 200L, request, "key");

        verify(txService).assign(eq(current), eq(9L), eq("指派设备组"), eq(operator), eq("key"), anyString());

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "PROCESSING"));
        service.assign(1L, 200L, request, "key");

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "RESOLVED"));
        assertEquals("会议现场异常当前状态不允许指派：RESOLVED",
                assertThrows(ServiceException.class, () -> service.assign(1L, 200L, request, "key")).getMessage());

        MeetingExceptionActionRequest companyOnly = actionReq();
        companyOnly.setAssignedTo(9L);
        companyOnly.setCompanyId(1L);
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        service.assign(null, 200L, companyOnly, "key");
        verify(companyScopeResolver, org.mockito.Mockito.times(5)).assertWritable(2L, 1L);
    }

    @Test
    void assign_replaySkipsLookupAndTx() {
        when(idempotencyGuard.findReplayResult(eq(MeetingExecutionConstants.BIZ_EXCEPTION), eq("key"),
                anyString())).thenReturn(200L);
        MeetingExceptionActionRequest request = actionReq();
        request.setAssignedTo(9L);
        service.assign(1L, 200L, request, "key");
        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).assign(any(), anyLong(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 解决

    @Test
    void resolve_requiresResolutionAndOnlyProcessing() {
        MeetingExceptionActionRequest missing = actionReq();
        assertEquals("处理结果不能为空",
                assertThrows(ServiceException.class, () -> service.resolve(1L, 200L, missing, "key")).getMessage());

        MeetingExceptionActionRequest tooLong = actionReq();
        tooLong.setResolution("修".repeat(2001));
        assertEquals("处理结果超长，最多 2000 字符",
                assertThrows(ServiceException.class, () -> service.resolve(1L, 200L, tooLong, "key")).getMessage());

        MeetingExceptionActionRequest request = actionReq();
        request.setResolution(" 已更换投影仪 ");
        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "OPEN"));
        assertEquals("会议现场异常当前状态不允许解决：OPEN",
                assertThrows(ServiceException.class, () -> service.resolve(1L, 200L, request, "key")).getMessage());

        MeetingException current = exceptionEntity(200L, 1L, "PROCESSING");
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        service.resolve(1L, 200L, request, "key");

        verify(txService).resolve(eq(current), eq("已更换投影仪"), eq(operator), eq("key"), anyString());
    }

    @Test
    void resolve_replaySkipsLookupAndTx() {
        when(idempotencyGuard.findReplayResult(eq(MeetingExecutionConstants.BIZ_EXCEPTION), eq("key"),
                anyString())).thenReturn(200L);
        MeetingExceptionActionRequest request = actionReq();
        request.setResolution("已修复");
        service.resolve(1L, 200L, request, "key");
        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).resolve(any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 复核关闭

    @Test
    void verify_enforcesResolvedStatusAndResolverMutex() {
        MeetingExceptionActionRequest request = actionReq();
        request.setReason(" 复核通过 ");

        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "OPEN"));
        assertEquals("会议现场异常当前状态不允许复核关闭：OPEN",
                assertThrows(ServiceException.class, () -> service.verify(1L, 200L, request, "key")).getMessage());

        MeetingException resolvedBySelf = exceptionEntity(200L, 1L, "RESOLVED");
        resolvedBySelf.setResolvedBy(2L);
        when(exceptionMapper.selectById(200L)).thenReturn(resolvedBySelf);
        assertEquals("复核人不得为解决人",
                assertThrows(ServiceException.class, () -> service.verify(1L, 200L, request, "key")).getMessage());
        verify(txService, never()).verify(any(), any(), any(), anyString(), anyString());

        setOperator(3L);
        service.verify(1L, 200L, request, "key");
        verify(txService).verify(eq(resolvedBySelf), eq("复核通过"), eq(operator), eq("key"), anyString());
    }

    @Test
    void verify_optionalReasonAndReplaySkipsLookup() {
        MeetingException current = exceptionEntity(200L, 1L, "RESOLVED");
        current.setResolvedBy(2L);
        when(exceptionMapper.selectById(200L)).thenReturn(current);
        setOperator(3L);
        service.verify(1L, 200L, null, "key");
        verify(txService).verify(eq(current), isNull(), eq(operator), eq("key"), anyString());

        when(idempotencyGuard.findReplayResult(eq(MeetingExecutionConstants.BIZ_EXCEPTION), eq("key"),
                anyString())).thenReturn(200L);
        service.verify(1L, 200L, actionReq(), "key");
        verify(txService, org.mockito.Mockito.times(1)).verify(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_validatesFiltersAndMapsVo() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());
        MeetingExceptionQuery missingCompany = new MeetingExceptionQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(missingCompany)).getMessage());

        MeetingExceptionQuery badStatus = new MeetingExceptionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("BAD");
        assertEquals("异常状态不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badStatus)).getMessage());

        MeetingExceptionQuery badSeverity = new MeetingExceptionQuery();
        badSeverity.setCompanyId(1L);
        badSeverity.setSeverity("BAD");
        assertEquals("严重程度不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badSeverity)).getMessage());

        MeetingExceptionQuery badType = new MeetingExceptionQuery();
        badType.setCompanyId(1L);
        badType.setExceptionType("BAD");
        assertEquals("异常类型不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badType)).getMessage());

        MeetingExceptionQuery query = new MeetingExceptionQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setAssignedTo(9L);
        query.setStatus("open");
        query.setSeverity("high");
        query.setExceptionType("room");
        query.setKeyword(" 投影 ");
        Page<MeetingException> source = new Page<>(1, 10);
        MeetingException entity = exceptionEntity(200L, 1L, "OPEN");
        entity.setAssignedTo(9L);
        source.setRecords(List.of(entity));
        source.setTotal(1L);
        when(exceptionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingExceptionVO vo = result.getRecords().get(0);
        assertEquals("200", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-MEX000001", vo.getExceptionNo());
        assertEquals("10", vo.getMeetingId());
        assertEquals("EQUIPMENT", vo.getExceptionType());
        assertEquals("HIGH", vo.getSeverity());
        assertEquals("2026-12-20 10:00:00", vo.getOccurredAt());
        assertEquals("2", vo.getReportedBy());
        assertEquals("9", vo.getAssignedTo());
        assertEquals("OPEN", vo.getStatus());

        when(exceptionMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    @Test
    void detail_enforcesCompanyAndMapsVo() {
        when(exceptionMapper.selectById(200L)).thenReturn(exceptionEntity(200L, 1L, "OPEN"));

        MeetingExceptionVO vo = service.detail(1L, 200L);
        assertEquals("200", vo.getId());
        assertEquals("GAD-MEX000001", vo.getExceptionNo());

        assertEquals("会议现场异常不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(2L, 200L)).getMessage());
        assertEquals("会议现场异常ID不能为空",
                assertThrows(ServiceException.class, () -> service.detail(1L, null)).getMessage());
        when(exceptionMapper.selectById(201L)).thenReturn(null);
        assertEquals("会议现场异常不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 201L)).getMessage());
    }
}
