package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomOpeningServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomOpeningTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室常规开放时段编排守卫：星期 1-7、start &lt; end、生效区间有序、
 * 同会议室同星期时间与生效区间双重重叠拦截（含空值无界与端点相切）、
 * 更新排除自身、经会议室归属做公司隔离、跨会议室调整拦截。
 */
class MeetingRoomOpeningGuardTest extends MeetingRoomGuardTestBase {

    private MeetingRoomOpeningTxService txService;

    private MeetingRoomOpeningMapper openingMapper;

    private MeetingRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomOpeningServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomOpeningTxService.class);
        openingMapper = mock(MeetingRoomOpeningMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomOpeningServiceImpl(txService, openingMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoom room(long id, long companyId) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        room.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_AVAILABLE);
        room.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_OPEN);
        return room;
    }

    private MeetingRoomOpening opening(long id, long roomId, int weekday, LocalTime start, LocalTime end,
                                       LocalDate from, LocalDate to, int isOpen) {
        MeetingRoomOpening opening = new MeetingRoomOpening();
        opening.setId(id);
        opening.setRoomId(roomId);
        opening.setWeekday(weekday);
        opening.setStartTime(start);
        opening.setEndTime(end);
        opening.setEffectiveFrom(from);
        opening.setEffectiveTo(to);
        opening.setIsOpen(isOpen);
        opening.setRemark("原备注");
        opening.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        return opening;
    }

    private MeetingRoomOpeningUpsertRequest createRequest(long companyId, long roomId) {
        MeetingRoomOpeningUpsertRequest request = new MeetingRoomOpeningUpsertRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setWeekday(1);
        request.setStartTime(LocalTime.of(9, 0));
        request.setEndTime(LocalTime.of(12, 0));
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        request.setRemark(" 工作日上午 ");
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsAndDelegates() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(openingMapper.selectList(any())).thenReturn(List.of());
        when(txService.create(any(MeetingRoomOpening.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(600L);

        String result = service.create(createRequest(1L, 10L), "k");

        assertEquals("600", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomOpening> captor = ArgumentCaptor.forClass(MeetingRoomOpening.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomOpening saved = captor.getValue();
        assertEquals(10L, saved.getRoomId());
        assertEquals(1, saved.getWeekday());
        assertEquals(LocalTime.of(9, 0), saved.getStartTime());
        assertEquals(LocalTime.of(12, 0), saved.getEndTime());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getEffectiveFrom());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getEffectiveTo());
        assertEquals(1, saved.getIsOpen());
        assertEquals("工作日上午", saved.getRemark());
    }

    @Test
    void create_rejectsInvalidWeekdayTimesEffectiveRangeAndFlag() {
        MeetingRoomOpeningUpsertRequest nullWeekday = createRequest(1L, 10L);
        nullWeekday.setWeekday(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nullWeekday, "k"))
                .getMessage().contains("星期不能为空"));

        MeetingRoomOpeningUpsertRequest zeroWeekday = createRequest(1L, 10L);
        zeroWeekday.setWeekday(0);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(zeroWeekday, "k"))
                .getMessage().contains("星期必须在 1-7 之间"));

        MeetingRoomOpeningUpsertRequest eightWeekday = createRequest(1L, 10L);
        eightWeekday.setWeekday(8);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(eightWeekday, "k"))
                .getMessage().contains("星期必须在 1-7 之间"));

        MeetingRoomOpeningUpsertRequest nullStart = createRequest(1L, 10L);
        nullStart.setStartTime(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nullStart, "k"))
                .getMessage().contains("开放开始时间不能为空"));

        MeetingRoomOpeningUpsertRequest nullEnd = createRequest(1L, 10L);
        nullEnd.setEndTime(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nullEnd, "k"))
                .getMessage().contains("开放结束时间不能为空"));

        MeetingRoomOpeningUpsertRequest equalTime = createRequest(1L, 10L);
        equalTime.setStartTime(LocalTime.of(9, 0));
        equalTime.setEndTime(LocalTime.of(9, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(equalTime, "k"))
                .getMessage().contains("开放开始时间必须早于结束时间"));

        MeetingRoomOpeningUpsertRequest reversedTime = createRequest(1L, 10L);
        reversedTime.setStartTime(LocalTime.of(13, 0));
        reversedTime.setEndTime(LocalTime.of(12, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversedTime, "k"))
                .getMessage().contains("开放开始时间必须早于结束时间"));

        MeetingRoomOpeningUpsertRequest reversedRange = createRequest(1L, 10L);
        reversedRange.setEffectiveFrom(LocalDate.of(2026, 12, 31));
        reversedRange.setEffectiveTo(LocalDate.of(2026, 1, 1));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversedRange, "k"))
                .getMessage().contains("生效开始日期不能晚于失效日期"));

        MeetingRoomOpeningUpsertRequest badFlag = createRequest(1L, 10L);
        badFlag.setIsOpen(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badFlag, "k"))
                .getMessage().contains("是否开放只能为 0 或 1"));

        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsOverlappingTimeAndEffectiveRange() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(70L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(11, 0), null, null, 1)));
        MeetingRoomOpeningUpsertRequest overlapping = createRequest(1L, 10L);
        overlapping.setStartTime(LocalTime.of(10, 0));
        overlapping.setEndTime(LocalTime.of(12, 0));
        overlapping.setEffectiveFrom(null);
        overlapping.setEffectiveTo(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(overlapping, "k"));

        assertTrue(ex.getMessage().contains("该会议室同一星期的开放时段存在重叠"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_allowsAdjacentTimeAndDisjointEffectiveRange() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(txService.create(any(MeetingRoomOpening.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(601L);

        // 时间端点相切（11:00 起）不算重叠
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(70L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(11, 0), null, null, 1)));
        MeetingRoomOpeningUpsertRequest adjacent = createRequest(1L, 10L);
        adjacent.setStartTime(LocalTime.of(11, 0));
        adjacent.setEndTime(LocalTime.of(12, 0));
        adjacent.setEffectiveFrom(null);
        adjacent.setEffectiveTo(null);
        assertEquals("601", service.create(adjacent, "k"));

        // 生效区间不相交（新起点晚于旧终点）不算重叠
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(71L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0),
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), 1)));
        MeetingRoomOpeningUpsertRequest disjoint = createRequest(1L, 10L);
        disjoint.setEffectiveFrom(LocalDate.of(2026, 7, 1));
        disjoint.setEffectiveTo(LocalDate.of(2026, 12, 31));
        assertEquals("601", service.create(disjoint, "k"));
    }

    @Test
    void create_rejectsOverlapOnSharedEffectiveBoundaryAndUnbounded() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(71L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0),
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), 1)));
        MeetingRoomOpeningUpsertRequest boundary = createRequest(1L, 10L);
        boundary.setEffectiveFrom(LocalDate.of(2026, 6, 30));
        boundary.setEffectiveTo(LocalDate.of(2026, 12, 31));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(boundary, "k"))
                .getMessage().contains("开放时段存在重叠"));

        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(72L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0),
                        LocalDate.of(2026, 1, 1), null, 0)));
        MeetingRoomOpeningUpsertRequest unbounded = createRequest(1L, 10L);
        unbounded.setEffectiveFrom(null);
        unbounded.setEffectiveTo(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(unbounded, "k"))
                .getMessage().contains("开放时段存在重叠"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsForeignRoomNonWritableAndReplays() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L), "k"));
        assertTrue(foreign.getMessage().contains("会议室不存在或无权访问"));
        verify(openingMapper, never()).selectList(any());

        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(600L);
        assertEquals("600", service.create(createRequest(1L, 10L), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_delegatesPatchAndExcludesSelfInOverlapCheck() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomOpening current = opening(70L, 10L, 1, LocalTime.of(9, 0),
                LocalTime.of(12, 0), null, null, 1);
        when(openingMapper.selectById(70L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(openingMapper.selectList(any())).thenReturn(List.of());
        when(txService.create(any(), any(), any(), any(), any())).thenThrow(new AssertionError("unused"));
        MeetingRoomOpeningUpsertRequest request = createRequest(1L, 10L);
        request.setId(70L);
        request.setStartTime(LocalTime.of(13, 0));
        request.setEndTime(LocalTime.of(15, 0));
        request.setIsOpen(0);
        request.setRemark(" 下午开放 ");

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<Wrapper<MeetingRoomOpening>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(openingMapper).selectList(wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        assertTrue(wrapper.getParamNameValuePairs().containsValue(70L));
        ArgumentCaptor<MeetingRoomOpening> patchCaptor = ArgumentCaptor.forClass(MeetingRoomOpening.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomOpening patch = patchCaptor.getValue();
        assertEquals(LocalTime.of(13, 0), patch.getStartTime());
        assertEquals(LocalTime.of(15, 0), patch.getEndTime());
        assertEquals(0, patch.getIsOpen());
        assertEquals("下午开放", patch.getRemark());
    }

    @Test
    void update_rejectsOverlapWithOtherRowsCrossRoomAndForeign() {
        MeetingRoom room = room(10L, 1L);
        when(openingMapper.selectById(70L)).thenReturn(opening(70L, 10L, 1, LocalTime.of(9, 0),
                LocalTime.of(12, 0), null, null, 1));
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(71L, 10L, 1, LocalTime.of(13, 0), LocalTime.of(15, 0), null, null, 1)));
        MeetingRoomOpeningUpsertRequest overlapping = createRequest(1L, 10L);
        overlapping.setId(70L);
        overlapping.setStartTime(LocalTime.of(14, 0));
        overlapping.setEndTime(LocalTime.of(16, 0));
        overlapping.setEffectiveFrom(null);
        overlapping.setEffectiveTo(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(overlapping, "k"))
                .getMessage().contains("开放时段存在重叠"));

        MeetingRoomOpeningUpsertRequest crossRoom = createRequest(1L, 11L);
        crossRoom.setId(70L);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(crossRoom, "k"))
                .getMessage().contains("开放时段不允许跨会议室调整"));

        when(openingMapper.selectById(70L)).thenReturn(null);
        MeetingRoomOpeningUpsertRequest request = createRequest(1L, 10L);
        request.setId(70L);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("会议室开放时段不存在或无权访问"));

        when(openingMapper.selectById(70L)).thenReturn(opening(70L, 10L, 1, LocalTime.of(9, 0),
                LocalTime.of(12, 0), null, null, 1));
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("会议室开放时段不存在或无权访问"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        MeetingRoomOpeningUpsertRequest request = createRequest(1L, 10L);
        request.setId(70L);

        service.update(request, "k");

        verify(openingMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 删除

    @Test
    void delete_delegatesAndRejectsMissingForeignAndReplay() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomOpening current = opening(70L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0),
                null, null, 1);
        when(openingMapper.selectById(70L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);

        service.delete(1L, 70L, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).delete(eq(current), eq(room), eq(operator), eq("k"), anyString());

        when(openingMapper.selectById(70L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.delete(1L, 70L, "k"))
                .getMessage().contains("会议室开放时段不存在或无权访问"));

        when(openingMapper.selectById(70L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        assertTrue(assertThrows(ServiceException.class, () -> service.delete(1L, 70L, "k"))
                .getMessage().contains("会议室开放时段不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room);
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        service.delete(1L, 70L, "k");
        verify(txService, org.mockito.Mockito.times(1)).delete(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsRecordsAndValidatesFilters() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        MeetingRoomOpening row = opening(70L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), 1);
        Page<MeetingRoomOpening> source = new Page<>(1, 10);
        source.setRecords(List.of(row));
        source.setTotal(1L);
        when(openingMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomOpeningQuery query = new MeetingRoomOpeningQuery();
        query.setCompanyId(1L);
        query.setRoomId(10L);
        query.setWeekday(1);
        query.setIsOpen(1);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        var vo = result.getRecords().get(0);
        assertEquals("70", vo.getId());
        assertEquals("10", vo.getRoomId());
        assertEquals(1, vo.getWeekday());
        assertEquals("09:00:00", vo.getStartTime());
        assertEquals("12:00:00", vo.getEndTime());
        assertEquals("2026-01-01", vo.getEffectiveFrom());
        assertEquals("2026-12-31", vo.getEffectiveTo());
        assertEquals(1, vo.getIsOpen());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());

        when(roomMapper.selectList(any())).thenReturn(List.of());
        MeetingRoomOpeningQuery noRoomQuery = new MeetingRoomOpeningQuery();
        noRoomQuery.setCompanyId(1L);
        var empty = service.page(noRoomQuery);
        assertEquals(0L, empty.getTotal());
        assertFalse(empty.getRecords().iterator().hasNext());

        assertTrue(assertThrows(ServiceException.class, () -> service.page(new MeetingRoomOpeningQuery()))
                .getMessage().contains("缺少公司ID"));

        MeetingRoomOpeningQuery badWeekday = new MeetingRoomOpeningQuery();
        badWeekday.setCompanyId(1L);
        badWeekday.setWeekday(8);
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badWeekday))
                .getMessage().contains("星期必须在 1-7 之间"));

        MeetingRoomOpeningQuery badFlag = new MeetingRoomOpeningQuery();
        badFlag.setCompanyId(1L);
        badFlag.setIsOpen(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badFlag))
                .getMessage().contains("是否开放只能为 0 或 1"));
    }
}
