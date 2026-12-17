package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.dto.MeetingArrangementActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementQuery;
import com.bory.gad.meeting.booking.dto.MeetingArrangementRoomRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementUpsertRequest;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingArrangementServiceImpl;
import com.bory.gad.meeting.booking.service.impl.MeetingArrangementTxService;
import com.bory.gad.meeting.booking.vo.MeetingArrangementVO;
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
 * 会议安排编排守卫：按安排类型校验来源单据（APPLICATION/BOOKING/ADJUSTMENT 必填且唯一）、
 * 来源单据状态与跨公司校验、拒绝手工单号与重复时段、仅 PENDING 可编辑、
 * 确认/驳回人不得为安排人或申请人/发起人、确认/驳回默认说明与审核意见拼装。
 */
class MeetingArrangementServiceImplGuardTest extends MeetingBookingGuardTestBase {

    private MeetingArrangementTxService txService;

    private MeetingArrangementMapper arrangementMapper;

    private MeetingArrangementRoomMapper arrangementRoomMapper;

    private MeetingBookingMapper bookingMapper;

    private MeetingApplicationMapper applicationMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingArrangementServiceImpl service;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 23, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 23, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingArrangementTxService.class);
        arrangementMapper = mock(MeetingArrangementMapper.class);
        arrangementRoomMapper = mock(MeetingArrangementRoomMapper.class);
        bookingMapper = mock(MeetingBookingMapper.class);
        applicationMapper = mock(MeetingApplicationMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingArrangementServiceImpl(txService, arrangementMapper, arrangementRoomMapper,
                bookingMapper, applicationMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingArrangementRoomRequest roomRequest() {
        MeetingArrangementRoomRequest room = new MeetingArrangementRoomRequest();
        room.setRoomId(5L);
        room.setLayoutId(9L);
        room.setStartAt(start);
        room.setEndAt(end);
        return room;
    }

    private MeetingArrangementUpsertRequest request(String type, Long applicationId, Long bookingId) {
        MeetingArrangementUpsertRequest request = new MeetingArrangementUpsertRequest();
        request.setCompanyId(1L);
        request.setArrangementType(type);
        request.setApplicationId(applicationId);
        request.setBookingId(bookingId);
        request.setRemark("安排一号会议室");
        request.setRooms(List.of(roomRequest()));
        return request;
    }

    private MeetingBooking booking(long id, long companyId, long applicantId, String status) {
        MeetingBooking booking = new MeetingBooking();
        booking.setId(id);
        booking.setCompanyId(companyId);
        booking.setBookingNo("GAD-MB000001");
        booking.setApplicantId(applicantId);
        booking.setStatus(status);
        return booking;
    }

    private MeetingApplication application(long id, long companyId, long organizerId, String status) {
        MeetingApplication application = new MeetingApplication();
        application.setId(id);
        application.setCompanyId(companyId);
        application.setApplicationNo("GAD-MA000001");
        application.setOrganizerId(organizerId);
        application.setStatus(status);
        return application;
    }

    private MeetingArrangement arrangement(long id, String confirmStatus, String type,
                                           Long applicationId, Long bookingId, long arrangedBy) {
        MeetingArrangement arrangement = new MeetingArrangement();
        arrangement.setId(id);
        arrangement.setCompanyId(1L);
        arrangement.setArrangementNo("GAD-MAR000001");
        arrangement.setArrangementType(type);
        arrangement.setApplicationId(applicationId);
        arrangement.setBookingId(bookingId);
        arrangement.setArrangedBy(arrangedBy);
        arrangement.setConfirmStatus(confirmStatus);
        return arrangement;
    }

    private MeetingArrangementRoom arrangementRoom(long id, long arrangementId) {
        MeetingArrangementRoom room = new MeetingArrangementRoom();
        room.setId(id);
        room.setArrangementId(arrangementId);
        room.setRoomId(5L);
        room.setLayoutId(9L);
        room.setStartAt(start);
        room.setEndAt(end);
        room.setCapacitySnapshot(10);
        room.setLocationSnapshot(7L);
        room.setRoomStatusSnapshot("AVAILABLE");
        room.setStatus("ARRANGED");
        return room;
    }

    // ------------------------------------------------------------ 新建

    @Test
    @SuppressWarnings("unchecked")
    void create_applicationSourceIssuesNumberAndDelegates() {
        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 3L, "APPROVED"));
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_ARRANGEMENT, null)).thenReturn("GAD-MAR000001");
        when(txService.create(any(MeetingArrangement.class), any(), any(), anyString(), anyString()))
                .thenReturn(70L);

        String result = service.create(request("APPLICATION", 30L, null), "key");

        assertEquals("70", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingArrangement> captor = ArgumentCaptor.forClass(MeetingArrangement.class);
        ArgumentCaptor<List<MeetingArrangementRoom>> roomsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(captor.capture(), roomsCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingArrangement entity = captor.getValue();
        assertEquals(1L, entity.getCompanyId());
        assertEquals("GAD-MAR000001", entity.getArrangementNo());
        assertEquals("APPLICATION", entity.getArrangementType());
        assertEquals(30L, entity.getApplicationId());
        assertNull(entity.getBookingId());
        assertEquals(2L, entity.getArrangedBy());
        assertEquals("PENDING", entity.getConfirmStatus());
        assertEquals("安排一号会议室", entity.getRemark());
        assertEquals(1, roomsCaptor.getValue().size());
        assertEquals(5L, roomsCaptor.getValue().get(0).getRoomId());
        assertEquals(9L, roomsCaptor.getValue().get(0).getLayoutId());
    }

    @Test
    void create_bookingSourceAndAdjustmentSourceValid() {
        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 3L, "SUBMITTED"));
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_ARRANGEMENT, null)).thenReturn("GAD-MAR000002");
        when(txService.create(any(MeetingArrangement.class), any(), any(), anyString(), anyString()))
                .thenReturn(71L);
        assertEquals("71", service.create(request("BOOKING", null, 40L), "key"));

        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 3L, "ARRANGED"));
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_ARRANGEMENT, null)).thenReturn("GAD-MAR000003");
        when(txService.create(any(MeetingArrangement.class), any(), any(), anyString(), anyString()))
                .thenReturn(72L);
        assertEquals("72", service.create(request("ADJUSTMENT", 30L, null), "key"));
    }

    @Test
    void create_validatesSourceCombinationAndStatus() {
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("APPLICATION", null, null), "key"))
                .getMessage().contains("会议安排类型为 APPLICATION 时必须关联会议申请"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("APPLICATION", 30L, 40L), "key"))
                .getMessage().contains("会议安排类型为 APPLICATION 时不允许关联会议预约"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("BOOKING", null, null), "key"))
                .getMessage().contains("会议安排类型为 BOOKING 时必须关联会议预约"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("BOOKING", 30L, 40L), "key"))
                .getMessage().contains("会议安排类型为 BOOKING 时不允许关联会议申请"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("ADJUSTMENT", null, null), "key"))
                .getMessage().contains("必须且仅能关联一个来源单据"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("ADJUSTMENT", 30L, 40L), "key"))
                .getMessage().contains("必须且仅能关联一个来源单据"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("OTHER", 30L, null), "key"))
                .getMessage().contains("安排类型不正确：OTHER"));

        when(applicationMapper.selectById(30L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("APPLICATION", 30L, null), "key"))
                .getMessage().contains("来源会议申请不存在或无权访问"));

        when(applicationMapper.selectById(31L)).thenReturn(application(31L, 2L, 3L, "APPROVED"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("APPLICATION", 31L, null), "key"))
                .getMessage().contains("来源会议申请不存在或无权访问"));

        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 3L, "DRAFT"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("APPLICATION", 30L, null), "key"))
                .getMessage().contains("来源会议申请当前状态不允许安排：DRAFT"));

        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 3L, "DRAFT"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.create(request("BOOKING", null, 40L), "key"))
                .getMessage().contains("来源会议预约当前状态不允许安排：DRAFT"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsManualNumberEmptyRoomsAndDuplicateSlot() {
        MeetingArrangementUpsertRequest manual = request("BOOKING", null, 40L);
        manual.setArrangementNo("GAD-MAR999");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(manual, "key"))
                .getMessage().contains("安排单号由系统自动生成，不允许手工指定"));

        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 3L, "SUBMITTED"));
        MeetingArrangementUpsertRequest empty = request("BOOKING", null, 40L);
        empty.setRooms(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(empty, "key"))
                .getMessage().contains("安排会议室明细不能为空"));

        MeetingArrangementUpsertRequest duplicate = request("BOOKING", null, 40L);
        duplicate.setRooms(List.of(roomRequest(), roomRequest()));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(duplicate, "key"))
                .getMessage().contains("同一会议室内存在重复时段的安排明细"));

        MeetingArrangementUpsertRequest reversed = request("BOOKING", null, 40L);
        reversed.getRooms().get(0).setEndAt(start);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "key"))
                .getMessage().contains("安排会议室使用开始时间必须早于安排会议室使用结束时间"));

        MeetingArrangementUpsertRequest missingRoom = request("BOOKING", null, 40L);
        missingRoom.getRooms().get(0).setRoomId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(missingRoom, "key"))
                .getMessage().contains("会议室ID不能为空"));
    }

    @Test
    void create_replaysAndRejectsBlankNumber() {
        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 3L, "APPROVED"));
        when(idempotencyGuard.findReplayResult(eq(MeetingBookingConstants.BIZ_ARRANGEMENT), eq("key"), anyString()))
                .thenReturn(88L);
        assertEquals("88", service.create(request("APPLICATION", 30L, null), "key"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());

        when(idempotencyGuard.findReplayResult(eq(MeetingBookingConstants.BIZ_ARRANGEMENT), eq("key"), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(MeetingBookingConstants.NUMBER_ARRANGEMENT, null)).thenReturn(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request("APPLICATION", 30L, null), "key"))
                .getMessage().contains("会议安排编号生成失败"));
    }

    // ------------------------------------------------------------ 编辑

    @Test
    @SuppressWarnings("unchecked")
    void update_onlyPendingAndPassesExistingAndNewRooms() {
        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 3L, "APPROVED"));
        MeetingArrangement current = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L);
        when(arrangementMapper.selectById(70L)).thenReturn(current);
        MeetingArrangementRoom existing = arrangementRoom(75L, 70L);
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of(existing));

        service.update(70L, request("APPLICATION", 30L, null), "key");

        ArgumentCaptor<List<MeetingArrangementRoom>> existingCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<MeetingArrangementRoom>> newCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(current), any(MeetingArrangement.class), existingCaptor.capture(),
                newCaptor.capture(), eq(operator), eq("key"), anyString());
        assertEquals(1, existingCaptor.getValue().size());
        assertEquals(75L, existingCaptor.getValue().get(0).getId());
        assertEquals(1, newCaptor.getValue().size());
        assertEquals(5L, newCaptor.getValue().get(0).getRoomId());

        MeetingArrangement confirmed = arrangement(71L, "CONFIRMED", "APPLICATION", 30L, null, 1L);
        when(arrangementMapper.selectById(71L)).thenReturn(confirmed);
        assertTrue(assertThrows(ServiceException.class,
                () -> service.update(71L, request("APPLICATION", 30L, null), "key"))
                .getMessage().contains("会议安排当前状态不允许编辑：CONFIRMED"));
    }

    @Test
    void update_rejectsManualNumberAndEmptyRooms() {
        MeetingArrangementUpsertRequest manual = request("BOOKING", null, 40L);
        manual.setArrangementNo("GAD-MAR1");
        assertTrue(assertThrows(ServiceException.class, () -> service.update(70L, manual, "key"))
                .getMessage().contains("安排单号由系统自动生成，不允许手工指定"));

        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 3L, "SUBMITTED"));
        MeetingArrangementUpsertRequest empty = request("BOOKING", null, 40L);
        empty.setRooms(List.of());
        assertTrue(assertThrows(ServiceException.class, () -> service.update(70L, empty, "key"))
                .getMessage().contains("安排会议室明细不能为空"));
    }

    // ------------------------------------------------------------ 确认 / 驳回

    @Test
    void confirm_bookingSourceAllowsOtherReviewerAndDefaultsReason() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L);
        MeetingBooking source = booking(40L, 1L, 3L, "SUBMITTED");
        when(arrangementMapper.selectById(70L)).thenReturn(current);
        when(bookingMapper.selectById(40L)).thenReturn(source);
        MeetingArrangementRoom room = arrangementRoom(75L, 70L);
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of(room));

        service.confirm(1L, 70L, null, "key");

        verify(txService).confirm(eq(current), eq(List.of(room)), eq(source), isNull(),
                eq("安排确认"), eq("安排确认"), isNull(), eq(operator), eq("key"), anyString());
    }

    @Test
    void confirm_applicationSourceUsesRemarkAsCommentAndAttachment() {
        MeetingArrangement current = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L);
        MeetingApplication source = application(30L, 1L, 3L, "APPROVED");
        when(arrangementMapper.selectById(70L)).thenReturn(current);
        when(applicationMapper.selectById(30L)).thenReturn(source);
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of(arrangementRoom(75L, 70L)));
        MeetingArrangementActionRequest request = new MeetingArrangementActionRequest();
        request.setChangeReason("改期确认");
        request.setRemark("同意调整至下午");
        request.setAttachmentRelationId(66L);

        service.confirm(1L, 70L, request, "key");

        verify(txService).confirm(eq(current), any(), isNull(), eq(source),
                eq("改期确认"), eq("同意调整至下午"), eq(66L), eq(operator), eq("key"), anyString());
    }

    @Test
    void confirm_enforcesReviewerNotArrangerOrApplicant() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 2L);
        MeetingBooking source = booking(40L, 1L, 3L, "SUBMITTED");
        when(arrangementMapper.selectById(70L)).thenReturn(current);
        when(bookingMapper.selectById(40L)).thenReturn(source);
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 70L, null, "key"))
                .getMessage().contains("确认人不得为安排人或申请人"));

        MeetingArrangement otherArranger = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L);
        when(arrangementMapper.selectById(70L)).thenReturn(otherArranger);
        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 2L, "SUBMITTED"));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 70L, null, "key"))
                .getMessage().contains("确认人不得为安排人或申请人"));

        MeetingArrangement appArrangement = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L);
        when(arrangementMapper.selectById(70L)).thenReturn(appArrangement);
        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 1L, 2L, "APPROVED"));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 70L, null, "key"))
                .getMessage().contains("确认人不得为安排人或申请人"));
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any(), any(),
                anyString(), anyString());
    }

    @Test
    void confirm_validatesStatusSourceExistenceAndRooms() {
        MeetingArrangement confirmed = arrangement(70L, "CONFIRMED", "BOOKING", null, 40L, 1L);
        when(arrangementMapper.selectById(70L)).thenReturn(confirmed);
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 70L, null, "key"))
                .getMessage().contains("会议安排当前状态不允许确认：CONFIRMED"));

        MeetingArrangement pending = arrangement(71L, "PENDING", "BOOKING", null, 40L, 1L);
        when(arrangementMapper.selectById(71L)).thenReturn(pending);
        when(bookingMapper.selectById(40L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 71L, null, "key"))
                .getMessage().contains("来源会议预约不存在或无权访问"));

        MeetingArrangement appPending = arrangement(72L, "PENDING", "APPLICATION", 30L, null, 1L);
        when(arrangementMapper.selectById(72L)).thenReturn(appPending);
        when(applicationMapper.selectById(30L)).thenReturn(application(30L, 2L, 3L, "APPROVED"));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 72L, null, "key"))
                .getMessage().contains("来源会议申请不存在或无权访问"));

        MeetingArrangement withSource = arrangement(73L, "PENDING", "BOOKING", null, 40L, 1L);
        when(arrangementMapper.selectById(73L)).thenReturn(withSource);
        when(bookingMapper.selectById(40L)).thenReturn(booking(40L, 1L, 3L, "SUBMITTED"));
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of());
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 73L, null, "key"))
                .getMessage().contains("安排会议室明细不能为空"));
    }

    @Test
    void reject_defaultsReasonAndEnforcesRoleSeparation() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L);
        MeetingBooking source = booking(40L, 1L, 3L, "SUBMITTED");
        when(arrangementMapper.selectById(70L)).thenReturn(current);
        when(bookingMapper.selectById(40L)).thenReturn(source);
        MeetingArrangementRoom room = arrangementRoom(75L, 70L);
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of(room));

        service.reject(1L, 70L, null, "key");
        verify(txService).reject(eq(current), eq(List.of(room)), eq("安排驳回"), eq("安排驳回"),
                isNull(), eq(operator), eq("key"), anyString());

        MeetingArrangementActionRequest request = new MeetingArrangementActionRequest();
        request.setReason("时间冲突");
        request.setRemark("请重新选择时段");
        request.setAttachmentRelationId(67L);
        service.reject(1L, 70L, request, "key");
        verify(txService).reject(eq(current), eq(List.of(room)), eq("时间冲突"), eq("请重新选择时段"),
                eq(67L), eq(operator), eq("key"), anyString());

        MeetingArrangement own = arrangement(71L, "PENDING", "BOOKING", null, 40L, 2L);
        when(arrangementMapper.selectById(71L)).thenReturn(own);
        assertTrue(assertThrows(ServiceException.class, () -> service.reject(1L, 71L, null, "key"))
                .getMessage().contains("驳回人不得为安排人或申请人"));

        MeetingArrangement confirmed = arrangement(72L, "CONFIRMED", "BOOKING", null, 40L, 1L);
        when(arrangementMapper.selectById(72L)).thenReturn(confirmed);
        assertTrue(assertThrows(ServiceException.class, () -> service.reject(1L, 72L, null, "key"))
                .getMessage().contains("会议安排当前状态不允许驳回：CONFIRMED"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detailAndPageMapFieldsAndRejectCrossCompany() {
        MeetingArrangement arrangement = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L);
        arrangement.setRemark("安排说明");
        when(arrangementMapper.selectById(70L)).thenReturn(arrangement);
        when(arrangementRoomMapper.selectList(any())).thenReturn(List.of(arrangementRoom(75L, 70L)));

        MeetingArrangementVO vo = service.detail(1L, 70L);
        assertEquals("70", vo.getId());
        assertEquals("GAD-MAR000001", vo.getArrangementNo());
        assertEquals("30", vo.getApplicationId());
        assertNull(vo.getBookingId());
        assertEquals("PENDING", vo.getConfirmStatus());
        assertNotNull(vo.getRooms());
        assertEquals(1, vo.getRooms().size());
        assertEquals("5", vo.getRooms().get(0).getRoomId());
        assertEquals(10, vo.getRooms().get(0).getCapacitySnapshot());
        assertEquals("7", vo.getRooms().get(0).getLocationSnapshot());
        assertEquals("AVAILABLE", vo.getRooms().get(0).getRoomStatusSnapshot());

        MeetingArrangement other = arrangement(71L, "PENDING", "BOOKING", null, 40L, 1L);
        other.setCompanyId(2L);
        when(arrangementMapper.selectById(71L)).thenReturn(other);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, 71L))
                .getMessage().contains("会议安排不存在或无权访问"));

        MeetingArrangementQuery query = new MeetingArrangementQuery();
        query.setCompanyId(1L);
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<MeetingArrangement>(1, 10, 1);
        page.setRecords(List.of(arrangement));
        when(arrangementMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("70", result.getRecords().get(0).getId());

        MeetingArrangementQuery badType = new MeetingArrangementQuery();
        badType.setCompanyId(1L);
        badType.setArrangementType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badType))
                .getMessage().contains("安排类型不正确：BAD"));
    }
}
