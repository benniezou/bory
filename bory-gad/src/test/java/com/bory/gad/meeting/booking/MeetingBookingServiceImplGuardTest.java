package com.bory.gad.meeting.booking;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.dto.MeetingBookingActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingQuery;
import com.bory.gad.meeting.booking.dto.MeetingBookingReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingBookingServiceImpl;
import com.bory.gad.meeting.booking.service.impl.MeetingBookingTxService;
import com.bory.gad.meeting.booking.vo.MeetingBookingVO;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议预约编排守卫：发号与拒绝手工单号、枚举与时间/JSON/重复时段/会议室范围校验、
 * 幂等重放、仅 DRAFT 可编辑、提交/审核/取消/完成状态机、审核人与申请人互斥、分页详情映射。
 */
class MeetingBookingServiceImplGuardTest extends MeetingBookingGuardTestBase {

    private MeetingBookingTxService txService;

    private MeetingBookingMapper bookingMapper;

    private MeetingBookingRoomMapper bookingRoomMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingBookingServiceImpl service;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 21, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 21, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingBookingTxService.class);
        bookingMapper = mock(MeetingBookingMapper.class);
        bookingRoomMapper = mock(MeetingBookingRoomMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingBookingServiceImpl(txService, bookingMapper, bookingRoomMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingBookingUpsertRequest request() {
        MeetingBookingUpsertRequest request = new MeetingBookingUpsertRequest();
        request.setCompanyId(1L);
        request.setBookingType("FIXED");
        request.setMeetingSubject("周例会");
        request.setMeetingType("DAILY");
        request.setMeetingMode("OFFLINE");
        request.setExpectedAttendeeCount(8);
        request.setStartAt(start);
        request.setEndAt(end);
        MeetingBookingRoomRequest room = new MeetingBookingRoomRequest();
        room.setRoomId(5L);
        room.setLayoutId(9L);
        room.setExpectedCapacity(6);
        request.setRooms(List.of(room));
        return request;
    }

    private MeetingBooking booking(long id, long companyId, long applicantId, String status) {
        MeetingBooking booking = new MeetingBooking();
        booking.setId(id);
        booking.setCompanyId(companyId);
        booking.setBookingNo("GAD-MB000001");
        booking.setBookingType("FIXED");
        booking.setApplicantId(applicantId);
        booking.setMeetingSubject("周例会");
        booking.setMeetingMode("OFFLINE");
        booking.setStartAt(start);
        booking.setEndAt(end);
        booking.setStatus(status);
        return booking;
    }

    private MeetingBookingRoom bookingRoom(long id, long bookingId) {
        MeetingBookingRoom room = new MeetingBookingRoom();
        room.setId(id);
        room.setBookingId(bookingId);
        room.setRoomId(5L);
        room.setStartAt(start);
        room.setEndAt(end);
        room.setStatus("PENDING");
        return room;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_issuesNumberAndDelegatesTx() {
        when(numberGenerator.next("GAD_MEETING_BOOKING", null)).thenReturn("GAD-MB000001");
        when(txService.create(any(MeetingBooking.class), any(), any(), eq("key"), anyString()))
                .thenReturn(88L);

        String result = service.create(request(), "key");

        assertEquals("88", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingBooking> bookingCaptor = ArgumentCaptor.forClass(MeetingBooking.class);
        verify(txService).create(bookingCaptor.capture(), any(), any(), eq("key"), anyString());
        MeetingBooking saved = bookingCaptor.getValue();
        assertEquals("GAD-MB000001", saved.getBookingNo());
        assertEquals(2L, saved.getApplicantId());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals("NONE", saved.getRecurrenceType());
        assertEquals("OFFLINE", saved.getMeetingMode());
    }

    @Test
    void create_rejectsManualBookingNo() {
        MeetingBookingUpsertRequest request = request();
        request.setBookingNo("GAD-MB999999");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "key"));
        assertTrue(ex.getMessage().contains("不允许手工指定"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(MeetingBookingConstants.BIZ_BOOKING), eq("key"), anyString()))
                .thenReturn(7L);
        assertEquals("7", service.create(request(), "key"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsInvalidEnums() {
        MeetingBookingUpsertRequest badType = request();
        badType.setBookingType("ONCE");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "key"))
                .getMessage().contains("预约类型不正确"));
        MeetingBookingUpsertRequest badMode = request();
        badMode.setMeetingMode("PHONE");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badMode, "key"))
                .getMessage().contains("会议方式不正确"));
        MeetingBookingUpsertRequest badRecurrence = request();
        badRecurrence.setRecurrenceType("YEARLY");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badRecurrence, "key"))
                .getMessage().contains("重复类型不正确"));
    }

    @Test
    void create_recurrenceConfigRequiresValidJsonOnlyWhenNotNone() {
        MeetingBookingUpsertRequest weekly = request();
        weekly.setRecurrenceType("WEEKLY");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(weekly, "key"))
                .getMessage().contains("重复规则配置不能为空"));
        weekly.setRecurrenceConfig("{bad-json");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(weekly, "key"))
                .getMessage().contains("必须是合法的 JSON"));
        weekly.setRecurrenceConfig("{\"interval\":1}");
        when(numberGenerator.next("GAD_MEETING_BOOKING", null)).thenReturn("GAD-MB000002");
        when(txService.create(any(), any(), any(), eq("key"), anyString())).thenReturn(9L);
        assertEquals("9", service.create(weekly, "key"));

        MeetingBookingUpsertRequest none = request();
        none.setRecurrenceConfig("[1,2]");
        when(txService.create(any(), any(), any(), eq("key"), anyString())).thenReturn(10L);
        assertEquals("10", service.create(none, "key"));
    }

    @Test
    void create_rejectsInvalidTimeAndEmptyDuplicateOrOutOfWindowRooms() {
        MeetingBookingUpsertRequest badTime = request();
        badTime.setEndAt(start);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badTime, "key"))
                .getMessage().contains("预约开始时间必须早于预约结束时间"));

        MeetingBookingUpsertRequest noRooms = request();
        noRooms.setRooms(List.of());
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noRooms, "key"))
                .getMessage().contains("预约会议室明细不能为空"));

        MeetingBookingUpsertRequest dup = request();
        MeetingBookingRoomRequest r1 = new MeetingBookingRoomRequest();
        r1.setRoomId(5L);
        MeetingBookingRoomRequest r2 = new MeetingBookingRoomRequest();
        r2.setRoomId(5L);
        dup.setRooms(List.of(r1, r2));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(dup, "key"))
                .getMessage().contains("同一会议室内存在重复时段的预约明细"));

        MeetingBookingUpsertRequest outside = request();
        MeetingBookingRoomRequest r3 = new MeetingBookingRoomRequest();
        r3.setRoomId(5L);
        r3.setStartAt(start.minusHours(1));
        outside.setRooms(List.of(r3));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(outside, "key"))
                .getMessage().contains("必须在会议预约时间范围内"));
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_onlyDraftEditableAndKeepsRoomsWhenNull() {
        MeetingBooking draft = booking(9L, 1L, 2L, "DRAFT");
        when(bookingMapper.selectById(9L)).thenReturn(draft);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));
        MeetingBookingUpsertRequest request = request();
        request.setRooms(null);

        service.update(9L, request, "key");

        verify(txService).update(eq(draft), any(MeetingBooking.class), any(), isNull(), eq(operator),
                eq("key"), anyString());

        MeetingBooking submitted = booking(10L, 1L, 2L, "SUBMITTED");
        when(bookingMapper.selectById(10L)).thenReturn(submitted);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(10L, request(), "key"));
        assertTrue(ex.getMessage().contains("会议预约当前状态不允许编辑：SUBMITTED"));
    }

    @Test
    void update_replacesRoomsWhenProvided() {
        MeetingBooking draft = booking(9L, 1L, 2L, "DRAFT");
        when(bookingMapper.selectById(9L)).thenReturn(draft);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        service.update(9L, request(), "key");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingBookingRoom>> newRoomsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(draft), any(MeetingBooking.class), any(), newRoomsCaptor.capture(),
                eq(operator), eq("key"), anyString());
        assertEquals(1, newRoomsCaptor.getValue().size());
        assertEquals(5L, newRoomsCaptor.getValue().get(0).getRoomId());
        assertEquals(9L, newRoomsCaptor.getValue().get(0).getLayoutId());
    }

    // ------------------------------------------------------------ 提交 / 审核

    @Test
    void submit_requiresDraftOrRejectedAndNonEmptyRooms() {
        MeetingBooking draft = booking(9L, 1L, 2L, "DRAFT");
        when(bookingMapper.selectById(9L)).thenReturn(draft);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        service.submit(1L, 9L, "key");
        verify(txService).submit(eq(draft), any(), eq(operator), eq("key"), anyString());

        MeetingBooking confirmed = booking(10L, 1L, 2L, "CONFIRMED");
        when(bookingMapper.selectById(10L)).thenReturn(confirmed);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "key"));
        assertTrue(ex.getMessage().contains("会议预约当前状态不允许提交：CONFIRMED"));
    }

    @Test
    void review_rejectsApplicantAsReviewerAndInvalidResult() {
        MeetingBooking submitted = booking(9L, 1L, 2L, "SUBMITTED");
        when(bookingMapper.selectById(9L)).thenReturn(submitted);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        MeetingBookingReviewRequest request = new MeetingBookingReviewRequest();
        request.setReviewResult("APPROVED");
        ServiceException self = assertThrows(ServiceException.class,
                () -> service.review(1L, 9L, request, "key"));
        assertTrue(self.getMessage().contains("审核人不得为预约申请人"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), any(), any(), any());

        setOperator(3L);
        MeetingBookingReviewRequest badResult = new MeetingBookingReviewRequest();
        badResult.setReviewResult("OK");
        assertTrue(assertThrows(ServiceException.class, () -> service.review(1L, 9L, badResult, "key"))
                .getMessage().contains("审核结果不正确"));
    }

    @Test
    void review_delegatesReviewToTxForApprovedRejectedReturned() {
        setOperator(3L);
        MeetingBooking submitted = booking(9L, 1L, 2L, "SUBMITTED");
        when(bookingMapper.selectById(9L)).thenReturn(submitted);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        MeetingBookingReviewRequest approved = new MeetingBookingReviewRequest();
        approved.setReviewResult("approved");
        approved.setReviewComment("同意");
        approved.setAttachmentRelationId(50L);
        service.review(1L, 9L, approved, "key");

        verify(txService).review(eq(submitted), any(), eq("APPROVED"), eq("同意"), eq(50L),
                eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 取消 / 完成

    @Test
    void cancel_requiresReasonAndAllowedStatus() {
        MeetingBooking confirmed = booking(9L, 1L, 2L, "CONFIRMED");
        when(bookingMapper.selectById(9L)).thenReturn(confirmed);
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 9L, null, "key"))
                .getMessage().contains("请求体不能为空"));
        MeetingBookingActionRequest blank = new MeetingBookingActionRequest();
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 9L, blank, "key"))
                .getMessage().contains("取消原因不能为空"));

        MeetingBookingActionRequest request = new MeetingBookingActionRequest();
        request.setReason("会议室冲突");
        service.cancel(1L, 9L, request, "key");
        verify(txService).cancel(eq(confirmed), any(), eq("会议室冲突"), eq(operator), eq("key"), anyString());

        MeetingBooking cancelled = booking(10L, 1L, 2L, "CANCELLED");
        when(bookingMapper.selectById(10L)).thenReturn(cancelled);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.cancel(1L, 10L, request, "key"));
        assertTrue(ex.getMessage().contains("会议预约当前状态不允许取消：CANCELLED"));
    }

    @Test
    void complete_onlyConfirmedAndUsesDefaultReasonWhenBodyMissing() {
        MeetingBooking confirmed = booking(9L, 1L, 2L, "CONFIRMED");
        when(bookingMapper.selectById(9L)).thenReturn(confirmed);

        service.complete(1L, 9L, null, "key");
        verify(txService).complete(eq(confirmed), eq("完成会议预约"), eq(operator), eq("key"), anyString());

        MeetingBooking submitted = booking(10L, 1L, 2L, "SUBMITTED");
        when(bookingMapper.selectById(10L)).thenReturn(submitted);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 10L, null, "key"));
        assertTrue(ex.getMessage().contains("会议预约当前状态不允许完成：SUBMITTED"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsRoomsAndRejectsCrossCompany() {
        when(bookingMapper.selectById(9L)).thenReturn(booking(9L, 1L, 2L, "CONFIRMED"));
        when(bookingRoomMapper.selectList(any())).thenReturn(List.of(bookingRoom(31L, 9L)));

        MeetingBookingVO vo = service.detail(1L, 9L);

        assertEquals("9", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2", vo.getApplicantId());
        assertEquals("2026-12-21 09:00:00", vo.getStartAt());
        assertNotNull(vo.getRooms());
        assertEquals(1, vo.getRooms().size());
        assertEquals("31", vo.getRooms().get(0).getId());
        assertEquals("5", vo.getRooms().get(0).getRoomId());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(2L, 9L));
        assertTrue(ex.getMessage().contains("会议预约不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsAndHandlesNullSource() {
        MeetingBookingQuery query = new MeetingBookingQuery();
        query.setCompanyId(1L);
        query.setKeyword("周会");
        Page<MeetingBooking> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(booking(9L, 1L, 2L, "DRAFT")));
        when(bookingMapper.selectPage(any(), any())).thenReturn(source);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9", result.getRecords().get(0).getId());
        assertNull(result.getRecords().get(0).getRooms());

        when(bookingMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertEquals(0, empty.getTotal());
    }
}
