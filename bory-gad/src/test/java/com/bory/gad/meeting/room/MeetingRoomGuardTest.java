package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomStatusHistory;
import com.bory.gad.meeting.room.domain.MeetingRoomVersion;
import com.bory.gad.meeting.room.dto.MeetingRoomQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomStatusChangeRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomStatusHistoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomVersionMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomTxService;
import com.bory.gad.meeting.room.vo.MeetingRoomStatusHistoryVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVersionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室档案编排守卫：编码由 BusinessNumberGenerator 发号且禁止手工指定、容量/枚举校验、
 * 修改推进版本号并落版本前后快照、room_status/open_status 流转矩阵与 CLOSED 终态、
 * 状态变更写状态历史、公司隔离与幂等重放。
 */
class MeetingRoomGuardTest extends MeetingRoomGuardTestBase {

    private static final String BIZ = MeetingRoomConstants.BIZ_ROOM;

    private MeetingRoomTxService txService;

    private MeetingRoomMapper roomMapper;

    private MeetingRoomVersionMapper versionMapper;

    private MeetingRoomStatusHistoryMapper statusHistoryMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomTxService.class);
        roomMapper = mock(MeetingRoomMapper.class);
        versionMapper = mock(MeetingRoomVersionMapper.class);
        statusHistoryMapper = mock(MeetingRoomStatusHistoryMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomServiceImpl(txService, roomMapper, versionMapper, statusHistoryMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoomUpsertRequest createRequest() {
        MeetingRoomUpsertRequest request = new MeetingRoomUpsertRequest();
        request.setCompanyId(1L);
        request.setRoomName("一号会议室");
        request.setRoomType("STANDARD");
        request.setLocationId(9L);
        request.setBuildingName("A栋");
        request.setFloorName("3F");
        request.setRoomArea(new BigDecimal("45.50"));
        request.setCapacity(10);
        request.setMaxCapacity(20);
        request.setLayoutType("BOARDROOM");
        request.setManagerDeptId(7L);
        request.setManagerEmployeeId(8L);
        request.setDescription("用于周会");
        return request;
    }

    private MeetingRoom room(long id, long companyId, String roomStatus, String openStatus, int versionNo) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        room.setRoomType("STANDARD");
        room.setLocationId(9L);
        room.setBuildingName("A栋");
        room.setFloorName("3F");
        room.setRoomArea(new BigDecimal("45.50"));
        room.setCapacity(10);
        room.setMaxCapacity(20);
        room.setLayoutType("BOARDROOM");
        room.setOpenStatus(openStatus);
        room.setRoomStatus(roomStatus);
        room.setManagerDeptId(7L);
        room.setManagerEmployeeId(8L);
        room.setDescription("用于周会");
        room.setVersionNo(versionNo);
        room.setCreatedBy(3L);
        room.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        room.setUpdatedBy(3L);
        room.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return room;
    }

    private MeetingRoomStatusChangeRequest statusRequest(Integer versionNo, String roomStatus,
                                                         String openStatus, String reason) {
        MeetingRoomStatusChangeRequest request = new MeetingRoomStatusChangeRequest();
        request.setVersionNo(versionNo);
        request.setRoomStatus(roomStatus);
        request.setOpenStatus(openStatus);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_generatesCodeAndWritesInitialVersionAndStatusHistory() {
        when(numberGenerator.next(MeetingRoomConstants.ROOM_NUMBER_BUSINESS_TYPE, null))
                .thenReturn("GAD-MR-000042");
        when(txService.create(any(MeetingRoom.class), any(MeetingRoomVersion.class),
                any(MeetingRoomStatusHistory.class), eq(operator), eq("k"), anyString())).thenReturn(42L);

        String result = service.create(createRequest(), "k");

        assertEquals("42", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next("GAD_MEETING_ROOM", null);
        ArgumentCaptor<MeetingRoom> roomCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<MeetingRoomVersion> versionCaptor = ArgumentCaptor.forClass(MeetingRoomVersion.class);
        ArgumentCaptor<MeetingRoomStatusHistory> historyCaptor = ArgumentCaptor.forClass(MeetingRoomStatusHistory.class);
        verify(txService).create(roomCaptor.capture(), versionCaptor.capture(), historyCaptor.capture(),
                eq(operator), eq("k"), anyString());

        MeetingRoom saved = roomCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-MR-000042", saved.getRoomCode());
        assertEquals("一号会议室", saved.getRoomName());
        assertEquals("STANDARD", saved.getRoomType());
        assertEquals(10, saved.getCapacity());
        assertEquals(20, saved.getMaxCapacity());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_OPEN, saved.getOpenStatus());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_AVAILABLE, saved.getRoomStatus());
        assertEquals(1, saved.getVersionNo());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());

        MeetingRoomVersion version = versionCaptor.getValue();
        assertEquals(1, version.getVersionNo());
        assertNull(version.getBeforeSnapshot());
        assertNotNull(version.getAfterSnapshot());
        assertTrue(version.getAfterSnapshot().contains("\"roomCode\":\"GAD-MR-000042\""));
        assertTrue(version.getAfterSnapshot().contains("\"roomName\":\"一号会议室\""));
        assertTrue(version.getAfterSnapshot().contains("\"roomArea\":\"45.50\""));
        assertTrue(version.getAfterSnapshot().contains("\"versionNo\":1"));
        assertEquals(MeetingRoomConstants.DEFAULT_CREATE_REASON, version.getChangeReason());

        MeetingRoomStatusHistory history = historyCaptor.getValue();
        assertNull(history.getBeforeStatus());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_AVAILABLE, history.getAfterStatus());
        assertEquals(MeetingRoomConstants.DEFAULT_CREATE_REASON, history.getReason());
        assertEquals(MeetingRoomConstants.SOURCE_CREATE, history.getSourceType());
    }

    @Test
    void create_defaultsCapacityAndUsesCustomCreateReason() {
        when(numberGenerator.next(MeetingRoomConstants.ROOM_NUMBER_BUSINESS_TYPE, null))
                .thenReturn("GAD-MR-000043");
        when(txService.create(any(MeetingRoom.class), any(MeetingRoomVersion.class),
                any(MeetingRoomStatusHistory.class), eq(operator), eq("k"), anyString())).thenReturn(43L);
        MeetingRoomUpsertRequest request = createRequest();
        request.setCapacity(null);
        request.setMaxCapacity(null);
        request.setLayoutType(null);
        request.setChangeReason("  #####  ");

        service.create(request, "k");

        ArgumentCaptor<MeetingRoom> roomCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<MeetingRoomVersion> versionCaptor = ArgumentCaptor.forClass(MeetingRoomVersion.class);
        verify(txService).create(roomCaptor.capture(), versionCaptor.capture(),
                any(MeetingRoomStatusHistory.class), eq(operator), eq("k"), anyString());
        assertEquals(MeetingRoomConstants.DEFAULT_CAPACITY, roomCaptor.getValue().getCapacity());
        assertNull(roomCaptor.getValue().getMaxCapacity());
        assertNull(roomCaptor.getValue().getLayoutType());
        assertEquals("#####", versionCaptor.getValue().getChangeReason());
    }

    @Test
    void create_replaysIdempotentResultBeforeGeneratingCode() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(88L);

        String result = service.create(createRequest(), "k");

        assertEquals("88", result);
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsManualRoomCode() {
        MeetingRoomUpsertRequest request = createRequest();
        request.setRoomCode("GAD-MR-999999");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("不允许手工指定"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_validatesRoomType() {
        MeetingRoomUpsertRequest request = createRequest();
        request.setRoomType("HALL");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("会议室类型不正确：HALL"));
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_validatesCapacityAndMaxCapacity() {
        MeetingRoomUpsertRequest zeroCapacity = createRequest();
        zeroCapacity.setCapacity(0);
        ServiceException capacityEx = assertThrows(ServiceException.class,
                () -> service.create(zeroCapacity, "k"));
        assertTrue(capacityEx.getMessage().contains("标准容纳人数必须大于等于 1"));

        MeetingRoomUpsertRequest smallMax = createRequest();
        smallMax.setMaxCapacity(5);
        ServiceException maxEx = assertThrows(ServiceException.class, () -> service.create(smallMax, "k"));
        assertTrue(maxEx.getMessage().contains("最大容纳人数不能小于标准容纳人数"));

        MeetingRoomUpsertRequest negativeArea = createRequest();
        negativeArea.setRoomArea(new BigDecimal("-1"));
        ServiceException areaEx = assertThrows(ServiceException.class, () -> service.create(negativeArea, "k"));
        assertTrue(areaEx.getMessage().contains("会议室面积不能为负数"));

        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsInvalidOptionalLayoutTypeAndManagerIds() {
        MeetingRoomUpsertRequest badLayout = createRequest();
        badLayout.setLayoutType("CIRCLE");
        ServiceException layoutEx = assertThrows(ServiceException.class,
                () -> service.create(badLayout, "k"));
        assertTrue(layoutEx.getMessage().contains("布局类型不正确：CIRCLE"));

        MeetingRoomUpsertRequest badManager = createRequest();
        badManager.setManagerDeptId(0L);
        ServiceException managerEx = assertThrows(ServiceException.class,
                () -> service.create(badManager, "k"));
        assertTrue(managerEx.getMessage().contains("管理部门ID格式不正确"));
    }

    @Test
    void create_rejectsBlankGeneratedCode() {
        when(numberGenerator.next(MeetingRoomConstants.ROOM_NUMBER_BUSINESS_TYPE, null)).thenReturn("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("会议室编码生成失败"));
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsNonWritableCompany() {
        doThrow(new ServiceException("无权写入该公司数据"))
                .when(companyScopeResolver).assertWritable(2L, 1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("无权写入该公司数据"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_requiresCompanyId() {
        MeetingRoomUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_incrementsVersionAndBuildsBeforeAfterSnapshots() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2);
        when(roomMapper.selectById(10L)).thenReturn(current);
        MeetingRoomUpsertRequest request = createRequest();
        request.setId(10L);
        request.setVersionNo(2);
        request.setRoomName("二号会议室");
        request.setCapacity(12);
        request.setChangeReason(" 调整名称与容量 ");

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoom> patchCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<MeetingRoomVersion> versionCaptor = ArgumentCaptor.forClass(MeetingRoomVersion.class);
        verify(txService).update(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                eq(operator), eq("k"), anyString());

        MeetingRoom patch = patchCaptor.getValue();
        assertEquals("二号会议室", patch.getRoomName());
        assertEquals(12, patch.getCapacity());
        assertEquals(3, patch.getVersionNo());

        MeetingRoomVersion version = versionCaptor.getValue();
        assertEquals(3, version.getVersionNo());
        assertTrue(version.getBeforeSnapshot().contains("\"roomName\":\"一号会议室\""));
        assertTrue(version.getBeforeSnapshot().contains("\"capacity\":10"));
        assertTrue(version.getBeforeSnapshot().contains("\"versionNo\":2"));
        assertTrue(version.getAfterSnapshot().contains("\"roomName\":\"二号会议室\""));
        assertTrue(version.getAfterSnapshot().contains("\"capacity\":12"));
        assertTrue(version.getAfterSnapshot().contains("\"versionNo\":3"));
        assertEquals("调整名称与容量", version.getChangeReason());
    }

    @Test
    void update_rejectsStaleVersionWithConflict() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L,
                MeetingRoomConstants.ROOM_STATUS_AVAILABLE, MeetingRoomConstants.OPEN_STATUS_OPEN, 2));
        MeetingRoomUpsertRequest request = createRequest();
        request.setId(10L);
        request.setVersionNo(1);
        request.setChangeReason("改名");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室档案已被他人修改"));
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_requiresChangeReasonAndRejectsManualCode() {
        MeetingRoomUpsertRequest noReason = createRequest();
        noReason.setId(10L);
        noReason.setVersionNo(1);
        ServiceException reasonEx = assertThrows(ServiceException.class, () -> service.update(noReason, "k"));
        assertTrue(reasonEx.getMessage().contains("变更原因不能为空"));

        MeetingRoomUpsertRequest manualCode = createRequest();
        manualCode.setId(10L);
        manualCode.setVersionNo(1);
        manualCode.setChangeReason("改名");
        manualCode.setRoomCode("GAD-MR-1");
        ServiceException codeEx = assertThrows(ServiceException.class, () -> service.update(manualCode, "k"));
        assertTrue(codeEx.getMessage().contains("不允许手工指定"));

        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_rejectsMissingOrForeignRoom() {
        MeetingRoomUpsertRequest request = createRequest();
        request.setId(10L);
        request.setVersionNo(1);
        request.setChangeReason("改名");
        when(roomMapper.selectById(10L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(missing.getMessage().contains("会议室不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1));
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(foreign.getMessage().contains("会议室不存在或无权访问"));
        verify(companyScopeResolver, never()).assertWritable(any(), any());
    }

    @Test
    void update_replaysIdempotentResultWithoutLoadingRoom() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(1L);
        MeetingRoomUpsertRequest request = createRequest();
        request.setId(10L);
        request.setVersionNo(1);
        request.setChangeReason("改名");

        service.update(request, "k");

        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    @SuppressWarnings("unchecked")
    void changeStatus_roomStatusTransitionWritesVersionAndOneHistory() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        when(roomMapper.selectById(10L)).thenReturn(current);
        MeetingRoomStatusChangeRequest request = statusRequest(1, "MAINTENANCE", null, "设备检修");
        request.setSourceType("BOOKING");
        request.setSourceId(55L);

        service.changeStatus(1L, 10L, request, "k");

        ArgumentCaptor<MeetingRoom> patchCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<MeetingRoomVersion> versionCaptor = ArgumentCaptor.forClass(MeetingRoomVersion.class);
        ArgumentCaptor<List<MeetingRoomStatusHistory>> historiesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                historiesCaptor.capture(), eq(operator), eq("k"), anyString());

        MeetingRoom patch = patchCaptor.getValue();
        assertEquals(MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, patch.getRoomStatus());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_OPEN, patch.getOpenStatus());
        assertEquals(2, patch.getVersionNo());

        MeetingRoomVersion version = versionCaptor.getValue();
        assertEquals(2, version.getVersionNo());
        assertTrue(version.getBeforeSnapshot().contains("\"roomStatus\":\"AVAILABLE\""));
        assertTrue(version.getAfterSnapshot().contains("\"roomStatus\":\"MAINTENANCE\""));
        assertEquals("设备检修", version.getChangeReason());

        List<MeetingRoomStatusHistory> histories = historiesCaptor.getValue();
        assertEquals(1, histories.size());
        MeetingRoomStatusHistory history = histories.get(0);
        assertEquals(MeetingRoomConstants.ROOM_STATUS_AVAILABLE, history.getBeforeStatus());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, history.getAfterStatus());
        assertEquals("设备检修", history.getReason());
        assertEquals("BOOKING", history.getSourceType());
        assertEquals(55L, history.getSourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void changeStatus_bothStatusesWriteTwoHistoriesWithDefaultSources() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 3);
        when(roomMapper.selectById(10L)).thenReturn(current);
        MeetingRoomStatusChangeRequest request = statusRequest(3, "SUSPENDED", "CLOSED", "装修改造");
        request.setChangeReason(" 装修停用 ");

        service.changeStatus(1L, 10L, request, "k");

        ArgumentCaptor<MeetingRoom> patchCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<List<MeetingRoomStatusHistory>> historiesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), any(MeetingRoomVersion.class),
                historiesCaptor.capture(), eq(operator), eq("k"), anyString());

        assertEquals(MeetingRoomConstants.ROOM_STATUS_SUSPENDED, patchCaptor.getValue().getRoomStatus());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_CLOSED, patchCaptor.getValue().getOpenStatus());
        assertEquals(4, patchCaptor.getValue().getVersionNo());

        List<MeetingRoomStatusHistory> histories = historiesCaptor.getValue();
        assertEquals(2, histories.size());
        assertEquals(MeetingRoomConstants.SOURCE_ROOM_STATUS, histories.get(0).getSourceType());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_AVAILABLE, histories.get(0).getBeforeStatus());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_SUSPENDED, histories.get(0).getAfterStatus());
        assertEquals("装修停用", histories.get(0).getReason());
        assertEquals(MeetingRoomConstants.SOURCE_OPEN_STATUS, histories.get(1).getSourceType());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_OPEN, histories.get(1).getBeforeStatus());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_CLOSED, histories.get(1).getAfterStatus());
    }

    @Test
    @SuppressWarnings("unchecked")
    void changeStatus_openStatusOnlyKeepsRoomStatus() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_MAINTENANCE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        when(roomMapper.selectById(10L)).thenReturn(current);

        service.changeStatus(1L, 10L, statusRequest(1, null, "CLOSED", "临时关闭"), "k");

        ArgumentCaptor<MeetingRoom> patchCaptor = ArgumentCaptor.forClass(MeetingRoom.class);
        ArgumentCaptor<List<MeetingRoomStatusHistory>> historiesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), any(MeetingRoomVersion.class),
                historiesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, patchCaptor.getValue().getRoomStatus());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_CLOSED, patchCaptor.getValue().getOpenStatus());
        assertEquals(1, historiesCaptor.getValue().size());
        assertEquals(MeetingRoomConstants.SOURCE_OPEN_STATUS, historiesCaptor.getValue().get(0).getSourceType());
    }

    @Test
    void changeStatus_rejectsClosedTerminal() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_CLOSED,
                MeetingRoomConstants.OPEN_STATUS_CLOSED, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(1, "AVAILABLE", null, "重新启用"), "k"));

        assertTrue(ex.getMessage().contains("会议室状态不允许从 CLOSED 变更为 AVAILABLE"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1));

        ServiceException roomSame = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(1, "AVAILABLE", null, "无变化"), "k"));
        assertTrue(roomSame.getMessage().contains("会议室状态不能从 AVAILABLE 变更为 AVAILABLE"));

        ServiceException openSame = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(1, null, "OPEN", "无变化"), "k"));
        assertTrue(openSame.getMessage().contains("开放状态不能从 OPEN 变更为 OPEN"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeStatus_requiresTargetAndReason() {
        MeetingRoomStatusChangeRequest noTarget = statusRequest(1, null, null, "原因");
        ServiceException targetEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, noTarget, "k"));
        assertTrue(targetEx.getMessage().contains("至少需要指定一个目标状态"));

        MeetingRoomStatusChangeRequest noReason = statusRequest(1, "MAINTENANCE", null, "  ");
        ServiceException reasonEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, noReason, "k"));
        assertTrue(reasonEx.getMessage().contains("变更原因不能为空"));
        verify(roomMapper, never()).selectById(any());
    }

    @Test
    void changeStatus_rejectsInvalidEnumAndSourceId() {
        MeetingRoomStatusChangeRequest badRoomStatus = statusRequest(1, "BROKEN", null, "原因");
        ServiceException enumEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, badRoomStatus, "k"));
        assertTrue(enumEx.getMessage().contains("会议室状态不正确：BROKEN"));

        MeetingRoomStatusChangeRequest badOpenStatus = statusRequest(1, null, "LOCKED", "原因");
        ServiceException openEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, badOpenStatus, "k"));
        assertTrue(openEx.getMessage().contains("开放状态不正确：LOCKED"));

        MeetingRoomStatusChangeRequest badSource = statusRequest(1, "MAINTENANCE", null, "原因");
        badSource.setSourceId(0L);
        ServiceException sourceEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, badSource, "k"));
        assertTrue(sourceEx.getMessage().contains("来源业务ID格式不正确"));

        MeetingRoomStatusChangeRequest noCompany = statusRequest(1, "MAINTENANCE", null, "原因");
        ServiceException companyEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 10L, noCompany, "k"));
        assertTrue(companyEx.getMessage().contains("缺少公司ID"));
    }

    @Test
    void changeStatus_rejectsStaleVersionWithConflict() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 4));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(3, "MAINTENANCE", null, "检修"), "k"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室档案已被他人修改"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_isolatedByCompanyAndRequiresCompany() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1));

        MeetingRoomVO vo = service.detail(1L, 10L);

        assertEquals("10", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-MR-000001", vo.getRoomCode());
        assertEquals("45.50", vo.getRoomArea());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());

        ServiceException foreign = assertThrows(ServiceException.class, () -> service.detail(2L, 10L));
        assertTrue(foreign.getMessage().contains("会议室不存在或无权访问"));

        ServiceException noCompany = assertThrows(ServiceException.class, () -> service.detail(null, 10L));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));
    }

    @Test
    void versions_mapsRowsToVo() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2));
        MeetingRoomVersion version = new MeetingRoomVersion();
        version.setId(101L);
        version.setCompanyId(1L);
        version.setRoomId(10L);
        version.setVersionNo(2);
        version.setBeforeSnapshot("{\"versionNo\":1}");
        version.setAfterSnapshot("{\"versionNo\":2}");
        version.setChangeReason("改名");
        version.setOperatorId(2L);
        version.setOperatedAt(LocalDateTime.of(2026, 2, 3, 4, 5, 6));
        version.setCreatedAt(LocalDateTime.of(2026, 2, 3, 4, 5, 6));
        when(versionMapper.selectList(any())).thenReturn(List.of(version));

        List<MeetingRoomVersionVO> result = service.versions(1L, 10L);

        assertEquals(1, result.size());
        MeetingRoomVersionVO vo = result.get(0);
        assertEquals("101", vo.getId());
        assertEquals("10", vo.getRoomId());
        assertEquals(2, vo.getVersionNo());
        assertEquals("{\"versionNo\":1}", vo.getBeforeSnapshot());
        assertEquals("{\"versionNo\":2}", vo.getAfterSnapshot());
        assertEquals("改名", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-03 04:05:06", vo.getOperatedAt());
    }

    @Test
    void statusHistory_mapsRowsToVo() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_MAINTENANCE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2));
        MeetingRoomStatusHistory history = new MeetingRoomStatusHistory();
        history.setId(201L);
        history.setCompanyId(1L);
        history.setRoomId(10L);
        history.setBeforeStatus("AVAILABLE");
        history.setAfterStatus("MAINTENANCE");
        history.setReason("检修");
        history.setSourceType("ROOM_STATUS");
        history.setSourceId(55L);
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 2, 3, 4, 5, 6));
        when(statusHistoryMapper.selectList(any())).thenReturn(List.of(history));

        List<MeetingRoomStatusHistoryVO> result = service.statusHistory(1L, 10L);

        assertEquals(1, result.size());
        MeetingRoomStatusHistoryVO vo = result.get(0);
        assertEquals("201", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getRoomId());
        assertEquals("AVAILABLE", vo.getBeforeStatus());
        assertEquals("MAINTENANCE", vo.getAfterStatus());
        assertEquals("检修", vo.getReason());
        assertEquals("ROOM_STATUS", vo.getSourceType());
        assertEquals("55", vo.getSourceId());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-03 04:05:06", vo.getOperatedAt());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsRecordsAndNormalizesPaging() {
        Page<MeetingRoom> source = new Page<>(1, 10);
        source.setRecords(List.of(room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1)));
        source.setTotal(1L);
        when(roomMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomQuery query = new MeetingRoomQuery();
        query.setCompanyId(1L);
        query.setRoomType("standard");
        query.setKeyword("一号");
        query.setPageNum(0L);
        query.setPageSize(0L);

        var result = service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("GAD-MR-000001", result.getRecords().get(0).getRoomCode());
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(roomMapper).selectPage(pageCaptor.capture(), any());
        assertEquals(1L, pageCaptor.getValue().getCurrent());
        assertEquals(10L, pageCaptor.getValue().getSize());
    }

    @Test
    void page_validatesCompanyAndEnums() {
        ServiceException noCompany = assertThrows(ServiceException.class, () -> service.page(new MeetingRoomQuery()));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));

        MeetingRoomQuery badRoomType = new MeetingRoomQuery();
        badRoomType.setCompanyId(1L);
        badRoomType.setRoomType("HALL");
        ServiceException typeEx = assertThrows(ServiceException.class, () -> service.page(badRoomType));
        assertTrue(typeEx.getMessage().contains("会议室类型不正确：HALL"));

        MeetingRoomQuery badStatus = new MeetingRoomQuery();
        badStatus.setCompanyId(1L);
        badStatus.setRoomStatus("BROKEN");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertTrue(statusEx.getMessage().contains("会议室状态不正确：BROKEN"));
        verify(roomMapper, never()).selectPage(any(), any());
    }
}
