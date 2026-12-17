package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.dto.DormFacilityQuery;
import com.bory.gad.dorm.base.dto.DormFacilityStatusRequest;
import com.bory.gad.dorm.base.dto.DormFacilityUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.impl.DormFacilityServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormFacilityTxService;
import com.bory.gad.dorm.base.vo.DormFacilityVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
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

/** 设施档案守卫：编码唯一、类型枚举、楼栋/房间引用同公司且归属一致、数量默认1且>0、状态互转与 RETIRED 终态。 */
class DormFacilityGuardTest extends DormBaseGuardTestBase {

    private DormFacilityTxService txService;

    private DormFacilityMapper facilityMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormFacilityServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormFacilityTxService.class);
        facilityMapper = mock(DormFacilityMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormFacilityServiceImpl(txService, facilityMapper, buildingMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormFacilityUpsertRequest createRequest() {
        DormFacilityUpsertRequest request = new DormFacilityUpsertRequest();
        request.setCompanyId(1L);
        request.setFacilityCode(" FAC-01 ");
        request.setFacilityName(" 空调 ");
        request.setFacilityType("appliance");
        request.setBuildingId(20L);
        request.setRoomId(50L);
        request.setLocationId(100L);
        request.setResourceId(200L);
        request.setAssetId(300L);
        request.setPurchaseDate(LocalDate.of(2026, 1, 1));
        request.setWarrantyExpiry(LocalDate.of(2028, 1, 1));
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

    private DormFacility facility(long id, long companyId, String status) {
        DormFacility facility = new DormFacility();
        facility.setId(id);
        facility.setCompanyId(companyId);
        facility.setFacilityCode("FAC-01");
        facility.setFacilityName("空调");
        facility.setFacilityType(DormBaseConstants.FACILITY_TYPE_APPLIANCE);
        facility.setBuildingId(20L);
        facility.setRoomId(50L);
        facility.setLocationId(100L);
        facility.setResourceId(200L);
        facility.setAssetId(300L);
        facility.setQuantity(BigDecimal.ONE);
        facility.setPurchaseDate(LocalDate.of(2026, 1, 1));
        facility.setWarrantyExpiry(LocalDate.of(2028, 1, 1));
        facility.setFacilityStatus(status);
        facility.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        facility.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return facility;
    }

    @Test
    void create_defaultsQuantityOneNormalAndPassesSnapshot() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(facilityMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(DormFacility.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(71L);

        String result = service.create(createRequest(), "k");

        assertEquals("71", result);
        ArgumentCaptor<DormFacility> facilityCaptor = ArgumentCaptor.forClass(DormFacility.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(facilityCaptor.capture(), jsonCaptor.capture(), reasonCaptor.capture(),
                eq(operator), eq("k"), anyString());
        DormFacility saved = facilityCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("FAC-01", saved.getFacilityCode());
        assertEquals("空调", saved.getFacilityName());
        assertEquals(DormBaseConstants.FACILITY_TYPE_APPLIANCE, saved.getFacilityType());
        assertEquals(20L, saved.getBuildingId());
        assertEquals(50L, saved.getRoomId());
        assertEquals(100L, saved.getLocationId());
        assertEquals(200L, saved.getResourceId());
        assertEquals(300L, saved.getAssetId());
        assertEquals(0, BigDecimal.ONE.compareTo(saved.getQuantity()));
        assertEquals(DormBaseConstants.FACILITY_STATUS_NORMAL, saved.getFacilityStatus());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        assertTrue(jsonCaptor.getValue().contains("\"facilityCode\":\"FAC-01\""));
        assertTrue(jsonCaptor.getValue().contains("\"facilityStatus\":\"NORMAL\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_rejectsValidationErrors() {
        DormFacilityUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        DormFacilityUpsertRequest blankCode = createRequest();
        blankCode.setFacilityCode(" ");
        assertEquals("设施编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormFacilityUpsertRequest blankName = createRequest();
        blankName.setFacilityName(null);
        assertEquals("设施名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormFacilityUpsertRequest missingType = createRequest();
        missingType.setFacilityType(" ");
        assertEquals("设施类型不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingType, "k")).getMessage());

        DormFacilityUpsertRequest badType = createRequest();
        badType.setFacilityType("UTIL");
        assertEquals("设施类型不正确：UTIL", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        DormFacilityUpsertRequest badBuildingId = createRequest();
        badBuildingId.setBuildingId(0L);
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badBuildingId, "k")).getMessage());

        DormFacilityUpsertRequest badRoomId = createRequest();
        badRoomId.setRoomId(0L);
        assertEquals("房间ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badRoomId, "k")).getMessage());

        DormFacilityUpsertRequest badLocationId = createRequest();
        badLocationId.setLocationId(0L);
        assertEquals("位置ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badLocationId, "k")).getMessage());

        DormFacilityUpsertRequest badResourceId = createRequest();
        badResourceId.setResourceId(0L);
        assertEquals("资源ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badResourceId, "k")).getMessage());

        DormFacilityUpsertRequest badAssetId = createRequest();
        badAssetId.setAssetId(0L);
        assertEquals("资产ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badAssetId, "k")).getMessage());

        DormFacilityUpsertRequest zeroQuantity = createRequest();
        zeroQuantity.setQuantity(BigDecimal.ZERO);
        assertEquals("设施数量必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(zeroQuantity, "k")).getMessage());

        DormFacilityUpsertRequest badDates = createRequest();
        badDates.setWarrantyExpiry(LocalDate.of(2025, 12, 31));
        assertEquals("保修到期日不能早于采购日期", assertThrows(ServiceException.class,
                () -> service.create(badDates, "k")).getMessage());

        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsBadRefsAndDuplicateCode() {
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
        when(facilityMapper.selectCount(any())).thenReturn(1L);
        assertEquals("设施编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_replayReturnsExistingIdBeforeRefChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(71L);
        assertEquals("71", service.create(createRequest(), "k"));
        verify(buildingMapper, never()).selectById(any());
        verify(facilityMapper, never()).selectCount(any());
    }

    @Test
    void update_successPassesBeforeAfterSnapshots() {
        DormFacility current = facility(70L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL);
        when(facilityMapper.selectById(70L)).thenReturn(current);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(facilityMapper.selectCount(any())).thenReturn(0L);
        DormFacilityUpsertRequest request = createRequest();
        request.setId(70L);
        request.setFacilityName("空调改");
        request.setQuantity(new BigDecimal("2"));

        service.update(request, "k");

        ArgumentCaptor<DormFacility> afterCaptor = ArgumentCaptor.forClass(DormFacility.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), afterCaptor.capture(), beforeJsonCaptor.capture(),
                afterJsonCaptor.capture(), eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator),
                eq("k"), anyString());
        DormFacility after = afterCaptor.getValue();
        assertEquals("空调改", after.getFacilityName());
        assertEquals(0, new BigDecimal("2").compareTo(after.getQuantity()));
        assertTrue(beforeJsonCaptor.getValue().contains("\"facilityName\":\"空调\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"facilityName\":\"空调改\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_rejectsCrossCompanyRetiredBadRefsAndDuplicate() {
        DormFacilityUpsertRequest request = createRequest();
        request.setId(70L);

        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 2L,
                DormBaseConstants.FACILITY_STATUS_NORMAL));
        assertEquals("设施档案不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 1L,
                DormBaseConstants.FACILITY_STATUS_RETIRED));
        assertEquals("已报废设施不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 1L,
                DormBaseConstants.FACILITY_STATUS_NORMAL));
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        when(roomMapper.selectById(50L)).thenReturn(room(50L, 2L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 21L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        assertEquals("房间不属于所选楼栋", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(roomMapper.selectById(50L)).thenReturn(room(50L, 1L, 20L,
                DormBaseConstants.ROOM_STATUS_AVAILABLE));
        when(facilityMapper.selectCount(any())).thenReturn(1L);
        assertEquals("设施编码已存在", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_replaySkipsChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(70L);
        DormFacilityUpsertRequest request = createRequest();
        request.setId(70L);
        service.update(request, "k");
        verify(facilityMapper, never()).selectById(any());
    }

    @Test
    void changeStatus_successPassesSnapshotsAndReason() {
        DormFacility current = facility(70L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL);
        when(facilityMapper.selectById(70L)).thenReturn(current);
        DormFacilityStatusRequest request = new DormFacilityStatusRequest();
        request.setTargetStatus("faulty");
        request.setReason("故障报修");

        service.changeStatus(1L, 70L, request, "k");

        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(DormBaseConstants.FACILITY_STATUS_FAULTY),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(), eq("故障报修"), eq(operator),
                eq("k"), anyString());
        assertTrue(beforeJsonCaptor.getValue().contains("\"facilityStatus\":\"NORMAL\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"facilityStatus\":\"FAULTY\""));
    }

    @Test
    void changeStatus_enforcesRetiredTerminalMatrixAndIsolation() {
        DormFacilityStatusRequest targetNormal = new DormFacilityStatusRequest();
        targetNormal.setTargetStatus("NORMAL");
        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 1L,
                DormBaseConstants.FACILITY_STATUS_NORMAL));
        assertEquals("设施状态不能从 NORMAL 变更为 NORMAL", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 70L, targetNormal, "k")).getMessage());

        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 1L,
                DormBaseConstants.FACILITY_STATUS_RETIRED));
        assertEquals("设施状态不允许从 RETIRED 变更为 NORMAL", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 70L, targetNormal, "k")).getMessage());

        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 2L,
                DormBaseConstants.FACILITY_STATUS_NORMAL));
        DormFacilityStatusRequest targetFaulty = new DormFacilityStatusRequest();
        targetFaulty.setTargetStatus("FAULTY");
        assertEquals("设施档案不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 70L, targetFaulty, "k")).getMessage());

        DormFacilityStatusRequest invalid = new DormFacilityStatusRequest();
        invalid.setTargetStatus("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 70L, invalid, "k")).getMessage());

        verify(txService, never()).transition(any(), anyString(), anyString(), anyString(), anyString(),
                any(), anyString(), anyString());
    }

    @Test
    void changeStatus_replaySkips() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(70L);
        DormFacilityStatusRequest request = new DormFacilityStatusRequest();
        request.setTargetStatus("FAULTY");
        service.changeStatus(1L, 70L, request, "k");
        verify(facilityMapper, never()).selectById(any());
    }

    @Test
    void detail_isolatesByCompanyAndFormatsVo() {
        when(facilityMapper.selectById(70L)).thenReturn(facility(70L, 1L,
                DormBaseConstants.FACILITY_STATUS_NORMAL));
        DormFacilityVO vo = service.detail(1L, 70L);
        assertEquals("70", vo.getId());
        assertEquals("FAC-01", vo.getFacilityCode());
        assertEquals("20", vo.getBuildingId());
        assertEquals("50", vo.getRoomId());
        assertEquals("100", vo.getLocationId());
        assertEquals("200", vo.getResourceId());
        assertEquals("300", vo.getAssetId());
        assertEquals("1", vo.getQuantity());
        assertEquals("2026-01-01", vo.getPurchaseDate());
        assertEquals("NORMAL", vo.getFacilityStatus());
        assertEquals("设施档案不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 70L)).getMessage());
        assertEquals("设施ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormFacilityQuery missingCompany = new DormFacilityQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormFacilityQuery query = new DormFacilityQuery();
        query.setCompanyId(1L);
        query.setBuildingId(20L);
        query.setRoomId(50L);
        query.setFacilityType("appliance");
        query.setFacilityStatus("normal");
        query.setKeyword("FAC");
        Page<DormFacility> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(facility(70L, 1L, DormBaseConstants.FACILITY_STATUS_NORMAL)));
        when(facilityMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals("70", result.getRecords().get(0).getId());
        assertEquals("FAC-01", result.getRecords().get(0).getFacilityCode());
    }
}
