package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.dto.DormRoomQuery;
import com.bory.gad.dorm.base.dto.DormRoomStatusRequest;
import com.bory.gad.dorm.base.dto.DormRoomUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.base.service.impl.DormRoomServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormRoomTxService;
import com.bory.gad.dorm.base.vo.DormRoomVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 房间档案守卫：入住人数/状态由系统维护、FULL 禁人工、在住禁关停、楼栋/楼层/类型引用校验与前后快照。 */
class DormRoomGuardTest extends DormBaseGuardTestBase {

    private DormRoomTxService txService;

    private DormRoomMapper roomMapper;

    private DormBuildingMapper buildingMapper;

    private DormFloorMapper floorMapper;

    private DormTypeMapper typeMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormRoomServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormRoomTxService.class);
        roomMapper = mock(DormRoomMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        floorMapper = mock(DormFloorMapper.class);
        typeMapper = mock(DormTypeMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormRoomServiceImpl(txService, roomMapper, buildingMapper, floorMapper, typeMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormRoomUpsertRequest createRequest() {
        DormRoomUpsertRequest request = new DormRoomUpsertRequest();
        request.setCompanyId(1L);
        request.setBuildingId(20L);
        request.setFloorId(30L);
        request.setRoomCode(" R101 ");
        request.setRoomName(" 101 ");
        request.setRoomTypeId(40L);
        request.setLocationId(100L);
        request.setCapacity(4);
        request.setRoomArea(new BigDecimal("20.5"));
        request.setMonthlyRent(new BigDecimal("500"));
        request.setMonthlyServiceFee(new BigDecimal("50"));
        request.setFacilities("{\"ac\":1}");
        request.setManagerEmployeeId(2L);
        return request;
    }

    private DormBuilding building(long id, long companyId, String status) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        building.setStatus(status);
        return building;
    }

    private DormFloor floor(long id, long buildingId) {
        DormFloor floor = new DormFloor();
        floor.setId(id);
        floor.setBuildingId(buildingId);
        floor.setStatus(DormBaseConstants.STATUS_ACTIVE);
        return floor;
    }

    private DormType type(long id, long companyId) {
        DormType type = new DormType();
        type.setId(id);
        type.setCompanyId(companyId);
        type.setStatus(DormBaseConstants.STATUS_ACTIVE);
        return type;
    }

    private DormRoom room(long id, long companyId, long buildingId, String status, int occupancy, int capacity) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setFloorId(30L);
        room.setRoomCode("R101");
        room.setRoomName("101");
        room.setRoomTypeId(40L);
        room.setLocationId(100L);
        room.setGenderPolicy(DormBaseConstants.GENDER_UNRESTRICTED);
        room.setCapacity(capacity);
        room.setCurrentOccupancy(occupancy);
        room.setRoomArea(new BigDecimal("20.50"));
        room.setMonthlyRent(new BigDecimal("500.00"));
        room.setMonthlyServiceFee(new BigDecimal("50.00"));
        room.setFacilities("{\"ac\":1}");
        room.setManagerEmployeeId(2L);
        room.setStatus(status);
        room.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        room.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return room;
    }

    @Test
    void create_forcesOccupancyZeroAvailableAndPassesSnapshot() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(floorMapper.selectById(30L)).thenReturn(floor(30L, 20L));
        when(typeMapper.selectById(40L)).thenReturn(type(40L, 1L));
        when(roomMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(DormRoom.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(51L);

        String result = service.create(createRequest(), "k");

        assertEquals("51", result);
        ArgumentCaptor<DormRoom> roomCaptor = ArgumentCaptor.forClass(DormRoom.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(roomCaptor.capture(), jsonCaptor.capture(), reasonCaptor.capture(),
                eq(operator), eq("k"), anyString());
        DormRoom saved = roomCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(20L, saved.getBuildingId());
        assertEquals("R101", saved.getRoomCode());
        assertEquals("101", saved.getRoomName());
        assertEquals(DormBaseConstants.GENDER_UNRESTRICTED, saved.getGenderPolicy());
        assertEquals(4, saved.getCapacity());
        assertEquals(0, saved.getCurrentOccupancy());
        assertEquals(DormBaseConstants.ROOM_STATUS_AVAILABLE, saved.getStatus());
        assertEquals("{\"ac\":1}", saved.getFacilities());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        assertTrue(jsonCaptor.getValue().contains("\"roomCode\":\"R101\""));
        assertTrue(jsonCaptor.getValue().contains("\"currentOccupancy\":0"));
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"AVAILABLE\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_rejectsValidationErrors() {
        DormRoomUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        DormRoomUpsertRequest noBuilding = createRequest();
        noBuilding.setBuildingId(null);
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noBuilding, "k")).getMessage());

        DormRoomUpsertRequest badFloor = createRequest();
        badFloor.setFloorId(0L);
        assertEquals("楼层ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badFloor, "k")).getMessage());

        DormRoomUpsertRequest blankCode = createRequest();
        blankCode.setRoomCode(" ");
        assertEquals("房间编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormRoomUpsertRequest blankName = createRequest();
        blankName.setRoomName(null);
        assertEquals("房间名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormRoomUpsertRequest badTypeId = createRequest();
        badTypeId.setRoomTypeId(0L);
        assertEquals("宿舍类型ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badTypeId, "k")).getMessage());

        DormRoomUpsertRequest badGender = createRequest();
        badGender.setGenderPolicy("ANY");
        assertEquals("性别策略不正确：ANY", assertThrows(ServiceException.class,
                () -> service.create(badGender, "k")).getMessage());

        DormRoomUpsertRequest noCapacity = createRequest();
        noCapacity.setCapacity(null);
        assertEquals("房间容纳人数不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCapacity, "k")).getMessage());

        DormRoomUpsertRequest zeroCapacity = createRequest();
        zeroCapacity.setCapacity(0);
        assertEquals("房间容纳人数必须大于等于 1", assertThrows(ServiceException.class,
                () -> service.create(zeroCapacity, "k")).getMessage());

        DormRoomUpsertRequest negativeArea = createRequest();
        negativeArea.setRoomArea(new BigDecimal("-1"));
        assertEquals("房间面积不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeArea, "k")).getMessage());

        DormRoomUpsertRequest negativeRent = createRequest();
        negativeRent.setMonthlyRent(new BigDecimal("-1"));
        assertEquals("月租金不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeRent, "k")).getMessage());

        DormRoomUpsertRequest badFacilities = createRequest();
        badFacilities.setFacilities("{bad");
        assertEquals("房间设施必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> service.create(badFacilities, "k")).getMessage());

        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsBuildingRefsAndDuplicateCode() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许新增房间", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(floorMapper.selectById(30L)).thenReturn(floor(30L, 29L));
        assertEquals("楼层不存在或不属于该楼栋", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(floorMapper.selectById(30L)).thenReturn(floor(30L, 20L));
        when(typeMapper.selectById(40L)).thenReturn(type(40L, 2L));
        assertEquals("宿舍类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(typeMapper.selectById(40L)).thenReturn(type(40L, 1L));
        when(roomMapper.selectCount(any())).thenReturn(1L);
        assertEquals("房间编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_replayReturnsExistingIdBeforeReferenceChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(51L);
        assertEquals("51", service.create(createRequest(), "k"));
        verify(buildingMapper, never()).selectById(any());
        verify(roomMapper, never()).selectCount(any());
    }

    @Test
    void update_rejectsCrossCompanyBuildingChangeClosedAndOccupancy() {
        DormRoom active = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4);
        DormRoomUpsertRequest request = createRequest();
        request.setId(50L);

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 2L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(active);
        request.setBuildingId(21L);
        assertEquals("房间所属楼栋不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setBuildingId(null);
        request.setFloorId(null);
        request.setRoomTypeId(null);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许修改房间", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_CLOSED, 0, 4));
        assertEquals("已关闭房间不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 3, 4));
        request.setCapacity(2);
        assertEquals("房间容纳人数不能小于当前入住人数", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(active);
        request.setCapacity(4);
        when(roomMapper.selectCount(any())).thenReturn(1L);
        assertEquals("房间编码已存在", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_successPreservesOccupancyAndPassesSnapshots() {
        DormRoom current = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 4);
        when(roomMapper.selectById(50L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(floorMapper.selectById(30L)).thenReturn(floor(30L, 20L));
        when(typeMapper.selectById(40L)).thenReturn(type(40L, 1L));
        DormRoomUpsertRequest request = createRequest();
        request.setId(50L);
        request.setBuildingId(null);
        request.setCapacity(5);
        request.setRoomName("101改");

        service.update(request, "k");

        ArgumentCaptor<DormRoom> afterCaptor = ArgumentCaptor.forClass(DormRoom.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), afterCaptor.capture(), beforeJsonCaptor.capture(),
                afterJsonCaptor.capture(), eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator),
                eq("k"), anyString());
        DormRoom after = afterCaptor.getValue();
        assertEquals(2, after.getCurrentOccupancy());
        assertEquals(DormBaseConstants.ROOM_STATUS_AVAILABLE, after.getStatus());
        assertEquals(5, after.getCapacity());
        assertEquals("101改", after.getRoomName());
        assertTrue(beforeJsonCaptor.getValue().contains("\"capacity\":4"));
        assertTrue(afterJsonCaptor.getValue().contains("\"capacity\":5"));
        assertTrue(afterJsonCaptor.getValue().contains("\"roomName\":\"101改\""));
    }

    @Test
    void update_replaySkipsChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(50L);
        DormRoomUpsertRequest request = createRequest();
        request.setId(50L);
        service.update(request, "k");
        verify(roomMapper, never()).selectById(any());
        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void changeStatus_successPassesSnapshotsAndReason() {
        DormRoom current = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_MAINTENANCE, 0, 4);
        when(roomMapper.selectById(50L)).thenReturn(current);
        DormRoomStatusRequest request = new DormRoomStatusRequest();
        request.setTargetStatus("available");
        request.setReason("维修完成");

        service.changeStatus(1L, 50L, request, "k");

        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(DormBaseConstants.ROOM_STATUS_AVAILABLE),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(), eq("维修完成"), eq(operator),
                eq("k"), anyString());
        assertTrue(beforeJsonCaptor.getValue().contains("\"status\":\"MAINTENANCE\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"status\":\"AVAILABLE\""));
    }

    @Test
    void changeStatus_enforcesFullOccupancyAndMatrixRules() {
        DormRoomStatusRequest targetFull = new DormRoomStatusRequest();
        targetFull.setTargetStatus("FULL");
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4));
        assertEquals("房间状态 FULL 由入住业务自动维护，不允许人工设置", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetFull, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_FULL, 4, 4));
        DormRoomStatusRequest targetAvailable = new DormRoomStatusRequest();
        targetAvailable.setTargetStatus("AVAILABLE");
        assertEquals("房间状态 FULL 由入住业务维护，不允许人工变更", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetAvailable, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 1, 4));
        DormRoomStatusRequest targetMaintenance = new DormRoomStatusRequest();
        targetMaintenance.setTargetStatus("MAINTENANCE");
        assertEquals("房间仍有在住人员，不允许变更为 MAINTENANCE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetMaintenance, "k")).getMessage());

        DormRoomStatusRequest targetClosed = new DormRoomStatusRequest();
        targetClosed.setTargetStatus("CLOSED");
        assertEquals("房间仍有在住人员，不允许变更为 CLOSED", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetClosed, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_SUSPENDED, 4, 4));
        assertEquals("房间已满，不允许变更为 AVAILABLE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetAvailable, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4));
        assertEquals("房间状态不能从 AVAILABLE 变更为 AVAILABLE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetAvailable, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_CLOSED, 0, 4));
        assertEquals("房间状态不允许从 CLOSED 变更为 AVAILABLE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, targetAvailable, "k")).getMessage());

        DormRoomStatusRequest invalid = new DormRoomStatusRequest();
        invalid.setTargetStatus("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 50L, invalid, "k")).getMessage());

        verify(txService, never()).transition(any(), anyString(), anyString(), anyString(), anyString(),
                any(), anyString(), anyString());
    }

    @Test
    void changeStatus_replaySkips() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(50L);
        DormRoomStatusRequest request = new DormRoomStatusRequest();
        request.setTargetStatus("SUSPENDED");
        service.changeStatus(1L, 50L, request, "k");
        verify(roomMapper, never()).selectById(any());
    }

    @Test
    void detail_isolatesByCompanyAndFormatsVo() {
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 4));
        DormRoomVO vo = service.detail(1L, 50L);
        assertEquals("50", vo.getId());
        assertEquals("20", vo.getBuildingId());
        assertEquals("30", vo.getFloorId());
        assertEquals("40", vo.getRoomTypeId());
        assertEquals(2, vo.getCurrentOccupancy());
        assertEquals("20.50", vo.getRoomArea());
        assertEquals("500.00", vo.getMonthlyRent());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 50L)).getMessage());
        assertEquals("房间ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormRoomQuery missingCompany = new DormRoomQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormRoomQuery query = new DormRoomQuery();
        query.setCompanyId(1L);
        query.setBuildingId(20L);
        query.setFloorId(30L);
        query.setRoomTypeId(40L);
        query.setGenderPolicy("unrestricted");
        query.setStatus("available");
        query.setKeyword("R101");
        Page<DormRoom> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 4)));
        when(roomMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals("50", result.getRecords().get(0).getId());
    }

    @Test
    void create_missingIdempotencyKeyRejected() {
        when(idempotencyGuard.requireKey("missing"))
                .thenThrow(new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "missing"));
        assertTrue(ex.getMessage().contains("缺少幂等键"));
        verify(buildingMapper, never()).selectById(any());
    }
}
