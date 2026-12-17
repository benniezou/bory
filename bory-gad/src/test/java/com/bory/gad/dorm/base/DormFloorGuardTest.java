package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.dto.DormFloorQuery;
import com.bory.gad.dorm.base.dto.DormFloorStatusRequest;
import com.bory.gad.dorm.base.dto.DormFloorUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.service.impl.DormFloorServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormFloorTxService;
import com.bory.gad.dorm.base.vo.DormFloorVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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

/** 楼层档案守卫：楼层无 company_id 通过楼栋隔离、楼栋内编码/序号唯一、楼栋关闭禁写、状态 ACTIVE↔INACTIVE。 */
class DormFloorGuardTest extends DormBaseGuardTestBase {

    private DormFloorTxService txService;

    private DormFloorMapper floorMapper;

    private DormBuildingMapper buildingMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormFloorServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormFloorTxService.class);
        floorMapper = mock(DormFloorMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormFloorServiceImpl(txService, floorMapper, buildingMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormFloorUpsertRequest createRequest() {
        DormFloorUpsertRequest request = new DormFloorUpsertRequest();
        request.setCompanyId(1L);
        request.setBuildingId(20L);
        request.setFloorCode(" F1 ");
        request.setFloorName(" 一层 ");
        request.setFloorNumber(1);
        request.setRoomCount(10);
        return request;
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
        floor.setFloorName("一层");
        floor.setFloorNumber(1);
        floor.setRoomCount(10);
        floor.setStatus(status);
        floor.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        floor.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return floor;
    }

    @Test
    void create_checksBuildingCompanyClosedAndUniqueThenPassesSnapshot() {
        DormBuilding building = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(buildingMapper.selectById(20L)).thenReturn(building);
        when(floorMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(DormBuilding.class), any(DormFloor.class), anyString(), anyString(),
                eq(operator), eq("k"), anyString())).thenReturn(31L);

        String result = service.create(createRequest(), "k");

        assertEquals("31", result);
        ArgumentCaptor<DormFloor> floorCaptor = ArgumentCaptor.forClass(DormFloor.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(eq(building), floorCaptor.capture(), jsonCaptor.capture(),
                reasonCaptor.capture(), eq(operator), eq("k"), anyString());
        DormFloor saved = floorCaptor.getValue();
        assertEquals(20L, saved.getBuildingId());
        assertEquals("F1", saved.getFloorCode());
        assertEquals("一层", saved.getFloorName());
        assertEquals(1, saved.getFloorNumber());
        assertEquals(10, saved.getRoomCount());
        assertEquals(DormBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        assertTrue(jsonCaptor.getValue().contains("\"floorCode\":\"F1\""));
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_rejectsMissingFieldsAndBadNumbers() {
        DormFloorUpsertRequest missingBuilding = createRequest();
        missingBuilding.setBuildingId(null);
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingBuilding, "k")).getMessage());

        DormFloorUpsertRequest blankCode = createRequest();
        blankCode.setFloorCode(" ");
        assertEquals("楼层编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormFloorUpsertRequest blankName = createRequest();
        blankName.setFloorName(null);
        assertEquals("楼层名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormFloorUpsertRequest missingNumber = createRequest();
        missingNumber.setFloorNumber(null);
        assertEquals("楼层序号不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingNumber, "k")).getMessage());

        DormFloorUpsertRequest negativeNumber = createRequest();
        negativeNumber.setFloorNumber(-1);
        assertEquals("楼层序号不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeNumber, "k")).getMessage());

        DormFloorUpsertRequest negativeRooms = createRequest();
        negativeRooms.setRoomCount(-1);
        assertEquals("房间数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeRooms, "k")).getMessage());

        DormFloorUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsForeignBuildingClosedBuildingAndDuplicates() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许新增楼层", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(floorMapper.selectCount(any())).thenReturn(1L);
        assertEquals("楼层编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(floorMapper.selectCount(any())).thenReturn(0L, 1L);
        assertEquals("楼层序号已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        verify(txService, never()).create(any(), any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_replayReturnsExistingIdBeforeBuildingLookup() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(31L);
        assertEquals("31", service.create(createRequest(), "k"));
        verify(buildingMapper, never()).selectById(any());
        verify(floorMapper, never()).selectCount(any());
    }

    @Test
    void update_rejectsCrossCompanyClosedBuildingAndBuildingChange() {
        DormFloor floor = floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE);
        when(floorMapper.selectById(30L)).thenReturn(floor);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        DormFloorUpsertRequest request = createRequest();
        request.setId(30L);
        request.setBuildingId(21L);
        assertEquals("楼层所属楼栋不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setBuildingId(null);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许修改楼层", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼层不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(floorMapper.selectById(30L)).thenReturn(null);
        assertEquals("楼层不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        verify(txService, never()).update(any(), any(), any(), anyString(), anyString(), anyString(),
                any(), anyString(), anyString());
    }

    @Test
    void update_successPassesBeforeAfterSnapshots() {
        DormFloor current = floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE);
        DormBuilding building = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(floorMapper.selectById(30L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building);
        DormFloorUpsertRequest request = createRequest();
        request.setId(30L);
        request.setBuildingId(null);
        request.setFloorCode("F2");
        request.setFloorName("二层");
        request.setFloorNumber(2);

        service.update(request, "k");

        ArgumentCaptor<DormFloor> afterCaptor = ArgumentCaptor.forClass(DormFloor.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(building), eq(current), afterCaptor.capture(),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(),
                eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"), anyString());
        assertEquals("F2", afterCaptor.getValue().getFloorCode());
        assertEquals(2, afterCaptor.getValue().getFloorNumber());
        assertTrue(beforeJsonCaptor.getValue().contains("\"floorCode\":\"F1\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"floorCode\":\"F2\""));
    }

    @Test
    void update_replaySkipsChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(30L);
        DormFloorUpsertRequest request = createRequest();
        request.setId(30L);
        service.update(request, "k");
        verify(floorMapper, never()).selectById(any());
    }

    @Test
    void changeStatus_successPassesSnapshotsAndReason() {
        DormFloor current = floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE);
        DormBuilding building = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(floorMapper.selectById(30L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building);
        DormFloorStatusRequest request = new DormFloorStatusRequest();
        request.setStatus("inactive");
        request.setReason("停用楼层");

        service.changeStatus(1L, 30L, request, "k");

        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(building), eq(current), eq(DormBaseConstants.STATUS_INACTIVE),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(), eq("停用楼层"), eq(operator),
                eq("k"), anyString());
        assertTrue(beforeJsonCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"status\":\"INACTIVE\""));
    }

    @Test
    void changeStatus_rejectsClosedBuildingSameTargetAndForeignFloor() {
        DormFloor current = floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE);
        DormFloorStatusRequest request = new DormFloorStatusRequest();
        request.setTargetStatus("INACTIVE");
        when(floorMapper.selectById(30L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许变更楼层状态", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        DormFloorStatusRequest same = new DormFloorStatusRequest();
        same.setTargetStatus("ACTIVE");
        assertEquals("楼层状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, same, "k")).getMessage());

        DormFloorStatusRequest invalid = new DormFloorStatusRequest();
        invalid.setTargetStatus("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, invalid, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼层不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, request, "k")).getMessage());

        verify(txService, never()).transition(any(), any(), anyString(), anyString(), anyString(),
                anyString(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_replaySkips() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(30L);
        DormFloorStatusRequest request = new DormFloorStatusRequest();
        request.setStatus("INACTIVE");
        service.changeStatus(1L, 30L, request, "k");
        verify(floorMapper, never()).selectById(any());
    }

    @Test
    void detail_isolationAndMapping() {
        DormFloor current = floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE);
        when(floorMapper.selectById(30L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        DormFloorVO vo = service.detail(1L, 30L);
        assertEquals("30", vo.getId());
        assertEquals("20", vo.getBuildingId());
        assertEquals("F1", vo.getFloorCode());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼层不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 30L)).getMessage());
        when(floorMapper.selectById(99L)).thenReturn(null);
        assertEquals("楼层不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 99L)).getMessage());
    }

    @Test
    void page_isolatesBranchesAndReturnsEmptyWhenNoBuildings() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormFloorQuery missingCompany = new DormFloorQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormFloorQuery query = new DormFloorQuery();
        query.setCompanyId(1L);
        query.setStatus("active");
        query.setKeyword("F1");
        when(buildingMapper.selectList(any())).thenReturn(List.of(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE)));
        Page<DormFloor> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(floor(30L, 20L, DormBaseConstants.STATUS_ACTIVE)));
        when(floorMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals("30", result.getRecords().get(0).getId());

        when(buildingMapper.selectList(any())).thenReturn(List.of());
        var empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    @Test
    void page_withBuildingIdChecksBuildingCompany() {
        DormFloorQuery query = new DormFloorQuery();
        query.setCompanyId(1L);
        query.setBuildingId(20L);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(floorMapper.selectPage(any(Page.class), any())).thenReturn(null);
        assertEquals(0L, service.page(query).getTotal());
    }

    @Test
    void update_requiresIdAndReplaySkips() {
        DormFloorUpsertRequest request = createRequest();
        assertEquals("楼层ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(30L);
        request.setId(30L);
        service.update(request, "k");
        verify(floorMapper, never()).selectById(any());
    }
}
