package com.bory.gad.dorm.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormBusinessHistoryMapper;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.mapper.DormMasterHistoryMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import com.bory.gad.dorm.base.service.impl.DormBedTxService;
import com.bory.gad.dorm.base.service.impl.DormBuildingTxService;
import com.bory.gad.dorm.base.service.impl.DormBusinessHistoryTxService;
import com.bory.gad.dorm.base.service.impl.DormFacilityTxService;
import com.bory.gad.dorm.base.service.impl.DormFloorTxService;
import com.bory.gad.dorm.base.service.impl.DormMasterHistoryTxService;
import com.bory.gad.dorm.base.service.impl.DormRoomTxService;
import com.bory.gad.dorm.base.service.impl.DormTypeTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 宿舍基础档案写事务守卫：插入/唯一键翻译、CAS 0 行冲突、审计/变更历史/幂等键同事务落库。 */
class DormTxGuardTest extends DormBaseGuardTestBase {

    private DormTypeMapper typeMapper;

    private DormBuildingMapper buildingMapper;

    private DormFloorMapper floorMapper;

    private DormRoomMapper roomMapper;

    private DormBedMapper bedMapper;

    private DormFacilityMapper facilityMapper;

    private IDormMasterHistoryService masterHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private DormTypeTxService typeTx;

    private DormBuildingTxService buildingTx;

    private DormFloorTxService floorTx;

    private DormRoomTxService roomTx;

    private DormBedTxService bedTx;

    private DormFacilityTxService facilityTx;

