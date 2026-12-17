package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionCompleteRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionQuery;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionTrackRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionTrackingMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingResolutionServiceImpl;
import com.bory.gad.meeting.minutes.service.impl.MeetingResolutionTxService;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionTrackingVO;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议决议事项编排守卫：编号防手工与自动发号、优先级/日期区间/来源纪要归属校验、
 * 进度跟踪 [0,100) 两位小数（100 仅走完成确认）与状态流转（0 保持 / >0 IN_PROGRESS / OVERDUE 可恢复）、
 * 完成确认人与建立人/责任人分离、标记逾期须 due_date 已过、取消必填原因、跟踪历史按时间倒序与幂等重放。
 */
class MeetingResolutionGuardTest extends MinutesGuardTestBase {

    private MeetingResolutionTxService txService;

    private MeetingResolutionMapper resolutionMapper;

    private MeetingResolutionTrackingMapper trackingMapper;

    private MeetingMinutesMapper minutesMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingResolutionServiceImpl service;

    private final LocalDate startDate = LocalDate.of(2026, 12, 20);
    private final LocalDate dueDate = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingResolutionTxService.class);
        resolutionMapper = mock(MeetingResolutionMapper.class);
        trackingMapper = mock(MeetingResolutionTrackingMapper.class);
        minutesMapper = mock(MeetingMinutesMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingResolutionServiceImpl(txService, resolutionMapper, trackingMapper,
                minutesMapper, meetingInfoMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_RESOLUTION, null)).thenReturn("GAD-MRS000001");
    }

    private MeetingInfo meeting(long id, long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus("PLANNED");
        return meeting;
    }

    private MeetingMinutes minutes(long id, long companyId, long meetingId) {
        MeetingMinutes minutes = new MeetingMinutes();
        minutes.setId(id);
        minutes.setCompanyId(companyId);
        minutes.setMeetingId(meetingId);
        return minutes;
    }

    private MeetingResolution resolutionEntity(long id, long companyId, String status, Long createdBy,
                                               Long responsibleEmployeeId, LocalDate dueDate) {
        MeetingResolution entity = new MeetingResolution();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setResolutionNo("GAD-MRS000001");
        entity.setMeetingId(10L);
        entity.setMinutesId(20L);
        entity.setResolutionTitle("成立项目小组");
        entity.setResolutionContent("由张三负责推进");
        entity.setResponsibleEmployeeId(responsibleEmployeeId);
        entity.setResponsibleDeptId(40L);
        entity.setPlannedStartDate(startDate);
        entity.setDueDate(dueDate);
        entity.setPriority(MeetingMinutesConstants.PRIORITY_NORMAL);
        entity.setStatus(status);
        entity.setProgressPercent(new BigDecimal("30.50"));
        entity.setCreatedBy(createdBy);
        entity.setCreatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        return entity;
    }

    private MeetingResolutionUpsertRequest upsertReq(Long meetingId) {
        MeetingResolutionUpsertRequest request = new MeetingResolutionUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(meetingId);
        request.setMinutesId(20L);
        request.setResolutionTitle(" 成立项目小组 ");
        request.setResolutionContent(" 由张三负责推进 ");
        request.setResponsibleEmployeeId(30L);
        request.setResponsibleDeptId(40L);
        request.setPlannedStartDate(startDate);
        request.setDueDate(dueDate);
        request.setPriority("high");
        return request;
    }

    private MeetingResolutionTrackRequest trackReq(String progress, String note) {
        MeetingResolutionTrackRequest request = new MeetingResolutionTrackRequest();
        request.setProgressPercent(progress == null ? null : new BigDecimal(progress));
        request.setProgressNote(note);
        return request;
    }

    private MeetingResolutionCompleteRequest completeReq(String note) {
        MeetingResolutionCompleteRequest request = new MeetingResolutionCompleteRequest();
        request.setCompletionNote(note);
        return request;
    }

    private MeetingResolutionActionRequest actionReq(String reason) {
        MeetingResolutionActionRequest request = new MeetingResolutionActionRequest();
        request.setReason(reason);
        return request;
    }

    private MeetingResolutionTracking trackingEntity(long id, String progress, String note, LocalDateTime operatedAt) {
        MeetingResolutionTracking tracking = new MeetingResolutionTracking();
        tracking.setId(id);
        tracking.setResolutionId(100L);
        tracking.setProgressPercent(new BigDecimal(progress));
        tracking.setProgressNote(note);
        tracking.setIssueDescription("缺少预算");
        tracking.setNextAction("提交预算");
        tracking.setOperatorId(2L);
        tracking.setOperatedAt(operatedAt);
        tracking.setCreatedAt(operatedAt);
        return tracking;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsDefaultsNormalPriorityGeneratesNumberAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 1L, 10L));
        when(txService.create(any(MeetingResolution.class), any(), anyString(), anyString())).thenReturn(100L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("100", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingResolution> entityCaptor = ArgumentCaptor.forClass(MeetingResolution.class);
        verify(txService).create(entityCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingResolution saved = entityCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-MRS000001", saved.getResolutionNo());
        assertEquals(10L, saved.getMeetingId());
        assertEquals(20L, saved.getMinutesId());
        assertEquals("成立项目小组", saved.getResolutionTitle());
        assertEquals("由张三负责推进", saved.getResolutionContent());
        assertEquals(30L, saved.getResponsibleEmployeeId());
        assertEquals(40L, saved.getResponsibleDeptId());
        assertEquals(startDate, saved.getPlannedStartDate());
        assertEquals(dueDate, saved.getDueDate());
        assertEquals("HIGH", saved.getPriority());
        assertEquals(2L, saved.getCreatedBy());
        assertNull(saved.getStatus());
        assertNull(saved.getProgressPercent());
    }

    @Test
    void create_defaultsPriorityNormalAndOptionalMinutesWhenAbsent() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingResolution.class), any(), anyString(), anyString())).thenReturn(100L);
        MeetingResolutionUpsertRequest request = upsertReq(10L);
        request.setPriority(null);
        request.setMinutesId(null);

        service.create(request, "key");

        ArgumentCaptor<MeetingResolution> entityCaptor = ArgumentCaptor.forClass(MeetingResolution.class);
        verify(txService).create(entityCaptor.capture(), eq(operator), eq("key"), anyString());
        assertEquals(MeetingMinutesConstants.PRIORITY_NORMAL, entityCaptor.getValue().getPriority());
        assertNull(entityCaptor.getValue().getMinutesId());
        verifyNoInteractions(minutesMapper);
    }

    @Test
    void create_rejectsManualNumberMissingFieldsBadEnumAndInvalidDateRange() {
        MeetingResolutionUpsertRequest manualNo = upsertReq(10L);
        manualNo.setResolutionNo("GAD-MRS999999");
        assertMessage("决议编号由系统自动生成，不允许手工指定", () -> service.create(manualNo, "key"));

        assertMessage("正式会议不能为空", () -> service.create(upsertReq(null), "key"));

        MeetingResolutionUpsertRequest blankTitle = upsertReq(10L);
        blankTitle.setResolutionTitle("  ");
        assertMessage("决议标题不能为空", () -> service.create(blankTitle, "key"));

        MeetingResolutionUpsertRequest blankContent = upsertReq(10L);
        blankContent.setResolutionContent("  ");
        assertMessage("决议内容不能为空", () -> service.create(blankContent, "key"));

        MeetingResolutionUpsertRequest badPriority = upsertReq(10L);
        badPriority.setPriority("critical");
        assertMessage("优先级不正确：CRITICAL", () -> service.create(badPriority, "key"));

        MeetingResolutionUpsertRequest badRange = upsertReq(10L);
        badRange.setPlannedStartDate(dueDate.plusDays(1));
        assertMessage("计划开始日期不能晚于要求完成日期", () -> service.create(badRange, "key"));

        MeetingResolutionUpsertRequest badMinutes = upsertReq(10L);
        badMinutes.setMinutesId(0L);
        assertMessage("来源纪要格式不正确", () -> service.create(badMinutes, "key"));

        MeetingResolutionUpsertRequest badResponsible = upsertReq(10L);
        badResponsible.setResponsibleEmployeeId(-1L);
        assertMessage("责任员工ID格式不正确", () -> service.create(badResponsible, "key"));

        verifyNoInteractions(txService);
        verifyNoInteractions(numberGenerator);
    }

    @Test
    void create_rejectsCrossCompanyMeetingAndSourceMinutesMismatch() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L));
        assertMessage("正式会议不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 2L, 10L));
        assertMessage("来源纪要不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 1L, 11L));
        assertMessage("来源纪要不属于该会议", () -> service.create(upsertReq(10L), "key"));

        when(minutesMapper.selectById(20L)).thenReturn(null);
        assertMessage("来源纪要不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 1L, 10L));
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_RESOLUTION, null)).thenReturn("");
        assertMessage("决议编号生成失败", () -> service.create(upsertReq(10L), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void create_replaysIdempotentResultWithoutValidatingMeeting() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(77L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("77", result);
        verifyNoInteractions(meetingInfoMapper);
        verifyNoInteractions(minutesMapper);
        verifyNoInteractions(numberGenerator);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_keepsCurrentPriorityWhenOmittedAndDelegatesPatch() {
        MeetingResolution current = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, dueDate);
        current.setPriority("URGENT");
        when(resolutionMapper.selectById(100L)).thenReturn(current);
        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 1L, 10L));
        MeetingResolutionUpsertRequest request = upsertReq(10L);
        request.setPriority(null);

        service.update(100L, request, "key");

        ArgumentCaptor<MeetingResolution> patchCaptor = ArgumentCaptor.forClass(MeetingResolution.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingResolution patch = patchCaptor.getValue();
        assertEquals("URGENT", patch.getPriority());
        assertEquals("成立项目小组", patch.getResolutionTitle());
        assertEquals("由张三负责推进", patch.getResolutionContent());
        assertEquals(10L, patch.getMeetingId());
        assertEquals(20L, patch.getMinutesId());
        assertEquals(30L, patch.getResponsibleEmployeeId());
        assertEquals(startDate, patch.getPlannedStartDate());
        assertEquals(dueDate, patch.getDueDate());
    }

    @Test
    void update_rejectsMeetingChangeDisallowedStatusMismatchedMinutesAndCrossCompany() {
        MeetingResolution open = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, dueDate);
        when(resolutionMapper.selectById(100L)).thenReturn(open);
        assertMessage("会议决议不允许变更所属会议", () -> service.update(100L, upsertReq(11L), "key"));

        MeetingResolution completed = resolutionEntity(100L, 1L,
                MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED, 5L, 30L, dueDate);
        when(resolutionMapper.selectById(100L)).thenReturn(completed);
        assertMessage("GAD会议决议事项当前状态不允许编辑：COMPLETED",
                () -> service.update(100L, upsertReq(10L), "key"));

        MeetingResolution cancelled = resolutionEntity(100L, 1L,
                MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED, 5L, 30L, dueDate);
        when(resolutionMapper.selectById(100L)).thenReturn(cancelled);
        assertMessage("GAD会议决议事项当前状态不允许编辑：CANCELLED",
                () -> service.update(100L, upsertReq(10L), "key"));

        when(resolutionMapper.selectById(100L)).thenReturn(open);
        when(minutesMapper.selectById(20L)).thenReturn(minutes(20L, 1L, 99L));
        assertMessage("来源纪要不属于该会议", () -> service.update(100L, upsertReq(10L), "key"));

        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 2L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, 5L, 30L, dueDate));
        assertMessage("会议决议不存在或无权访问", () -> service.update(100L, upsertReq(10L), "key"));

        assertMessage("会议决议ID不能为空", () -> service.update(0L, upsertReq(10L), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void update_replaysIdempotentResultWithoutLoadingEntity() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);

        service.update(100L, upsertReq(10L), "key");

        verifyNoInteractions(resolutionMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 进度跟踪

    @Test
    void track_validatesProgressRangeScaleNoteAndRequest() {
        assertMessage("请求体不能为空", () -> service.track(1L, 100L, null, "key"));
        assertMessage("本次进度不能为空", () -> service.track(1L, 100L, trackReq(null, "说明"), "key"));
        assertMessage("进度百分比不能为负数", () -> service.track(1L, 100L, trackReq("-1", "说明"), "key"));
        assertMessage("进度百分比不能超过 100", () -> service.track(1L, 100L, trackReq("100.5", "说明"), "key"));
        assertMessage("进度达到 100% 时请使用完成确认操作",
                () -> service.track(1L, 100L, trackReq("100", "说明"), "key"));
        assertMessage("进度百分比最多保留 2 位小数",
                () -> service.track(1L, 100L, trackReq("33.333", "说明"), "key"));
        assertMessage("进度说明不能为空", () -> service.track(1L, 100L, trackReq("30", "  "), "key"));
        assertMessage("进度说明超长，最多 2000 字符",
                () -> service.track(1L, 100L, trackReq("30", "N".repeat(2001)), "key"));
        MeetingResolutionTrackRequest badIssue = trackReq("30", "说明");
        badIssue.setIssueDescription("I".repeat(2001));
        assertMessage("遇到的问题超长，最多 2000 字符", () -> service.track(1L, 100L, badIssue, "key"));
        MeetingResolutionTrackRequest badNext = trackReq("30", "说明");
        badNext.setNextAction("A".repeat(2001));
        assertMessage("下一步行动超长，最多 2000 字符", () -> service.track(1L, 100L, badNext, "key"));
        verifyNoInteractions(resolutionMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void track_zeroProgressKeepsCurrentStatusAndPersistsTrackingFields() {
        MeetingResolution current = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, dueDate);
        when(resolutionMapper.selectById(100L)).thenReturn(current);
        MeetingResolutionTrackRequest request = trackReq("0.00", " 已启动 ");
        request.setIssueDescription(" 缺少预算 ");
        request.setNextAction(" 提交预算 ");

        service.track(1L, 100L, request, "key");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingResolutionTracking> trackingCaptor =
                ArgumentCaptor.forClass(MeetingResolutionTracking.class);
        ArgumentCaptor<BigDecimal> progressCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(txService).track(eq(current), trackingCaptor.capture(), progressCaptor.capture(),
                eq(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN), eq(operator), eq("key"), anyString());
        assertEquals(0, progressCaptor.getValue().compareTo(BigDecimal.ZERO));
        MeetingResolutionTracking tracking = trackingCaptor.getValue();
        assertEquals(0, tracking.getProgressPercent().compareTo(BigDecimal.ZERO));
        assertEquals("已启动", tracking.getProgressNote());
        assertEquals("缺少预算", tracking.getIssueDescription());
        assertEquals("提交预算", tracking.getNextAction());
    }

    @Test
    void track_positiveProgressMovesToInProgressAndOverdueCanRecover() {
        MeetingResolution open = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, dueDate);
        when(resolutionMapper.selectById(100L)).thenReturn(open);

        service.track(1L, 100L, trackReq("30.50", "方案评审完成"), "key");

        ArgumentCaptor<MeetingResolutionTracking> openTracking = ArgumentCaptor.forClass(MeetingResolutionTracking.class);
        verify(txService).track(eq(open), openTracking.capture(), eq(new BigDecimal("30.50")),
                eq(MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS), eq(operator), eq("key"), anyString());
        assertEquals(new BigDecimal("30.50"), openTracking.getValue().getProgressPercent());
        assertEquals("方案评审完成", openTracking.getValue().getProgressNote());
        assertNull(openTracking.getValue().getIssueDescription());

        MeetingResolution overdue = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                5L, 30L, dueDate.minusDays(1));
        when(resolutionMapper.selectById(100L)).thenReturn(overdue);

        service.track(1L, 100L, trackReq("80", "恢复推进"), "key");

        verify(txService).track(eq(overdue), any(MeetingResolutionTracking.class), eq(new BigDecimal("80")),
                eq(MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS), eq(operator), eq("key"), anyString());
    }

    @Test
    void track_rejectsCompletedAndCancelledStatuses() {
        for (String status : List.of(MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED,
                MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED)) {
            when(resolutionMapper.selectById(100L)).thenReturn(
                    resolutionEntity(100L, 1L, status, 5L, 30L, dueDate));
            assertMessage("GAD会议决议事项当前状态不允许更新进度：" + status,
                    () -> service.track(1L, 100L, trackReq("50", "推进中"), "key"));
        }
        assertMessage("会议决议不存在或无权访问", () -> {
            when(resolutionMapper.selectById(100L)).thenReturn(
                    resolutionEntity(100L, 2L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, 5L, 30L, dueDate));
            service.track(1L, 100L, trackReq("50", "推进中"), "key");
        });
        verifyNoInteractions(txService);
    }

    @Test
    void track_replaysIdempotentResultWithoutLoadingEntity() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);

        service.track(1L, 100L, trackReq("30", "推进中"), "key");

        verifyNoInteractions(resolutionMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 完成确认

    @Test
    void complete_validatesRequestNoteStatusAndDutySeparation() {
        assertMessage("请求体不能为空", () -> service.complete(1L, 100L, null, "key"));
        assertMessage("完成说明不能为空", () -> service.complete(1L, 100L, completeReq(" "), "key"));
        assertMessage("完成说明超长，最多 2000 字符",
                () -> service.complete(1L, 100L, completeReq("C".repeat(2001)), "key"));

        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED, 5L, 30L, dueDate));
        assertMessage("GAD会议决议事项当前状态不允许完成：COMPLETED",
                () -> service.complete(1L, 100L, completeReq("按期完成"), "key"));

        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, 2L, 30L, dueDate));
        assertMessage("完成确认人不得为决议建立人",
                () -> service.complete(1L, 100L, completeReq("按期完成"), "key"));

        setOperator(3L);
        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS, 5L, 3L, dueDate));
        assertMessage("完成确认人不得为决议责任人",
                () -> service.complete(1L, 100L, completeReq("按期完成"), "key"));
        verifyNoInteractions(txService);

        setOperator(4L);
        MeetingResolution current = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                5L, 30L, dueDate.minusDays(2));
        when(resolutionMapper.selectById(100L)).thenReturn(current);

        service.complete(1L, 100L, completeReq(" 逾期后完成 "), "key");

        verify(companyScopeResolver).assertWritable(4L, 1L);
        verify(txService).complete(eq(current), eq("逾期后完成"), eq(operator), eq("key"), anyString());
    }

    @Test
    void complete_replaysIdempotentResultWithoutLoadingEntity() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);

        service.complete(1L, 100L, completeReq("按期完成"), "key");

        verifyNoInteractions(resolutionMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 标记逾期

    @Test
    void markOverdue_requiresDueDateInPastAndAllowedStatus() {
        MeetingResolution noDue = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, null);
        when(resolutionMapper.selectById(100L)).thenReturn(noDue);
        assertMessage("未设置要求完成日期，不能标记逾期",
                () -> service.markOverdue(1L, 100L, null, "key"));

        MeetingResolution dueToday = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, LocalDate.now());
        when(resolutionMapper.selectById(100L)).thenReturn(dueToday);
        assertMessage("要求完成日期未到期，不能标记逾期",
                () -> service.markOverdue(1L, 100L, null, "key"));

        MeetingResolution dueFuture = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, LocalDate.now().plusDays(1));
        when(resolutionMapper.selectById(100L)).thenReturn(dueFuture);
        assertMessage("要求完成日期未到期，不能标记逾期",
                () -> service.markOverdue(1L, 100L, null, "key"));

        MeetingResolution alreadyOverdue = resolutionEntity(100L, 1L,
                MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE, 5L, 30L, LocalDate.now().minusDays(1));
        when(resolutionMapper.selectById(100L)).thenReturn(alreadyOverdue);
        assertMessage("GAD会议决议事项当前状态不允许标记逾期：OVERDUE",
                () -> service.markOverdue(1L, 100L, null, "key"));
        verifyNoInteractions(txService);

        MeetingResolution expired = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                5L, 30L, LocalDate.now().minusDays(1));
        when(resolutionMapper.selectById(100L)).thenReturn(expired);

        service.markOverdue(1L, 100L, actionReq(" 超期未完成 "), "key");

        verify(txService).overdue(eq(expired), eq("超期未完成"), eq(operator), eq("key"), anyString());
    }

    @Test
    void markOverdue_allowsNullRequestAndReplaysIdempotentResult() {
        MeetingResolution expired = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, LocalDate.now().minusDays(3));
        when(resolutionMapper.selectById(100L)).thenReturn(expired);

        service.markOverdue(1L, 100L, null, "key");

        verify(txService).overdue(eq(expired), isNull(), eq(operator), eq("key"), anyString());

        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);
        service.markOverdue(1L, 100L, actionReq("超期"), "key");
        verify(txService).overdue(eq(expired), isNull(), eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_requiresReasonAndAllowedStatus() {
        assertMessage("取消原因不能为空", () -> service.cancel(1L, 100L, null, "key"));
        assertMessage("取消原因不能为空", () -> service.cancel(1L, 100L, actionReq("  "), "key"));

        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED, 5L, 30L, dueDate));
        assertMessage("GAD会议决议事项当前状态不允许取消：COMPLETED",
                () -> service.cancel(1L, 100L, actionReq("无需推进"), "key"));
        verifyNoInteractions(txService);

        MeetingResolution overdue = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                5L, 30L, dueDate.minusDays(1));
        when(resolutionMapper.selectById(100L)).thenReturn(overdue);
        MeetingResolutionActionRequest viaAlias = new MeetingResolutionActionRequest();
        viaAlias.setChangeReason(" 任务取消 ");

        service.cancel(1L, 100L, viaAlias, "key");

        verify(txService).cancel(eq(overdue), eq("任务取消"), eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsVoAndIsCompanyIsolated() {
        MeetingResolution current = resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                5L, 30L, dueDate);
        current.setMinutesId(20L);
        current.setCompletionNote(null);
        current.setProgressPercent(new BigDecimal("30.50"));
        when(resolutionMapper.selectById(100L)).thenReturn(current);

        MeetingResolutionVO vo = service.detail(1L, 100L);

        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-MRS000001", vo.getResolutionNo());
        assertEquals("10", vo.getMeetingId());
        assertEquals("20", vo.getMinutesId());
        assertEquals("成立项目小组", vo.getResolutionTitle());
        assertEquals("由张三负责推进", vo.getResolutionContent());
        assertEquals("30", vo.getResponsibleEmployeeId());
        assertEquals("40", vo.getResponsibleDeptId());
        assertEquals("2026-12-20", vo.getPlannedStartDate());
        assertEquals("2026-12-31", vo.getDueDate());
        assertEquals("NORMAL", vo.getPriority());
        assertEquals("IN_PROGRESS", vo.getStatus());
        assertEquals("30.50", vo.getProgressPercent());
        assertEquals("5", vo.getCreatedBy());
        assertEquals("2026-12-18 10:00:00", vo.getCreatedAt());
        assertNull(vo.getCompletedAt());
        assertNull(vo.getConfirmedBy());

        assertMessage("会议决议不存在或无权访问", () -> service.detail(2L, 100L));
        when(resolutionMapper.selectById(101L)).thenReturn(null);
        assertMessage("会议决议不存在或无权访问", () -> service.detail(1L, 101L));
    }

    @Test
    void tracking_returnsHistoryTimeDescAndIsCompanyIsolated() {
        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS, 5L, 30L, dueDate));
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 18, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 19, 15, 30);
        when(trackingMapper.selectList(any())).thenReturn(Arrays.asList(
                trackingEntity(302L, "60", "第二次跟踪", t2),
                trackingEntity(301L, "30.50", "第一次跟踪", t1)));

        List<MeetingResolutionTrackingVO> history = service.tracking(1L, 100L);

        assertEquals(2, history.size());
        MeetingResolutionTrackingVO first = history.get(0);
        assertEquals("302", first.getId());
        assertEquals("100", first.getResolutionId());
        assertEquals("60", first.getProgressPercent());
        assertEquals("第二次跟踪", first.getProgressNote());
        assertEquals("缺少预算", first.getIssueDescription());
        assertEquals("提交预算", first.getNextAction());
        assertEquals("2", first.getOperatorId());
        assertEquals("2026-12-19 15:30:00", first.getOperatedAt());
        assertEquals("2026-12-19 15:30:00", first.getCreatedAt());
        assertEquals("30.50", history.get(1).getProgressPercent());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingResolutionTracking>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(trackingMapper).selectList(wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().containsValue(100L));
        assertTrue(sqlSegment.contains("resolution_id"));
        assertTrue(sqlSegment.contains("ORDER BY"));

        when(resolutionMapper.selectById(100L)).thenReturn(
                resolutionEntity(100L, 2L, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS, 5L, 30L, dueDate));
        assertMessage("会议决议不存在或无权访问", () -> service.tracking(1L, 100L));

        when(resolutionMapper.selectById(101L)).thenReturn(
                resolutionEntity(101L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, 5L, 30L, dueDate));
        when(trackingMapper.selectList(any())).thenReturn(null);
        assertTrue(service.tracking(1L, 101L).isEmpty());
    }

    @Test
    void page_isolatesCompanyValidatesFiltersAndHandlesNullSource() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        assertMessage("缺少公司ID", () -> service.page(new MeetingResolutionQuery()));

        MeetingResolutionQuery badStatus = new MeetingResolutionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("done");
        assertMessage("决议状态不正确：DONE", () -> service.page(badStatus));

        MeetingResolutionQuery badPriority = new MeetingResolutionQuery();
        badPriority.setCompanyId(1L);
        badPriority.setPriority("critical");
        assertMessage("优先级不正确：CRITICAL", () -> service.page(badPriority));

        MeetingResolutionQuery badDept = new MeetingResolutionQuery();
        badDept.setCompanyId(1L);
        badDept.setResponsibleDeptId(0L);
        assertMessage("责任部门ID格式不正确", () -> service.page(badDept));

        MeetingResolutionQuery query = new MeetingResolutionQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setStatus("open");
        query.setPriority("normal");
        query.setResponsibleEmployeeId(30L);
        query.setResponsibleDeptId(40L);
        query.setKeyword(" 项目小组 ");
        Page<MeetingResolution> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(resolutionEntity(100L, 1L, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                5L, 30L, dueDate)));
        when(resolutionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals("100", result.getRecords().get(0).getId());
        assertEquals("GAD-MRS000001", result.getRecords().get(0).getResolutionNo());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingResolution>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(resolutionMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        List<Object> params = Arrays.asList(wrapperCaptor.getValue().getParamNameValuePairs().values().toArray());
        assertTrue(params.contains(1L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains("OPEN"));
        assertTrue(params.contains("NORMAL"));
        assertTrue(params.contains(30L));
        assertTrue(params.contains(40L));
        assertTrue(sqlSegment.contains("LIKE"));

        when(resolutionMapper.selectPage(any(Page.class), any())).thenReturn(null);
        MeetingResolutionQuery emptyQuery = new MeetingResolutionQuery();
        emptyQuery.setCompanyId(1L);
        var empty = service.page(emptyQuery);
        assertEquals(0, empty.getTotal());
        assertNotNull(empty.getRecords());
        assertTrue(empty.getRecords().isEmpty());
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable executable) {
        ServiceException ex = assertThrows(ServiceException.class, executable);
        assertEquals(expected, ex.getMessage());
    }
}
