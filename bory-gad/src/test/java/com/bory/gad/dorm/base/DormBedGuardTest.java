package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.dto.DormBedQuery;
import com.bory.gad.dorm.base.dto.DormBedStatusRequest;
import com.bory.gad.dorm.base.dto.DormBedUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.impl.DormBedServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormBedTxService;
import com.bory.gad.dorm.base.vo.DormBedVO;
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

/** 床位档案守卫：编码公司内唯一、序号房间内唯一、楼栋/房间不可改且归属一致、OCCUPIED/RESERVED 禁人工。 */
class DormBedGuardTest extends DormBaseGuardTestBase {

    private DormBedTxService txService;

    private DormBedMapper bedMapper;

    private DormRoomMapper roomMapper;

    private DormBuildingMapper buildingMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormBedServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormBedTxService.class);
        bedMapper = mock(DormBedMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormBedServiceImpl(txService, bedMapper, roomMapper, buildingMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormBedUpsertRequest createRequest() {
        DormBedUpsertRequest request = new DormBedUpsertRequest();
        request.setCompanyId(1L);
        request.setBuildingId(20L);
        request.setRoomId(50L);
        request.setBedCode(" BD-01 ");
        request.setBedName(" 1号床 ");
        request.setBedSequence(1);
        request.setMonthlyRent(new BigDecimal("100"));
        request.setMonthlyServiceFee(new BigDecimal("20"));
        return request;
    }

    private DormBuilding building(long id, long companyId, String status) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        building.setStatus(status);
        return building;
    }

    private DormRoom room(long id, long companyId, long buildingId, String status) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setStatus(status);
        return room;
    }

    private DormBed bed(long id, long companyId, String status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setCompanyId(companyId);
        bed.setBuildingId(20L);
        bed.setRoomId(50L);
        bed.setBedCode("BD-01");
        bed.setBedName("1号床");
        bed.setBedSequence(1);
        bed.setMonthlyRent(new BigDecimal("100.00"));
        bed.setMonthlyServiceFee(new BigDecimal("20.00"));
        bed.setStatus(status);
        bed.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        bed.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return bed;
    }

    @Test
    void create_forcesAvailableAndPassesSnapshot() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(bedMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(DormBed.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(61L);

        String result = service.create(createRequest(), "k");

        assertEquals("61", result);
        ArgumentCaptor<DormBed> bedCaptor = ArgumentCaptor.forClass(DormBed.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(bedCaptor.capture(), jsonCaptor.capture(), reasonCaptor.capture(),
                eq(operator), eq("k"), anyString());
        DormBed saved = bedCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(20L, saved.getBuildingId());
        assertEquals(50L, saved.getRoomId());
        assertEquals("BD-01", saved.getBedCode());
        assertEquals("1号床", saved.getBedName());
        assertEquals(1, saved.getBedSequence());
        assertEquals(DormBaseConstants.BED_STATUS_AVAILABLE, saved.getStatus());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        assertTrue(jsonCaptor.getValue().contains("\"bedCode\":\"BD-01\""));
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"AVAILABLE\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_rejectsValidationErrors() {
        DormBedUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        DormBedUpsertRequest noBuilding = createRequest();
        noBuilding.setBuildingId(null);
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noBuilding, "k")).getMessage());

        DormBedUpsertRequest noRoom = createRequest();
        noRoom.setRoomId(null);
        assertEquals("房间ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noRoom, "k")).getMessage());

        DormBedUpsertRequest blankCode = createRequest();
        blankCode.setBedCode(" ");
        assertEquals("床位编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormBedUpsertRequest noSequence = createRequest();
        noSequence.setBedSequence(null);
        assertEquals("床位序号不能为空", assertThrows(ServiceException.class,
                () -> service.create(noSequence, "k")).getMessage());

        DormBedUpsertRequest zeroSequence = createRequest();
        zeroSequence.setBedSequence(0);
        assertEquals("床位序号必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(zeroSequence, "k")).getMessage());

        DormBedUpsertRequest negativeRent = createRequest();
        negativeRent.setMonthlyRent(new BigDecimal("-1"));
        assertEquals("月租金不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeRent, "k")).getMessage());

        DormBedUpsertRequest negativeFee = createRequest();
        negativeFee.setMonthlyServiceFee(new BigDecimal("-1"));
        assertEquals("月服务费不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeFee, "k")).getMessage());

        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsBadRefsClosedParentsAndDuplicates() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 2L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 21L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("房间不属于所选楼栋", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许新增床位", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_CLOSED));
        assertEquals("已关闭房间不允许新增床位", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(bedMapper.selectCount(any())).thenReturn(1L);
        assertEquals("床位编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(bedMapper.selectCount(any())).thenReturn(0L, 1L);
        assertEquals("床位序号已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_replayReturnsExistingIdBeforeRefChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(61L);
        assertEquals("61", service.create(createRequest(), "k"));
        verify(buildingMapper, never()).selectById(any());
        verify(bedMapper, never()).selectCount(any());
    }

    @Test
    void update_successPassesBeforeAfterSnapshots() {
        DormBed current = bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(bedMapper.selectById(60L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(bedMapper.selectCount(any())).thenReturn(0L);
        DormBedUpsertRequest request = createRequest();
        request.setId(60L);
        request.setBuildingId(null);
        request.setRoomId(null);
        request.setBedCode("BD-02");
        request.setBedSequence(2);

        service.update(request, "k");

        ArgumentCaptor<DormBed> afterCaptor = ArgumentCaptor.forClass(DormBed.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), afterCaptor.capture(), beforeJsonCaptor.capture(),
                afterJsonCaptor.capture(), eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator),
                eq("k"), anyString());
        DormBed after = afterCaptor.getValue();
        assertEquals("BD-02", after.getBedCode());
        assertEquals(2, after.getBedSequence());
        assertTrue(beforeJsonCaptor.getValue().contains("\"bedCode\":\"BD-01\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"bedCode\":\"BD-02\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"bedSequence\":2"));
    }

    @Test
    void update_rejectsCrossCompanyParentChangesClosedParentsAndDuplicates() {
        DormBed active = bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        DormBedUpsertRequest request = createRequest();
        request.setId(60L);

        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 2L, DormBaseConstants.BED_STATUS_AVAILABLE));
        assertEquals("床位不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(bedMapper.selectById(60L)).thenReturn(active);
        request.setBuildingId(21L);
        assertEquals("床位所属楼栋不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setBuildingId(null);
        request.setRoomId(51L);
        assertEquals("床位所属房间不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setRoomId(null);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("已关闭楼栋不允许修改床位", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_CLOSED));
        assertEquals("已关闭房间不允许修改床位", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 21L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("房间不属于所选楼栋", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(bedMapper.selectCount(any())).thenReturn(1L);
        assertEquals("床位编码已存在", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_replaySkipsChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(60L);
        DormBedUpsertRequest request = createRequest();
        request.setId(60L);
        service.update(request, "k");
        verify(bedMapper, never()).selectById(any());
    }

    @Test
    void changeStatus_successPassesSnapshotsAndReason() {
        DormBed current = bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(bedMapper.selectById(60L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        DormBedStatusRequest request = new DormBedStatusRequest();
        request.setTargetStatus("maintenance");
        request.setReason("床位维修");

        service.changeStatus(1L, 60L, request, "k");

        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(DormBaseConstants.BED_STATUS_MAINTENANCE),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(), eq("床位维修"), eq(operator),
                eq("k"), anyString());
        assertTrue(beforeJsonCaptor.getValue().contains("\"status\":\"AVAILABLE\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"status\":\"MAINTENANCE\""));
    }

    @Test
    void changeStatus_enforcesClosedParentsManualStatesAndMatrix() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE));

        DormBedStatusRequest targetMaintenance = new DormBedStatusRequest();
        targetMaintenance.setTargetStatus("MAINTENANCE");
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许变更床位状态", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 60L, targetMaintenance, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_CLOSED));
        assertEquals("已关闭房间不允许变更床位状态", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 60L, targetMaintenance, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        DormBedStatusRequest targetAvailable = new DormBedStatusRequest();
        targetAvailable.setTargetStatus("AVAILABLE");
        assertEquals("床位状态不能从 AVAILABLE 变更为 AVAILABLE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 60L, targetAvailable, "k")).getMessage());

        DormBedStatusRequest targetOccupied = new DormBedStatusRequest();
        targetOccupied.setTargetStatus("OCCUPIED");
        assertEquals("床位状态 OCCUPIED 由入住业务维护，不允许人工设置",
                assertThrows(ServiceException.class,
                        () -> service.changeStatus(1L, 60L, targetOccupied, "k")).getMessage());

        DormBedStatusRequest targetReserved = new DormBedStatusRequest();
        targetReserved.setTargetStatus("RESERVED");
        assertEquals("床位状态 RESERVED 由入住业务维护，不允许人工设置",
                assertThrows(ServiceException.class,
                        () -> service.changeStatus(1L, 60L, targetReserved, "k")).getMessage());

        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 1L, DormBaseConstants.BED_STATUS_OCCUPIED));
        assertEquals("床位状态 OCCUPIED 由入住业务维护，不允许人工变更",
                assertThrows(ServiceException.class,
                        () -> service.changeStatus(1L, 60L, targetMaintenance, "k")).getMessage());

        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 1L, DormBaseConstants.BED_STATUS_RESERVED));
        assertEquals("床位状态 RESERVED 由入住业务维护，不允许人工变更",
                assertThrows(ServiceException.class,
                        () -> service.changeStatus(1L, 60L, targetMaintenance, "k")).getMessage());

        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 1L, "UNKNOWN"));
        assertEquals("床位状态不允许从 UNKNOWN 变更为 MAINTENANCE",
                assertThrows(ServiceException.class,
                        () -> service.changeStatus(1L, 60L, targetMaintenance, "k")).getMessage());

        DormBedStatusRequest invalid = new DormBedStatusRequest();
        invalid.setTargetStatus("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 60L, invalid, "k")).getMessage());

        verify(txService, never()).transition(any(), anyString(), anyString(), anyString(), anyString(),
                any(), anyString(), anyString());
    }

    @Test
    void changeStatus_replaySkips() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(60L);
        DormBedStatusRequest request = new DormBedStatusRequest();
        request.setTargetStatus("MAINTENANCE");
        service.changeStatus(1L, 60L, request, "k");
        verify(bedMapper, never()).selectById(any());
    }

    @Test
    void detail_isolatesByCompanyAndFormatsVo() {
        when(bedMapper.selectById(60L)).thenReturn(bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE));
        DormBedVO vo = service.detail(1L, 60L);
        assertEquals("60", vo.getId());
        assertEquals("20", vo.getBuildingId());
        assertEquals("50", vo.getRoomId());
        assertEquals("BD-01", vo.getBedCode());
        assertEquals("100.00", vo.getMonthlyRent());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("床位不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 60L)).getMessage());
        assertEquals("床位ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, 0L)).getMessage());
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormBedQuery missingCompany = new DormBedQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormBedQuery query = new DormBedQuery();
        query.setCompanyId(1L);
        query.setBuildingId(20L);
        query.setRoomId(50L);
        query.setStatus("available");
        query.setKeyword("BD");
        Page<DormBed> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(bed(60L, 1L, DormBaseConstants.BED_STATUS_AVAILABLE)));
        when(bedMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals("60", result.getRecords().get(0).getId());
        assertEquals("BD-01", result.getRecords().get(0).getBedCode());
    }

    @Test
    void update_requiresIdBeforeReplay() {
        DormBedUpsertRequest request = createRequest();
        assertEquals("床位ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());
        verify(idempotencyGuard, never()).findReplayResult(anyString(), anyString(), anyString());
    }
}
