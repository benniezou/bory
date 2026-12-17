package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingInfoActionRequest;
import com.bory.gad.meeting.core.dto.MeetingInfoUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.impl.MeetingInfoServiceImpl;
import com.bory.gad.meeting.core.service.impl.MeetingInfoTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 正式会议主档编排守卫：拒绝手工编号、编号发号 GAD_MEETING、枚举/时间/议程 JSON 校验、
 * 来源安排（存在/同公司/CONFIRMED/回填一致性）与来源申请/预约同公司校验、
 * 状态机编辑/就绪/延期/改期/取消白名单、必填原因、data_version 乐观锁 409 与幂等重放。
 */
class MeetingInfoServiceImplGuardTest extends MeetingCoreGuardTestBase {

    private MeetingInfoTxService txService;

    private MeetingInfoMapper meetingInfoMapper;

    private MeetingApplicationMapper applicationMapper;

    private MeetingBookingMapper bookingMapper;

    private MeetingArrangementMapper arrangementMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingInfoServiceImpl service;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingInfoTxService.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        applicationMapper = mock(MeetingApplicationMapper.class);
        bookingMapper = mock(MeetingBookingMapper.class);
        arrangementMapper = mock(MeetingArrangementMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingInfoServiceImpl(txService, meetingInfoMapper, applicationMapper, bookingMapper,
                arrangementMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingInfoUpsertRequest request() {
        MeetingInfoUpsertRequest request = new MeetingInfoUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingSubject("2026年Q4经营分析会");
        request.setMeetingType("management");
        request.setMeetingMode("hybrid");
        request.setOrganizerId(3L);
        request.setOrganizerDeptId(4L);
        request.setPlannedStartAt(start);
        request.setPlannedEndAt(end);
        request.setOnlinePlatform(" 腾讯会议 ");
        request.setAgenda("[{\"item\":\"经营回顾\"}]");
        request.setAttendeeCount(20);
        request.setRemark(" 讨论Q4目标 ");
        return request;
    }

    private MeetingInfo meeting(long companyId, String status, int dataVersion) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setMeetingSubject("旧主题");
        meeting.setMeetingType("DAILY");
        meeting.setMeetingMode("OFFLINE");
        meeting.setOrganizerId(3L);
        meeting.setPlannedStartAt(start);
        meeting.setPlannedEndAt(end);
        meeting.setStatus(status);
        meeting.setDataVersion(dataVersion);
        return meeting;
    }

    private MeetingArrangement arrangement(long companyId, String confirmStatus, Long applicationId, Long bookingId) {
        MeetingArrangement arrangement = new MeetingArrangement();
        arrangement.setId(50L);
        arrangement.setCompanyId(companyId);
        arrangement.setArrangementNo("GAD-MAR000001");
        arrangement.setConfirmStatus(confirmStatus);
        arrangement.setApplicationId(applicationId);
        arrangement.setBookingId(bookingId);
        return arrangement;
    }

    private MeetingApplication application(long companyId) {
        MeetingApplication application = new MeetingApplication();
        application.setId(30L);
        application.setCompanyId(companyId);
        application.setApplicationNo("GAD-MA000001");
        return application;
    }

    private MeetingBooking booking(long companyId) {
        MeetingBooking booking = new MeetingBooking();
        booking.setId(40L);
        booking.setCompanyId(companyId);
        booking.setBookingNo("GAD-MB000001");
        return booking;
    }

    private MeetingInfoActionRequest action(Integer dataVersion, String reason) {
        MeetingInfoActionRequest request = new MeetingInfoActionRequest();
        request.setDataVersion(dataVersion);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_issuesNumberAndDelegatesWithNormalizedFields() {
        when(numberGenerator.next(MeetingCoreConstants.NUMBER_MEETING, null)).thenReturn("GAD-MT000001");
        when(txService.create(any(MeetingInfo.class), any(), anyString(), anyString())).thenReturn(10L);

        String result = service.create(request(), "key");

        assertEquals("10", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingInfo> captor = ArgumentCaptor.forClass(MeetingInfo.class);
        verify(txService).create(captor.capture(), eq(operator), eq("key"), anyString());
        MeetingInfo entity = captor.getValue();
        assertEquals(1L, entity.getCompanyId());
        assertEquals("GAD-MT000001", entity.getMeetingNo());
        assertEquals("2026年Q4经营分析会", entity.getMeetingSubject());
        assertEquals("MANAGEMENT", entity.getMeetingType());
        assertEquals("HYBRID", entity.getMeetingMode());
        assertEquals(3L, entity.getOrganizerId());
        assertEquals(4L, entity.getOrganizerDeptId());
        assertEquals(start, entity.getPlannedStartAt());
        assertEquals(end, entity.getPlannedEndAt());
        assertEquals("腾讯会议", entity.getOnlinePlatform());
        assertEquals("[{\"item\":\"经营回顾\"}]", entity.getAgenda());
        assertEquals(20, entity.getAttendeeCount());
        assertEquals("讨论Q4目标", entity.getRemark());
        assertNull(entity.getArrangementId());
    }

    @Test
    void create_rejectsManualMeetingNo() {
        MeetingInfoUpsertRequest request = request();
        request.setMeetingNo("GAD-MT999999");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "key"));

        assertEquals("会议编号由系统自动生成，不允许手工指定", ex.getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_validatesEnumTimeRangeAndAgendaJson() {
        MeetingInfoUpsertRequest badType = request();
        badType.setMeetingType("INVALID");
        assertEquals("会议类型不正确：INVALID",
                assertThrows(ServiceException.class, () -> service.create(badType, "key")).getMessage());

        MeetingInfoUpsertRequest badTime = request();
        badTime.setPlannedEndAt(start);
        assertEquals("计划开始时间必须早于计划结束时间",
                assertThrows(ServiceException.class, () -> service.create(badTime, "key")).getMessage());

        MeetingInfoUpsertRequest badAgenda = request();
        badAgenda.setAgenda("{not-json");
        assertEquals("会议议程必须是合法的 JSON",
                assertThrows(ServiceException.class, () -> service.create(badAgenda, "key")).getMessage());

        MeetingInfoUpsertRequest missingSubject = request();
        missingSubject.setMeetingSubject("  ");
        assertEquals("会议主题不能为空",
                assertThrows(ServiceException.class, () -> service.create(missingSubject, "key")).getMessage());
    }

    @Test
    void create_confirmedArrangementBackfillsApplicationAndBooking() {
        when(arrangementMapper.selectById(50L)).thenReturn(arrangement(1L, "CONFIRMED", 30L, 40L));
        when(applicationMapper.selectById(30L)).thenReturn(application(1L));
        when(bookingMapper.selectById(40L)).thenReturn(booking(1L));
        when(numberGenerator.next(MeetingCoreConstants.NUMBER_MEETING, null)).thenReturn("GAD-MT000002");
        when(txService.create(any(MeetingInfo.class), any(), anyString(), anyString())).thenReturn(11L);
        MeetingInfoUpsertRequest request = request();
        request.setArrangementId(50L);

        assertEquals("11", service.create(request, "key"));

        ArgumentCaptor<MeetingInfo> captor = ArgumentCaptor.forClass(MeetingInfo.class);
        verify(txService).create(captor.capture(), eq(operator), eq("key"), anyString());
        assertEquals(30L, captor.getValue().getApplicationId());
        assertEquals(40L, captor.getValue().getBookingId());
        assertEquals(50L, captor.getValue().getArrangementId());
    }

    @Test
    void create_rejectsInvalidArrangementSources() {
        MeetingInfoUpsertRequest request = request();
        request.setArrangementId(50L);

        when(arrangementMapper.selectById(50L)).thenReturn(null);
        assertEquals("来源会议安排不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(arrangementMapper.selectById(50L)).thenReturn(arrangement(2L, "CONFIRMED", 30L, 40L));
        assertEquals("来源会议安排不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(arrangementMapper.selectById(50L)).thenReturn(arrangement(1L, "PENDING", 30L, 40L));
        assertEquals("来源会议安排未确认，不能创建正式会议",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(arrangementMapper.selectById(50L)).thenReturn(arrangement(1L, "CONFIRMED", 30L, 40L));
        MeetingInfoUpsertRequest mismatch = request();
        mismatch.setArrangementId(50L);
        mismatch.setApplicationId(31L);
        assertEquals("来源会议申请与来源会议安排不一致",
                assertThrows(ServiceException.class, () -> service.create(mismatch, "key")).getMessage());
    }

    @Test
    void create_rejectsCrossCompanyApplicationOrBooking() {
        MeetingInfoUpsertRequest appRequest = request();
        appRequest.setApplicationId(30L);
        when(applicationMapper.selectById(30L)).thenReturn(application(2L));
        assertEquals("来源会议申请不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(appRequest, "key")).getMessage());

        MeetingInfoUpsertRequest bookingRequest = request();
        bookingRequest.setBookingId(40L);
        when(bookingMapper.selectById(40L)).thenReturn(booking(2L));
        assertEquals("来源会议预约不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(bookingRequest, "key")).getMessage());
    }

    @Test
    void create_replaysIdempotentResultWithoutIssuingNumber() {
        when(idempotencyGuard.findReplayResult(eq(MeetingCoreConstants.BIZ_MEETING), eq("key"), anyString()))
                .thenReturn(88L);

        assertEquals("88", service.create(request(), "key"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_delegatesWhenEditableAndVersionMatches() {
        MeetingInfo current = meeting(1L, "PLANNED", 1);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        MeetingInfoUpsertRequest request = request();
        request.setMeetingSubject("调整后的主题");
        request.setDataVersion(1);

        service.update(10L, request, "key");

        ArgumentCaptor<MeetingInfo> patchCaptor = ArgumentCaptor.forClass(MeetingInfo.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(1), eq(operator), eq("key"), anyString());
        assertEquals("调整后的主题", patchCaptor.getValue().getMeetingSubject());
        assertEquals("MANAGEMENT", patchCaptor.getValue().getMeetingType());
    }

    @Test
    void update_rejectsNonEditableStatusAndStaleVersion() {
        MeetingInfoUpsertRequest request = request();
        request.setDataVersion(1);

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "CANCELLED", 1));
        assertEquals("正式会议当前状态不允许编辑：CANCELLED",
                assertThrows(ServiceException.class, () -> service.update(10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "POSTPONED", 2));
        ServiceException stale = assertThrows(ServiceException.class, () -> service.update(10L, request, "key"));
        assertEquals("正式会议已被他人修改，请刷新后重试", stale.getMessage());
        assertEquals(409, stale.getCode().intValue());
    }

    @Test
    void update_rejectsMissingVersionAndChangedSourceLink() {
        MeetingInfoUpsertRequest noVersion = request();
        ServiceException missing = assertThrows(ServiceException.class, () -> service.update(10L, noVersion, "key"));
        assertEquals(409, missing.getCode().intValue());

        MeetingInfo current = meeting(1L, "PLANNED", 1);
        current.setApplicationId(30L);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        MeetingInfoUpsertRequest changedSource = request();
        changedSource.setDataVersion(1);
        changedSource.setApplicationId(31L);
        assertEquals("来源会议申请创建后不允许修改",
                assertThrows(ServiceException.class, () -> service.update(10L, changedSource, "key")).getMessage());
        verify(txService, never()).update(any(), any(), anyInt(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void markReady_onlyFromPlannedAndUsesDefaultReason() {
        MeetingInfo current = meeting(1L, "PLANNED", 1);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);

        service.markReady(1L, 10L, action(1, null), "key");

        verify(txService).markReady(eq(current), eq(1), eq(MeetingCoreConstants.DEFAULT_READY_REASON),
                eq(operator), eq("key"), anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "READY", 2));
        assertEquals("正式会议当前状态不允许标记就绪：READY",
                assertThrows(ServiceException.class, () -> service.markReady(1L, 10L, action(2, null), "key"))
                        .getMessage());

        ServiceException noVersion = assertThrows(ServiceException.class,
                () -> service.markReady(1L, 10L, action(null, null), "key"));
        assertEquals(409, noVersion.getCode().intValue());
    }

    @Test
    void postpone_requiresReasonAndWhitelistStatus() {
        MeetingInfo current = meeting(1L, "READY", 2);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);

        MeetingInfoActionRequest blank = new MeetingInfoActionRequest();
        blank.setDataVersion(2);
        assertEquals("延期原因不能为空",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, blank, "key")).getMessage());

        service.postpone(1L, 10L, action(2, " 主讲人出差 "), "key");
        verify(txService).postpone(eq(current), eq(2), eq("主讲人出差"), eq(operator), eq("key"), anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "POSTPONED", 3));
        assertEquals("正式会议当前状态不允许延期：POSTPONED",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, action(3, "再次延期"), "key"))
                        .getMessage());
    }

    @Test
    void reschedule_requiresNewTimesAndOnlyFromPostponed() {
        MeetingInfo current = meeting(1L, "POSTPONED", 3);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        LocalDateTime newStart = LocalDateTime.of(2026, 12, 22, 14, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 12, 22, 16, 0);
        MeetingInfoActionRequest request = new MeetingInfoActionRequest();
        request.setDataVersion(3);
        request.setPlannedStartAt(newStart);
        request.setPlannedEndAt(newEnd);

        service.reschedule(1L, 10L, request, "key");
        verify(txService).reschedule(eq(current), eq(3), eq(newStart), eq(newEnd),
                eq(MeetingCoreConstants.DEFAULT_RESCHEDULE_REASON), eq(operator), eq("key"), anyString());

        MeetingInfoActionRequest noTimes = action(3, null);
        assertEquals("改期计划开始时间不能为空",
                assertThrows(ServiceException.class, () -> service.reschedule(1L, 10L, noTimes, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED", 1));
        assertEquals("正式会议当前状态不允许改期：PLANNED",
                assertThrows(ServiceException.class, () -> service.reschedule(1L, 10L, request, "key")).getMessage());
    }

    @Test
    void cancel_requiresReasonAndWhitelistStatus() {
        MeetingInfo current = meeting(1L, "READY", 2);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);

        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, action(2, "  "), "key")).getMessage());

        service.cancel(1L, 10L, action(2, "会务冲突"), "key");
        verify(txService).cancel(eq(current), eq(2), eq("会务冲突"), eq(operator), eq("key"), anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "CANCELLED", 3));
        assertEquals("正式会议当前状态不允许取消：CANCELLED",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 10L, action(3, "再次取消"), "key"))
                        .getMessage());
    }

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED", 1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 10L));
        assertEquals("正式会议不存在或无权访问", ex.getMessage());
        assertTrue(ex.getMessage().contains("无权访问"));
    }
}
