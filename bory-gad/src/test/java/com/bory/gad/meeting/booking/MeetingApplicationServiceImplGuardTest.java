package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingApplicationRoom;
import com.bory.gad.meeting.booking.dto.MeetingApplicationActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationQuery;
import com.bory.gad.meeting.booking.dto.MeetingApplicationReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingApplicationServiceImpl;
import com.bory.gad.meeting.booking.service.impl.MeetingApplicationTxService;
import com.bory.gad.meeting.booking.vo.MeetingApplicationVO;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议申请编排守卫：发号与拒绝手工单号、枚举/时间/JSON/布局/需求时间范围校验、
 * 幂等重放、仅 DRAFT/RETURNED 可编辑、状态机与审核人发起人互斥、安排/取消默认原因、整单替换会议室需求。
 */
class MeetingApplicationServiceImplGuardTest extends MeetingBookingGuardTestBase {

    private MeetingApplicationTxService txService;

    private MeetingApplicationMapper applicationMapper;

    private MeetingApplicationRoomMapper applicationRoomMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingApplicationServiceImpl service;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 22, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 22, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingApplicationTxService.class);
        applicationMapper = mock(MeetingApplicationMapper.class);
        applicationRoomMapper = mock(MeetingApplicationRoomMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingApplicationServiceImpl(txService, applicationMapper, applicationRoomMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingApplicationUpsertRequest request() {
        MeetingApplicationUpsertRequest request = new MeetingApplicationUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingSubject("项目评审会");
        request.setMeetingType("PROJECT");
        request.setMeetingPurpose("评审方案");
        request.setAgenda("{\"items\":[\"方案\"]}");
        request.setExpectedAttendeeCount(12);
        request.setExpectedStartAt(start);
        request.setExpectedEndAt(end);
        MeetingApplicationRoomRequest room = new MeetingApplicationRoomRequest();
        room.setRoomId(5L);
        room.setRequiredCapacity(10);
        room.setRequiredLayout("U_SHAPE");
        room.setRequiredEquipment("[\"projector\"]");
        room.setRemark("需要投影");
        request.setRooms(List.of(room));
        return request;
    }

    private MeetingApplication application(long id, long companyId, long organizerId, String status) {
        MeetingApplication application = new MeetingApplication();
        application.setId(id);
        application.setCompanyId(companyId);
        application.setApplicationNo("GAD-MA000001");
        application.setMeetingSubject("项目评审会");
        application.setMeetingType("PROJECT");
        application.setMeetingMode("OFFLINE");
        application.setOrganizerId(organizerId);
        application.setExpectedStartAt(start);
        application.setExpectedEndAt(end);
        application.setStatus(status);
        return application;
    }

    private MeetingApplicationRoom applicationRoom(long id, long applicationId) {
        MeetingApplicationRoom room = new MeetingApplicationRoom();
        room.setId(id);
        room.setApplicationId(applicationId);
        room.setRoomId(5L);
        room.setLocationId(8L);
        room.setRequiredCapacity(10);
        room.setRequiredLayout("U_SHAPE");
        room.setRequiredEquipment("[\"projector\"]");
        room.setStartAt(start);
        room.setEndAt(end);
        return room;
    }

    // ------------------------------------------------------------ 新建

    @Test
    @SuppressWarnings("unchecked")
    void create_issuesNumberDefaultsModeAndNormalizesRooms() {
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_APPLICATION, null)).thenReturn("GAD-MA000001");
        when(txService.create(any(MeetingApplication.class), any(), any(), anyString(), anyString()))
                .thenReturn(66L);

        String result = service.create(request(), "key");

        assertEquals("66", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingApplication> entityCaptor = ArgumentCaptor.forClass(MeetingApplication.class);
        ArgumentCaptor<List<MeetingApplicationRoom>> roomsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(entityCaptor.capture(), roomsCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingApplication entity = entityCaptor.getValue();
        assertEquals(1L, entity.getCompanyId());
        assertEquals("GAD-MA000001", entity.getApplicationNo());
        assertEquals("项目评审会", entity.getMeetingSubject());
        assertEquals("PROJECT", entity.getMeetingType());
        assertEquals("OFFLINE", entity.getMeetingMode());
        assertEquals(2L, entity.getOrganizerId());
        assertEquals(12, entity.getExpectedAttendeeCount());
        assertEquals("{\"items\":[\"方案\"]}", entity.getAgenda());
        assertEquals("DRAFT", entity.getStatus());
        List<MeetingApplicationRoom> rooms = roomsCaptor.getValue();
        assertEquals(1, rooms.size());
        MeetingApplicationRoom room = rooms.get(0);
        assertEquals(5L, room.getRoomId());
        assertEquals(10, room.getRequiredCapacity());
        assertEquals("U_SHAPE", room.getRequiredLayout());
        assertEquals("[\"projector\"]", room.getRequiredEquipment());
        assertEquals(start, room.getStartAt());
        assertEquals(end, room.getEndAt());
        assertEquals("需要投影", room.getRemark());
    }

    @Test
    void create_rejectsManualNumberAndNonPositiveAttendeeCount() {
        MeetingApplicationUpsertRequest manual = request();
        manual.setApplicationNo("GAD-MA999999");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(manual, "key"))
                .getMessage().contains("申请单号由系统自动生成，不允许手工指定"));

        MeetingApplicationUpsertRequest badCount = request();
        badCount.setExpectedAttendeeCount(0);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badCount, "key"))
                .getMessage().contains("预计参会人数必须大于 0"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_validatesEnumsTimesJsonLayoutAndRoomRange() {
        MeetingApplicationUpsertRequest badType = request();
        badType.setMeetingType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "key"))
                .getMessage().contains("会议类型不正确：BAD"));

        MeetingApplicationUpsertRequest badMode = request();
        badMode.setMeetingMode("PHONE");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badMode, "key"))
                .getMessage().contains("会议方式不正确：PHONE"));

        MeetingApplicationUpsertRequest badAgenda = request();
        badAgenda.setAgenda("{oops");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badAgenda, "key"))
                .getMessage().contains("会议议程必须是合法的 JSON"));

        MeetingApplicationUpsertRequest badEquipment = request();
        badEquipment.getRooms().get(0).setRequiredEquipment("{oops");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badEquipment, "key"))
                .getMessage().contains("所需设备必须是合法的 JSON"));

        MeetingApplicationUpsertRequest badLayout = request();
        badLayout.getRooms().get(0).setRequiredLayout("CIRCLE");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badLayout, "key"))
                .getMessage().contains("期望布局不正确：CIRCLE"));

        MeetingApplicationUpsertRequest reversed = request();
        reversed.setExpectedStartAt(end);
        reversed.setExpectedEndAt(start);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "key"))
                .getMessage().contains("预计开始时间必须早于预计结束时间"));

        MeetingApplicationUpsertRequest badRoomTime = request();
        badRoomTime.getRooms().get(0).setStartAt(start.plusHours(1));
        badRoomTime.getRooms().get(0).setEndAt(end.plusHours(1));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badRoomTime, "key"))
                .getMessage().contains("会议室需求时间必须在会议预计时间范围内"));

        MeetingApplicationUpsertRequest badRoomRange = request();
        badRoomRange.getRooms().get(0).setStartAt(start);
        badRoomRange.getRooms().get(0).setEndAt(start);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badRoomRange, "key"))
                .getMessage().contains("会议室需求开始时间必须早于结束时间"));

        MeetingApplicationUpsertRequest missingSubject = request();
        missingSubject.setMeetingSubject(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(missingSubject, "key"))
                .getMessage().contains("会议主题不能为空"));
    }

    @Test
    void create_replaysIdempotentResultAndRejectsBlankNumber() {
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(eq(MeetingBookingConstants.BIZ_APPLICATION), eq("key"), anyString()))
                .thenReturn(99L);
        assertEquals("99", service.create(request(), "key"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());

        when(idempotencyGuard.findReplayResult(eq(MeetingBookingConstants.BIZ_APPLICATION), eq("key"), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_APPLICATION, null)).thenReturn(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "key"))
                .getMessage().contains("会议申请编号生成失败"));
    }

    // ------------------------------------------------------------ 编辑

    @Test
    @SuppressWarnings("unchecked")
    void update_onlyDraftOrReturnedAndReplacesRooms() {
        MeetingApplication returned = application(66L, 1L, 2L, "RETURNED");
        when(applicationMapper.selectById(66L)).thenReturn(returned);

        MeetingApplicationUpsertRequest request = request();
        request.setRooms(null);
        service.update(66L, request, "key");

        ArgumentCaptor<List<MeetingApplicationRoom>> roomsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(returned), any(MeetingApplication.class), roomsCaptor.capture(),
                eq(operator), eq("key"), anyString());
        assertTrue(roomsCaptor.getValue().isEmpty());

        MeetingApplication approved = application(67L, 1L, 2L, "APPROVED");
        when(applicationMapper.selectById(67L)).thenReturn(approved);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(67L, request(), "key"))
                .getMessage().contains("会议申请当前状态不允许编辑：APPROVED"));
    }

    @Test
    void update_rejectsManualNumberAndCrossCompany() {
        MeetingApplicationUpsertRequest manual = request();
        manual.setApplicationNo("GAD-MA1");
        assertTrue(assertThrows(ServiceException.class, () -> service.update(66L, manual, "key"))
                .getMessage().contains("申请单号由系统自动生成，不允许手工指定"));

        MeetingApplication other = application(66L, 2L, 2L, "DRAFT");
        when(applicationMapper.selectById(66L)).thenReturn(other);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(66L, request(), "key"))
                .getMessage().contains("会议申请不存在或无权访问"));
    }

    // ------------------------------------------------------------ 提交 / 审核

    @Test
    void submit_allowsDraftOrReturnedOnly() {
        MeetingApplication returned = application(66L, 1L, 2L, "RETURNED");
        when(applicationMapper.selectById(66L)).thenReturn(returned);
        service.submit(1L, 66L, "key");
        verify(txService).submit(eq(returned), eq(operator), eq("key"), anyString());

        MeetingApplication submitted = application(67L, 1L, 2L, "SUBMITTED");
        when(applicationMapper.selectById(67L)).thenReturn(submitted);
        assertTrue(assertThrows(ServiceException.class, () -> service.submit(1L, 67L, "key"))
                .getMessage().contains("会议申请当前状态不允许提交：SUBMITTED"));
    }

    @Test
    void review_enforcesReviewerNotOrganizerAndValidResult() {
        MeetingApplication submitted = application(66L, 1L, 2L, "SUBMITTED");
        when(applicationMapper.selectById(66L)).thenReturn(submitted);
        MeetingApplicationReviewRequest review = new MeetingApplicationReviewRequest();
        review.setReviewResult("APPROVED");
        review.setReviewComment("同意");
        review.setAttachmentRelationId(52L);

        assertTrue(assertThrows(ServiceException.class, () -> service.review(1L, 66L, review, "key"))
                .getMessage().contains("审核人不得为会议申请发起人"));
        verify(txService, never()).review(any(), anyString(), any(), any(), any(), anyString(), anyString());

        setOperator(3L);
        MeetingApplicationReviewRequest invalid = new MeetingApplicationReviewRequest();
        invalid.setReviewResult("OK");
        assertTrue(assertThrows(ServiceException.class, () -> service.review(1L, 66L, invalid, "key"))
                .getMessage().contains("审核结果不正确：OK"));

        MeetingApplication draft = application(67L, 1L, 2L, "DRAFT");
        when(applicationMapper.selectById(67L)).thenReturn(draft);
        assertTrue(assertThrows(ServiceException.class, () -> service.review(1L, 67L, review, "key"))
                .getMessage().contains("会议申请当前状态不允许审核：DRAFT"));

        service.review(1L, 66L, review, "key");
        verify(txService).review(eq(submitted), eq("APPROVED"), eq("同意"), eq(52L), eq(operator),
                eq("key"), anyString());
    }

    // ------------------------------------------------------------ 安排 / 取消

    @Test
    void arrange_requiresApprovedAndDefaultsReason() {
        MeetingApplication approved = application(66L, 1L, 2L, "APPROVED");
        when(applicationMapper.selectById(66L)).thenReturn(approved);

        service.arrange(1L, 66L, null, "key");
        verify(txService).arrange(eq(approved), eq("会议申请已安排"), eq(operator), eq("key"), anyString());

        MeetingApplicationActionRequest request = new MeetingApplicationActionRequest();
        request.setChangeReason("已排定一号会议室");
        service.arrange(1L, 66L, request, "key");
        verify(txService).arrange(eq(approved), eq("已排定一号会议室"), eq(operator), eq("key"), anyString());

        MeetingApplication submitted = application(67L, 1L, 2L, "SUBMITTED");
        when(applicationMapper.selectById(67L)).thenReturn(submitted);
        assertTrue(assertThrows(ServiceException.class, () -> service.arrange(1L, 67L, null, "key"))
                .getMessage().contains("会议申请当前状态不允许安排：SUBMITTED"));
    }

    @Test
    void cancel_allowsThreeStatusesAndRejectsReturned() {
        MeetingApplication approved = application(66L, 1L, 2L, "APPROVED");
        when(applicationMapper.selectById(66L)).thenReturn(approved);
        service.cancel(1L, 66L, null, "key");
        verify(txService).cancel(eq(approved), eq("取消会议申请"), eq(operator), eq("key"), anyString());

        MeetingApplicationActionRequest request = new MeetingApplicationActionRequest();
        request.setReason("计划有变");
        service.cancel(1L, 66L, request, "key");
        verify(txService).cancel(eq(approved), eq("计划有变"), eq(operator), eq("key"), anyString());

        MeetingApplication returned = application(67L, 1L, 2L, "RETURNED");
        when(applicationMapper.selectById(67L)).thenReturn(returned);
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 67L, null, "key"))
                .getMessage().contains("会议申请当前状态不允许取消：RETURNED"));
    }

    @Test
    void cancel_rejectsInvalidRequestReasonTooLong() {
        MeetingApplication draft = application(66L, 1L, 2L, "DRAFT");
        when(applicationMapper.selectById(66L)).thenReturn(draft);
        MeetingApplicationActionRequest request = new MeetingApplicationActionRequest();
        request.setReason("x".repeat(1001));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 66L, request, "key"))
                .getMessage().contains("取消原因超长，最多 1000 字符"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsRoomsAndRejectsCrossCompany() {
        MeetingApplication application = application(66L, 1L, 2L, "APPROVED");
        when(applicationMapper.selectById(66L)).thenReturn(application);
        when(applicationRoomMapper.selectList(any())).thenReturn(List.of(applicationRoom(77L, 66L)));

        MeetingApplicationVO vo = service.detail(1L, 66L);

        assertEquals("66", vo.getId());
        assertEquals("GAD-MA000001", vo.getApplicationNo());
        assertEquals("APPROVED", vo.getStatus());
        assertEquals("2026-12-22 09:00:00", vo.getExpectedStartAt());
        assertNotNull(vo.getRooms());
        assertEquals(1, vo.getRooms().size());
        assertEquals("5", vo.getRooms().get(0).getRoomId());
        assertEquals("U_SHAPE", vo.getRooms().get(0).getRequiredLayout());

        MeetingApplication other = application(67L, 2L, 2L, "APPROVED");
        when(applicationMapper.selectById(67L)).thenReturn(other);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, 67L))
                .getMessage().contains("会议申请不存在或无权访问"));
        assertNull(vo.getReviewResult());
    }

    @Test
    void page_mapsRecordsAndRejectsBlankCompanyOrBadFilters() {
        MeetingApplicationQuery query = new MeetingApplicationQuery();
        query.setCompanyId(1L);
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<MeetingApplication>(1, 10, 1);
        page.setRecords(List.of(application(66L, 1L, 2L, "DRAFT")));
        when(applicationMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("66", result.getRecords().get(0).getId());

        MeetingApplicationQuery noCompany = new MeetingApplicationQuery();
        assertTrue(assertThrows(ServiceException.class, () -> service.page(noCompany))
                .getMessage().contains("缺少公司ID"));

        MeetingApplicationQuery badStatus = new MeetingApplicationQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badStatus))
                .getMessage().contains("申请状态不正确：BAD"));

        when(applicationMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertEquals(0, empty.getTotal());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }
}
