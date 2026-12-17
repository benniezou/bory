package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomLayoutServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomLayoutTxService;
import com.bory.gad.meeting.room.vo.MeetingRoomLayoutVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室座位布局编排守卫：布局类型枚举、座位数非负、layout_config JSON 合法性、
 * 同会议室布局编码唯一、经会议室归属做公司隔离、不允许跨会议室调整、启停同状态拦截。
 */
class MeetingRoomLayoutGuardTest extends MeetingRoomGuardTestBase {

    private MeetingRoomLayoutTxService txService;

    private MeetingRoomLayoutMapper layoutMapper;

    private MeetingRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomLayoutServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomLayoutTxService.class);
        layoutMapper = mock(MeetingRoomLayoutMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomLayoutServiceImpl(txService, layoutMapper, roomMapper,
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

    private MeetingRoomLayout layout(long id, long roomId, String layoutCode, String layoutType,
                                     int seatCount, int isDefault, String status) {
        MeetingRoomLayout layout = new MeetingRoomLayout();
        layout.setId(id);
        layout.setRoomId(roomId);
        layout.setLayoutCode(layoutCode);
        layout.setLayoutName("布局" + id);
        layout.setLayoutType(layoutType);
        layout.setSeatCount(seatCount);
        layout.setLayoutConfig("{\"rows\":3}");
        layout.setIsDefault(isDefault);
        layout.setStatus(status);
        layout.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        layout.setUpdatedAt(LocalDateTime.of(2026, 1, 3, 4, 5, 6));
        return layout;
    }

    private MeetingRoomLayoutUpsertRequest createRequest(long companyId, long roomId) {
        MeetingRoomLayoutUpsertRequest request = new MeetingRoomLayoutUpsertRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setLayoutCode("THEATER_1");
        request.setLayoutName("剧院式");
        request.setLayoutType("theater");
        request.setSeatCount(30);
        request.setLayoutConfig(" {\"rows\":3} ");
        request.setIsDefault(1);
        return request;
    }

    private MeetingRoomConfigStatusRequest statusRequest(String target, String reason) {
        MeetingRoomConfigStatusRequest request = new MeetingRoomConfigStatusRequest();
        request.setTargetStatus(target);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsAndDelegates() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(layoutMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomLayout.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(400L);

        String result = service.create(createRequest(1L, 10L), "k");

        assertEquals("400", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomLayout> captor = ArgumentCaptor.forClass(MeetingRoomLayout.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomLayout saved = captor.getValue();
        assertEquals(10L, saved.getRoomId());
        assertEquals("THEATER_1", saved.getLayoutCode());
        assertEquals("剧院式", saved.getLayoutName());
        assertEquals("THEATER", saved.getLayoutType());
        assertEquals(30, saved.getSeatCount());
        assertEquals("{\"rows\":3}", saved.getLayoutConfig());
        assertEquals(1, saved.getIsDefault());
        assertEquals(MeetingRoomConstants.STATUS_ACTIVE, saved.getStatus());
    }

    @Test
    void create_allowsZeroSeatsAndDefaultsFlagsAndConfig() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(layoutMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomLayout.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(401L);
        MeetingRoomLayoutUpsertRequest request = createRequest(1L, 10L);
        request.setSeatCount(0);
        request.setIsDefault(null);
        request.setLayoutConfig("  ");

        String result = service.create(request, "k");

        assertEquals("401", result);
        ArgumentCaptor<MeetingRoomLayout> captor = ArgumentCaptor.forClass(MeetingRoomLayout.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        assertEquals(0, captor.getValue().getSeatCount());
        assertEquals(0, captor.getValue().getIsDefault());
        assertNull(captor.getValue().getLayoutConfig());
    }

    @Test
    void create_rejectsInvalidLayoutTypeSeatCountFlagsAndJson() {
        MeetingRoomLayoutUpsertRequest badType = createRequest(1L, 10L);
        badType.setLayoutType("CIRCLE");
        ServiceException typeEx = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(typeEx.getMessage().contains("布局类型不正确：CIRCLE"));

        MeetingRoomLayoutUpsertRequest nullSeats = createRequest(1L, 10L);
        nullSeats.setSeatCount(null);
        ServiceException nullSeatEx = assertThrows(ServiceException.class, () -> service.create(nullSeats, "k"));
        assertTrue(nullSeatEx.getMessage().contains("座位数不能为空"));

        MeetingRoomLayoutUpsertRequest negativeSeats = createRequest(1L, 10L);
        negativeSeats.setSeatCount(-1);
        ServiceException negativeSeatEx = assertThrows(ServiceException.class,
                () -> service.create(negativeSeats, "k"));
        assertTrue(negativeSeatEx.getMessage().contains("座位数不能小于 0"));

        MeetingRoomLayoutUpsertRequest badFlag = createRequest(1L, 10L);
        badFlag.setIsDefault(2);
        ServiceException flagEx = assertThrows(ServiceException.class, () -> service.create(badFlag, "k"));
        assertTrue(flagEx.getMessage().contains("是否默认布局只能为 0 或 1"));

        MeetingRoomLayoutUpsertRequest badJson = createRequest(1L, 10L);
        badJson.setLayoutConfig("{rows:3");
        ServiceException jsonEx = assertThrows(ServiceException.class, () -> service.create(badJson, "k"));
        assertTrue(jsonEx.getMessage().contains("布局配置必须是合法的 JSON"));

        MeetingRoomLayoutUpsertRequest blankCode = createRequest(1L, 10L);
        blankCode.setLayoutCode("  ");
        ServiceException codeEx = assertThrows(ServiceException.class, () -> service.create(blankCode, "k"));
        assertTrue(codeEx.getMessage().contains("布局编码不能为空"));

        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateCodeForeignRoomAndNonWritable() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(layoutMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L), "k"));
        assertTrue(duplicate.getMessage().contains("布局编码已存在"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreignRoom = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L), "k"));
        assertTrue(foreignRoom.getMessage().contains("会议室不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        doThrow(new ServiceException("无权写入该公司数据"))
                .when(companyScopeResolver).assertWritable(2L, 1L);
        ServiceException nonWritable = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L), "k"));
        assertTrue(nonWritable.getMessage().contains("无权写入该公司数据"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(400L);

        String result = service.create(createRequest(1L, 10L), "k");

        assertEquals("400", result);
        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_delegatesPatchAndChecksCodeExclusion() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomLayout current = layout(20L, 10L, "OLD", "THEATER", 30, 0,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(20L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(layoutMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomLayoutUpsertRequest request = createRequest(1L, 10L);
        request.setId(20L);
        request.setLayoutCode("NEW");
        request.setLayoutName("圆桌式");
        request.setLayoutType("round");
        request.setSeatCount(12);
        request.setLayoutConfig("{}");
        request.setIsDefault(0);

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomLayout> patchCaptor = ArgumentCaptor.forClass(MeetingRoomLayout.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomLayout patch = patchCaptor.getValue();
        assertEquals("NEW", patch.getLayoutCode());
        assertEquals("圆桌式", patch.getLayoutName());
        assertEquals("ROUND", patch.getLayoutType());
        assertEquals(12, patch.getSeatCount());
        assertEquals("{}", patch.getLayoutConfig());
        assertEquals(0, patch.getIsDefault());
    }

    @Test
    void update_rejectsCrossRoomForeignMissingAndDuplicate() {
        MeetingRoomLayout current = layout(20L, 10L, "OLD", "THEATER", 30, 0,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(20L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        MeetingRoomLayoutUpsertRequest crossRoom = createRequest(1L, 11L);
        crossRoom.setId(20L);
        ServiceException crossEx = assertThrows(ServiceException.class, () -> service.update(crossRoom, "k"));
        assertTrue(crossEx.getMessage().contains("会议室布局不允许跨会议室调整"));

        MeetingRoomLayoutUpsertRequest request = createRequest(1L, 10L);
        request.setId(20L);
        when(layoutMapper.selectById(20L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(missing.getMessage().contains("会议室布局不存在或无权访问"));

        when(layoutMapper.selectById(20L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(foreign.getMessage().contains("会议室布局不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(layoutMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(duplicate.getMessage().contains("布局编码已存在"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        MeetingRoomLayoutUpsertRequest request = createRequest(1L, 10L);
        request.setId(20L);

        service.update(request, "k");

        verify(layoutMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 启停

    @Test
    void changeStatus_togglesAndFallsBackToStatusField() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomLayout current = layout(20L, 10L, "OLD", "THEATER", 30, 0,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(20L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);

        service.changeStatus(1L, 20L, statusRequest("disabled", "停用布局"), "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).transition(eq(current), eq(MeetingRoomConstants.STATUS_DISABLED), eq("停用布局"),
                eq(room), eq(operator), eq("k"), anyString());

        MeetingRoomLayout disabled = layout(21L, 10L, "OLD2", "ROUND", 10, 0,
                MeetingRoomConstants.STATUS_DISABLED);
        when(layoutMapper.selectById(21L)).thenReturn(disabled);
        MeetingRoomConfigStatusRequest fallback = new MeetingRoomConfigStatusRequest();
        fallback.setStatus("active");
        fallback.setChangeReason("恢复");

        service.changeStatus(1L, 21L, fallback, "k");

        verify(txService).transition(eq(disabled), eq(MeetingRoomConstants.STATUS_ACTIVE), eq("恢复"),
                eq(room), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatusInvalidTargetAndForeign() {
        MeetingRoomLayout current = layout(20L, 10L, "OLD", "THEATER", 30, 0,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(20L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));

        ServiceException same = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("ACTIVE", "无变化"), "k"));
        assertTrue(same.getMessage().contains("会议室布局状态不能从 ACTIVE 变更为 ACTIVE"));

        ServiceException invalid = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("FROZEN", "停用"), "k"));
        assertTrue(invalid.getMessage().contains("目标状态不正确：FROZEN"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("DISABLED", "停用"), "k"));
        assertTrue(foreign.getMessage().contains("会议室布局不存在或无权访问"));

        when(layoutMapper.selectById(20L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("DISABLED", "停用"), "k"));
        assertTrue(missing.getMessage().contains("会议室布局不存在或无权访问"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_isolatedByOwningRoomCompany() {
        when(layoutMapper.selectById(20L)).thenReturn(layout(20L, 10L, "THEATER_1", "THEATER", 30, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));

        MeetingRoomLayoutVO vo = service.detail(1L, 20L);

        assertEquals("20", vo.getId());
        assertEquals("10", vo.getRoomId());
        assertEquals("THEATER_1", vo.getLayoutCode());
        assertEquals(30, vo.getSeatCount());
        assertEquals(1, vo.getIsDefault());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());
        assertEquals("2026-01-03 04:05:06", vo.getUpdatedAt());

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.detail(1L, 20L));
        assertTrue(foreign.getMessage().contains("会议室布局不存在或无权访问"));

        when(layoutMapper.selectById(20L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(1L, 20L));
        assertTrue(missing.getMessage().contains("会议室布局不存在或无权访问"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_filtersByCompanyRoomsAndMapsRecords() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        MeetingRoomLayout row = layout(20L, 10L, "THEATER_1", "THEATER", 30, 1,
                MeetingRoomConstants.STATUS_ACTIVE);
        Page<MeetingRoomLayout> source = new Page<>(1, 10);
        source.setRecords(List.of(row));
        source.setTotal(1L);
        when(layoutMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomLayoutQuery query = new MeetingRoomLayoutQuery();
        query.setCompanyId(1L);
        query.setRoomId(10L);
        query.setLayoutType("theater");
        query.setStatus("active");
        query.setKeyword("THEATER");

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        assertEquals("THEATER_1", result.getRecords().get(0).getLayoutCode());
        verify(companyScopeResolver, never()).assertWritable(any(), any());

        when(roomMapper.selectList(any())).thenReturn(List.of());
        MeetingRoomLayoutQuery noRoomQuery = new MeetingRoomLayoutQuery();
        noRoomQuery.setCompanyId(1L);
        var empty = service.page(noRoomQuery);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    @Test
    void page_validatesCompanyAndEnums() {
        ServiceException noCompany = assertThrows(ServiceException.class, () -> service.page(new MeetingRoomLayoutQuery()));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));

        MeetingRoomLayoutQuery badType = new MeetingRoomLayoutQuery();
        badType.setCompanyId(1L);
        badType.setLayoutType("CIRCLE");
        ServiceException typeEx = assertThrows(ServiceException.class, () -> service.page(badType));
        assertTrue(typeEx.getMessage().contains("布局类型不正确：CIRCLE"));

        MeetingRoomLayoutQuery badStatus = new MeetingRoomLayoutQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("ON");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertTrue(statusEx.getMessage().contains("布局状态不正确：ON"));
        verify(layoutMapper, never()).selectPage(any(), any());
    }
}