    @BeforeEach
    void setUp() {
        typeMapper = mock(DormTypeMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        floorMapper = mock(DormFloorMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        bedMapper = mock(DormBedMapper.class);
        facilityMapper = mock(DormFacilityMapper.class);
        masterHistoryService = mock(IDormMasterHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        typeTx = new DormTypeTxService(typeMapper, auditTrail, idempotencyGuard);
        buildingTx = new DormBuildingTxService(buildingMapper, masterHistoryService, auditTrail,
                idempotencyGuard);
        floorTx = new DormFloorTxService(floorMapper, masterHistoryService, auditTrail, idempotencyGuard);
        roomTx = new DormRoomTxService(roomMapper, masterHistoryService, auditTrail, idempotencyGuard);
        bedTx = new DormBedTxService(bedMapper, masterHistoryService, auditTrail, idempotencyGuard);
        facilityTx = new DormFacilityTxService(facilityMapper, masterHistoryService, auditTrail,
                idempotencyGuard);
    }

    private DormType type(long id, long companyId, String status) {
        DormType type = new DormType();
        type.setId(id);
        type.setCompanyId(companyId);
        type.setTypeCode("D-01");
        type.setTypeName("四人间");
        type.setStatus(status);
        return type;
    }

    private DormBuilding building(long id, long companyId, String status) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        building.setBuildingCode("B-01");
        building.setBuildingName("1号楼");
        building.setStatus(status);
        return building;
    }

    private DormFloor floor(long id, long buildingId, String status) {
        DormFloor floor = new DormFloor();
        floor.setId(id);
        floor.setBuildingId(buildingId);
        floor.setFloorCode("F1");
        floor.setStatus(status);
        return floor;
    }

    private DormRoom room(long id, long companyId, String status, int occupancy, int capacity) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("R101");
        room.setCapacity(capacity);
        room.setCurrentOccupancy(occupancy);
        room.setStatus(status);
        return room;
    }

    private DormBed bed(long id, long companyId, String status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setCompanyId(companyId);
        bed.setBedCode("BD-01");
        bed.setBedSequence(1);
        bed.setStatus(status);
        return bed;
    }

    private DormFacility facility(long id, long companyId, String status) {
        DormFacility facility = new DormFacility();
        facility.setId(id);
        facility.setCompanyId(companyId);
        facility.setFacilityCode("FAC-01");
        facility.setFacilityStatus(status);
        return facility;
    }

    @Test
    void typeTx_createSetsTimestampsAuditsTruncatesReasonAndRecordsIdempotency() {
        DormType type = type(0L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.insert(any(DormType.class))).thenAnswer(invocation -> {
            DormType arg = invocation.getArgument(0);
            arg.setId(100L);
            return 1;
        });
        String longReason = "r".repeat(DormBaseConstants.STATUS_LOG_REASON_MAX_LEN + 50);

        Long id = typeTx.create(type, longReason, operator, "k", "fp");

        assertEquals(100L, id);
        assertNotNull(type.getCreatedAt());
        assertNotNull(type.getUpdatedAt());
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(DormBaseConstants.BIZ_TYPE), eq(100L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormBaseConstants.STATUS_ACTIVE),
                eq(DormBaseConstants.ACTION_CREATE), eq(operator), reasonCaptor.capture());
        assertEquals(DormBaseConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        assertTrue(longReason.startsWith(reasonCaptor.getValue()));
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_TYPE, "k", "fp", 100L, 1L, 2L);
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void typeTx_createTranslatesDuplicateKey() {
        when(typeMapper.insert(any(DormType.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> typeTx.create(type(0L, 1L, DormBaseConstants.STATUS_ACTIVE), "新增", operator,
                        "k", "fp"));
        assertEquals("宿舍类型编码已存在", ex.getMessage());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void typeTx_updateAuditsAndConflictOnZeroRows() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        DormType patch = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        patch.setTypeName("六人间");
        when(typeMapper.update(isNull(), any())).thenReturn(1);

        typeTx.update(current, patch, "调整名称", operator, "k", "fp");

        verify(typeMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_TYPE, 10L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", DormBaseConstants.ACTION_UPDATE, operator, "调整名称");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_TYPE, "k", "fp", 10L, 1L, 2L);

        when(typeMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> typeTx.update(current, patch, "调整名称", operator, "k2", "fp2"));
        assertEquals("宿舍类型档案已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, times(1)).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void typeTx_transitionAuditsStatusAndRejectsZeroRows() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.update(isNull(), any())).thenReturn(1);

        typeTx.transition(current, DormBaseConstants.STATUS_INACTIVE, "停用", operator, "k", "fp");

        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_TYPE, 10L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "INACTIVE", DormBaseConstants.ACTION_STATUS, operator, "停用");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_TYPE, "k", "fp", 10L, 1L, 2L);

        when(typeMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> typeTx.transition(current, DormBaseConstants.STATUS_INACTIVE, "停用", operator,
                        "k2", "fp2"));
        assertEquals("宿舍类型档案已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void buildingTx_createWritesMasterHistoryAuditAndIdempotency() {
        DormBuilding building = building(0L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(buildingMapper.insert(any(DormBuilding.class))).thenAnswer(invocation -> {
            DormBuilding arg = invocation.getArgument(0);
            arg.setId(200L);
            return 1;
        });

        Long id = buildingTx.create(building, "{\"buildingCode\":\"B-01\"}", "创建楼栋", operator, "k",
                "fp");

        assertEquals(200L, id);
        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BUILDING, 200L,
                DormBaseConstants.CHANGE_CREATE, null, "{\"buildingCode\":\"B-01\"}", "创建楼栋", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BUILDING, 200L, StatusLog.DIM_BUSINESS,
                null, DormBaseConstants.BUILDING_STATUS_ACTIVE, DormBaseConstants.ACTION_CREATE,
                operator, "创建楼栋");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BUILDING, "k", "fp", 200L, 1L, 2L);
    }

    @Test
    void buildingTx_createTranslatesDuplicateKey() {
        when(buildingMapper.insert(any(DormBuilding.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> buildingTx.create(building(0L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE),
                        "{}", "创建楼栋", operator, "k", "fp"));
        assertEquals("楼栋编码已存在", ex.getMessage());
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void buildingTx_updateWritesHistoryAuditAndConflictOnZeroRows() {
        DormBuilding current = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        DormBuilding patch = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        patch.setBuildingName("1号楼改");
        when(buildingMapper.update(isNull(), any())).thenReturn(1);

        buildingTx.update(current, patch, "{\"buildingName\":\"1号楼\"}",
                "{\"buildingName\":\"1号楼改\"}", "改名", operator, "k", "fp");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BUILDING, 20L,
                DormBaseConstants.CHANGE_UPDATE, "{\"buildingName\":\"1号楼\"}",
                "{\"buildingName\":\"1号楼改\"}", "改名", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BUILDING, 20L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", DormBaseConstants.ACTION_UPDATE, operator, "改名");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BUILDING, "k", "fp", 20L, 1L, 2L);

        when(buildingMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> buildingTx.update(current, patch, "{}", "{}", "改名", operator, "k2", "fp2"));
        assertEquals("宿舍楼栋档案已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(masterHistoryService, times(1)).record(any(), any(), any(), any(), any(), any(), any(),
                any());
        verify(idempotencyGuard, times(1)).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void buildingTx_transitionWritesHistoryAuditAndConflictOnZeroRows() {
        DormBuilding current = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(buildingMapper.update(isNull(), any())).thenReturn(1);

        buildingTx.transition(current, DormBaseConstants.BUILDING_STATUS_CLOSED,
                "{\"status\":\"ACTIVE\"}", "{\"status\":\"CLOSED\"}", "关闭楼栋", operator, "k", "fp");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BUILDING, 20L,
                DormBaseConstants.CHANGE_STATUS, "{\"status\":\"ACTIVE\"}", "{\"status\":\"CLOSED\"}",
                "关闭楼栋", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BUILDING, 20L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "CLOSED", DormBaseConstants.ACTION_STATUS, operator, "关闭楼栋");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BUILDING, "k", "fp", 20L, 1L, 2L);

        when(buildingMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> buildingTx.transition(current, DormBaseConstants.BUILDING_STATUS_CLOSED, "{}", "{}",
                        "关闭楼栋", operator, "k2", "fp2"));
        assertEquals("宿舍楼栋档案已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(masterHistoryService, times(1)).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    void floorTx_createUsesBuildingCompanyForHistoryAuditAndIdempotency() {
        DormBuilding building = building(20L, 7L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        DormFloor floor = floor(0L, 20L, DormBaseConstants.STATUS_ACTIVE);
        when(floorMapper.insert(any(DormFloor.class))).thenAnswer(invocation -> {
            DormFloor arg = invocation.getArgument(0);
            arg.setId(300L);
            return 1;
        });

        Long id = floorTx.create(building, floor, "{\"floorCode\":\"F1\"}", "新增楼层", operator, "k",
                "fp");

        assertEquals(300L, id);
        verify(masterHistoryService).record(7L, DormBaseConstants.OBJECT_FLOOR, 300L,
                DormBaseConstants.CHANGE_CREATE, null, "{\"floorCode\":\"F1\"}", "新增楼层", 2L);
        verify(auditTrail).logStatus(7L, DormBaseConstants.BIZ_FLOOR, 300L, StatusLog.DIM_BUSINESS,
                null, DormBaseConstants.STATUS_ACTIVE, DormBaseConstants.ACTION_CREATE, operator,
                "新增楼层");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FLOOR, "k", "fp", 300L, 7L, 2L);
    }

    @Test
    void floorTx_createTranslatesDuplicateKey() {
        DormBuilding building = building(20L, 7L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(floorMapper.insert(any(DormFloor.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> floorTx.create(building, floor(0L, 20L, DormBaseConstants.STATUS_ACTIVE), "{}",
                        "新增楼层", operator, "k", "fp"));
        assertEquals("楼层编码或序号已存在", ex.getMessage());
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    void floorTx_updateAndTransitionWriteHistoryWithBuildingCompany() {
        DormBuilding building = building(20L, 7L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        DormFloor current = floor(300L, 20L, DormBaseConstants.STATUS_ACTIVE);
        DormFloor patch = floor(300L, 20L, DormBaseConstants.STATUS_ACTIVE);
        patch.setFloorName("二层");
        when(floorMapper.update(isNull(), any())).thenReturn(1);

        floorTx.update(building, current, patch, "{\"floorName\":\"一层\"}", "{\"floorName\":\"二层\"}",
                "改楼层", operator, "k", "fp");

        verify(masterHistoryService).record(7L, DormBaseConstants.OBJECT_FLOOR, 300L,
                DormBaseConstants.CHANGE_UPDATE, "{\"floorName\":\"一层\"}", "{\"floorName\":\"二层\"}",
                "改楼层", 2L);
        verify(auditTrail).logStatus(7L, DormBaseConstants.BIZ_FLOOR, 300L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", DormBaseConstants.ACTION_UPDATE, operator, "改楼层");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FLOOR, "k", "fp", 300L, 7L, 2L);

        when(floorMapper.update(isNull(), any())).thenReturn(0);
        ServiceException updateConflict = assertThrows(ServiceException.class,
                () -> floorTx.update(building, current, patch, "{}", "{}", "改楼层", operator, "k2",
                        "fp2"));
        assertEquals("宿舍楼层档案已被他人修改或删除，请刷新后重试", updateConflict.getMessage());

        when(floorMapper.update(isNull(), any())).thenReturn(1);
        floorTx.transition(building, current, DormBaseConstants.STATUS_INACTIVE,
                "{\"status\":\"ACTIVE\"}", "{\"status\":\"INACTIVE\"}", "停用楼层", operator, "k3",
                "fp3");

        verify(masterHistoryService).record(7L, DormBaseConstants.OBJECT_FLOOR, 300L,
                DormBaseConstants.CHANGE_STATUS, "{\"status\":\"ACTIVE\"}",
                "{\"status\":\"INACTIVE\"}", "停用楼层", 2L);
        verify(auditTrail).logStatus(7L, DormBaseConstants.BIZ_FLOOR, 300L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "INACTIVE", DormBaseConstants.ACTION_STATUS, operator, "停用楼层");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FLOOR, "k3", "fp3", 300L, 7L, 2L);

        when(floorMapper.update(isNull(), any())).thenReturn(0);
        ServiceException transitionConflict = assertThrows(ServiceException.class,
                () -> floorTx.transition(building, current, DormBaseConstants.STATUS_INACTIVE, "{}", "{}",
                        "停用楼层", operator, "k4", "fp4"));
        assertEquals("宿舍楼层档案已被他人修改或删除，请刷新后重试", transitionConflict.getMessage());
    }

    @Test
    void roomTx_createWritesHistoryAuditAndTranslatesDuplicateKey() {
        DormRoom room = room(0L, 1L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4);
        when(roomMapper.insert(any(DormRoom.class))).thenAnswer(invocation -> {
            DormRoom arg = invocation.getArgument(0);
            arg.setId(50L);
            return 1;
        });

        Long id = roomTx.create(room, "{\"roomCode\":\"R101\"}", "新增房间", operator, "k", "fp");

        assertEquals(50L, id);
        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_ROOM, 50L,
                DormBaseConstants.CHANGE_CREATE, null, "{\"roomCode\":\"R101\"}", "新增房间", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_ROOM, 50L, StatusLog.DIM_BUSINESS, null,
                DormBaseConstants.ROOM_STATUS_AVAILABLE, DormBaseConstants.ACTION_CREATE, operator,
                "新增房间");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_ROOM, "k", "fp", 50L, 1L, 2L);
    }

    @Test
    void roomTx_createTranslatesDuplicateKey() {
        when(roomMapper.insert(any(DormRoom.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> roomTx.create(room(0L, 1L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 0, 4), "{}",
                        "新增房间", operator, "k", "fp"));
        assertEquals("房间编码已存在", ex.getMessage());
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    void roomTx_updateAndTransitionWriteHistoryAuditAndConflict() {
        DormRoom current = room(50L, 1L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 4);
        DormRoom patch = room(50L, 1L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 5);
        when(roomMapper.update(isNull(), any())).thenReturn(1);

        roomTx.update(current, patch, "{\"capacity\":4}", "{\"capacity\":5}", "扩容", operator, "k",
                "fp");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_ROOM, 50L,
                DormBaseConstants.CHANGE_UPDATE, "{\"capacity\":4}", "{\"capacity\":5}", "扩容", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_ROOM, 50L, StatusLog.DIM_BUSINESS,
                "AVAILABLE", "AVAILABLE", DormBaseConstants.ACTION_UPDATE, operator, "扩容");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_ROOM, "k", "fp", 50L, 1L, 2L);

        when(roomMapper.update(isNull(), any())).thenReturn(0);
        ServiceException updateConflict = assertThrows(ServiceException.class,
                () -> roomTx.update(current, patch, "{}", "{}", "扩容", operator, "k2", "fp2"));
        assertEquals("宿舍房间档案已被他人修改或删除，请刷新后重试", updateConflict.getMessage());

        when(roomMapper.update(isNull(), any())).thenReturn(1);
        roomTx.transition(current, DormBaseConstants.ROOM_STATUS_MAINTENANCE,
                "{\"status\":\"AVAILABLE\"}", "{\"status\":\"MAINTENANCE\"}", "维修", operator, "k3",
                "fp3");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_ROOM, 50L,
                DormBaseConstants.CHANGE_STATUS, "{\"status\":\"AVAILABLE\"}",
                "{\"status\":\"MAINTENANCE\"}", "维修", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_ROOM, 50L, StatusLog.DIM_BUSINESS,
                "AVAILABLE", "MAINTENANCE", DormBaseConstants.ACTION_STATUS, operator, "维修");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_ROOM, "k3", "fp3", 50L, 1L, 2L);

        when(roomMapper.update(isNull(), any())).thenReturn(0);
        ServiceException transitionConflict = assertThrows(ServiceException.class,
                () -> roomTx.transition(current, DormBaseConstants.ROOM_STATUS_MAINTENANCE, "{}", "{}",
                        "维修", operator, "k4", "fp4"));
        assertEquals("宿舍房间档案已被他人修改或删除，请刷新后重试", transitionConflict.getMessage());
    }

    @Test
    void bedTx_createUpdateTransitionWriteHistoryAuditAndConflict() {
        DormBed bed = bed(0L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(bedMapper.insert(any(DormBed.class))).thenAnswer(invocation -> {
            DormBed arg = invocation.getArgument(0);
            arg.setId(60L);
            return 1;
        });

        Long id = bedTx.create(bed, "{\"bedCode\":\"BD-01\"}", "新增床位", operator, "k", "fp");

        assertEquals(60L, id);
        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BED, 60L,
                DormBaseConstants.CHANGE_CREATE, null, "{\"bedCode\":\"BD-01\"}", "新增床位", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BED, 60L, StatusLog.DIM_BUSINESS, null,
                DormBaseConstants.BED_STATUS_AVAILABLE, DormBaseConstants.ACTION_CREATE, operator,
                "新增床位");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BED, "k", "fp", 60L, 1L, 2L);

        DormBed current = bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        DormBed patch = bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        patch.setBedCode("BD-02");
        when(bedMapper.update(isNull(), any())).thenReturn(1);

        bedTx.update(current, patch, "{\"bedCode\":\"BD-01\"}", "{\"bedCode\":\"BD-02\"}", "改编码",
                operator, "k2", "fp2");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BED, 60L,
                DormBaseConstants.CHANGE_UPDATE, "{\"bedCode\":\"BD-01\"}", "{\"bedCode\":\"BD-02\"}",
                "改编码", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BED, 60L, StatusLog.DIM_BUSINESS,
                "AVAILABLE", "AVAILABLE", DormBaseConstants.ACTION_UPDATE, operator, "改编码");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BED, "k2", "fp2", 60L, 1L, 2L);

        bedTx.transition(current, DormBaseConstants.BED_STATUS_MAINTENANCE,
                "{\"status\":\"AVAILABLE\"}", "{\"status\":\"MAINTENANCE\"}", "床位维修", operator, "k3",
                "fp3");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_BED, 60L,
                DormBaseConstants.CHANGE_STATUS, "{\"status\":\"AVAILABLE\"}",
                "{\"status\":\"MAINTENANCE\"}", "床位维修", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_BED, 60L, StatusLog.DIM_BUSINESS,
                "AVAILABLE", "MAINTENANCE", DormBaseConstants.ACTION_STATUS, operator, "床位维修");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_BED, "k3", "fp3", 60L, 1L, 2L);

        when(bedMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> bedTx.update(current, patch, "{}", "{}", "改编码", operator, "k4", "fp4"));
        assertEquals("宿舍床位档案已被他人修改或删除，请刷新后重试", conflict.getMessage());
        ServiceException transitionConflict = assertThrows(ServiceException.class,
                () -> bedTx.transition(current, DormBaseConstants.BED_STATUS_MAINTENANCE, "{}", "{}",
                        "床位维修", operator, "k5", "fp5"));
        assertEquals("宿舍床位档案已被他人修改或删除，请刷新后重试", transitionConflict.getMessage());
    }

    @Test
    void bedTx_createTranslatesDuplicateKey() {
        when(bedMapper.insert(any(DormBed.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> bedTx.create(bed(0L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE), "{}", "新增床位",
                        operator, "k", "fp"));
        assertEquals("床位编码或序号已存在", ex.getMessage());
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    void facilityTx_createUpdateTransitionWriteHistoryAuditAndConflict() {
        DormFacility facility = facility(0L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL);
        when(facilityMapper.insert(any(DormFacility.class))).thenAnswer(invocation -> {
            DormFacility arg = invocation.getArgument(0);
            arg.setId(70L);
            return 1;
        });

        Long id = facilityTx.create(facility, "{\"facilityCode\":\"FAC-01\"}", "新增设施", operator, "k",
                "fp");

        assertEquals(70L, id);
        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_FACILITY, 70L,
                DormBaseConstants.CHANGE_CREATE, null, "{\"facilityCode\":\"FAC-01\"}", "新增设施", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_FACILITY, 70L, StatusLog.DIM_BUSINESS,
                null, DormBaseConstants.FACILITY_STATUS_NORMAL, DormBaseConstants.ACTION_CREATE,
                operator, "新增设施");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FACILITY, "k", "fp", 70L, 1L, 2L);

        DormFacility current = facility(70L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL);
        DormFacility patch = facility(70L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL);
        patch.setFacilityName("空调改");
        when(facilityMapper.update(isNull(), any())).thenReturn(1);

        facilityTx.update(current, patch, "{\"facilityName\":\"空调\"}",
                "{\"facilityName\":\"空调改\"}", "改设施", operator, "k2", "fp2");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_FACILITY, 70L,
                DormBaseConstants.CHANGE_UPDATE, "{\"facilityName\":\"空调\"}",
                "{\"facilityName\":\"空调改\"}", "改设施", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_FACILITY, 70L, StatusLog.DIM_BUSINESS,
                "NORMAL", "NORMAL", DormBaseConstants.ACTION_UPDATE, operator, "改设施");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FACILITY, "k2", "fp2", 70L, 1L, 2L);

        facilityTx.transition(current, DormBaseConstants.FACILITY_STATUS_FAULTY,
                "{\"facilityStatus\":\"NORMAL\"}", "{\"facilityStatus\":\"FAULTY\"}", "故障", operator,
                "k3", "fp3");

        verify(masterHistoryService).record(1L, DormBaseConstants.OBJECT_FACILITY, 70L,
                DormBaseConstants.CHANGE_STATUS, "{\"facilityStatus\":\"NORMAL\"}",
                "{\"facilityStatus\":\"FAULTY\"}", "故障", 2L);
        verify(auditTrail).logStatus(1L, DormBaseConstants.BIZ_FACILITY, 70L, StatusLog.DIM_BUSINESS,
                "NORMAL", "FAULTY", DormBaseConstants.ACTION_STATUS, operator, "故障");
        verify(idempotencyGuard).record(DormBaseConstants.BIZ_FACILITY, "k3", "fp3", 70L, 1L, 2L);

        when(facilityMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> facilityTx.update(current, patch, "{}", "{}", "改设施", operator, "k4", "fp4"));
        assertEquals("宿舍设施档案已被他人修改或删除，请刷新后重试", conflict.getMessage());
        ServiceException transitionConflict = assertThrows(ServiceException.class,
                () -> facilityTx.transition(current, DormBaseConstants.FACILITY_STATUS_FAULTY, "{}", "{}",
                        "故障", operator, "k5", "fp5"));
        assertEquals("宿舍设施档案已被他人修改或删除，请刷新后重试", transitionConflict.getMessage());
    }

    @Test
    void facilityTx_createTranslatesDuplicateKey() {
        when(facilityMapper.insert(any(DormFacility.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> facilityTx.create(facility(0L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL), "{}",
                        "新增设施", operator, "k", "fp"));
        assertEquals("设施编码已存在", ex.getMessage());
        verify(masterHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    void historyTx_servicesStampTimestampsAndInsert() {
        DormMasterHistoryMapper masterHistoryMapper = mock(DormMasterHistoryMapper.class);
        when(masterHistoryMapper.insert(any(DormMasterHistory.class))).thenAnswer(invocation -> {
            DormMasterHistory arg = invocation.getArgument(0);
            arg.setId(900L);
            return 1;
        });
        DormMasterHistoryTxService masterTx = new DormMasterHistoryTxService(masterHistoryMapper);
        DormMasterHistory masterHistory = new DormMasterHistory();
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        Long masterId = masterTx.createHistory(masterHistory);
        assertEquals(900L, masterId);
        assertNotNull(masterHistory.getOperatedAt());
        assertNotNull(masterHistory.getCreatedAt());
        assertTrue(masterHistory.getOperatedAt().isAfter(before));
        verify(masterHistoryMapper).insert(masterHistory);

        DormBusinessHistoryMapper businessHistoryMapper = mock(DormBusinessHistoryMapper.class);
        when(businessHistoryMapper.insert(any(DormBusinessHistory.class))).thenAnswer(invocation -> {
            DormBusinessHistory arg = invocation.getArgument(0);
            arg.setId(901L);
            return 1;
        });
        DormBusinessHistoryTxService businessTx = new DormBusinessHistoryTxService(businessHistoryMapper);
        DormBusinessHistory businessHistory = new DormBusinessHistory();
        Long businessId = businessTx.createHistory(businessHistory);
        assertEquals(901L, businessId);
        assertNotNull(businessHistory.getOperatedAt());
        assertNotNull(businessHistory.getCreatedAt());
        assertTrue(businessHistory.getOperatedAt().isAfter(before));
        verify(businessHistoryMapper).insert(businessHistory);
    }
}
