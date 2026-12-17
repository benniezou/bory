package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.dto.DormBuildingQuery;
import com.bory.gad.dorm.base.dto.DormBuildingStatusRequest;
import com.bory.gad.dorm.base.dto.DormBuildingUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.service.impl.DormBuildingServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormBuildingTxService;
import com.bory.gad.dorm.base.vo.DormBuildingVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 楼栋档案守卫：编码不可改、新建仅 DRAFT/ACTIVE、状态按矩阵流转且 CLOSED 终态禁改、变更前后快照落历史。 */
class DormBuildingGuardTest extends DormBaseGuardTestBase {

    private DormBuildingTxService txService;

    private DormBuildingMapper buildingMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormBuildingServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormBuildingTxService.class);
        buildingMapper = mock(DormBuildingMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormBuildingServiceImpl(txService, buildingMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormBuildingUpsertRequest createRequest() {
        DormBuildingUpsertRequest request = new DormBuildingUpsertRequest();
        request.setCompanyId(1L);
        request.setBuildingCode(" B-01 ");
        request.setBuildingName(" 1号楼 ");
        request.setLocationId(100L);
        request.setAddressSnapshot("园区东侧");
        request.setFloorCount(5);
        request.setRoomCount(20);
        request.setBedCount(80);
        request.setOpeningDate(LocalDate.of(2026, 1, 1));
        return request;
    }

    private DormBuilding building(long id, long companyId, String status) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        building.setBuildingCode("B-01");
        building.setBuildingName("1号楼");
        building.setBuildingType(DormBaseConstants.BUILDING_TYPE_EMPLOYEE);
        building.setLocationId(100L);
        building.setAddressSnapshot("园区东侧");
        building.setFloorCount(5);
        building.setRoomCount(20);
        building.setBedCount(80);
        building.setOpeningDate(LocalDate.of(2026, 1, 1));
        building.setStatus(status);
        building.setCreatedBy(2L);
        building.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        building.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return building;
    }

    @Test
    void create_normalizesFieldsForcesActiveCreatedByAndPassesSnapshot() {
        when(txService.create(any(DormBuilding.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(21L);

        String result = service.create(createRequest(), "k");

        assertEquals("21", result);
        ArgumentCaptor<DormBuilding> buildingCaptor = ArgumentCaptor.forClass(DormBuilding.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(buildingCaptor.capture(), jsonCaptor.capture(), reasonCaptor.capture(),
                eq(operator), eq("k"), anyString());
        DormBuilding saved = buildingCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("B-01", saved.getBuildingCode());
        assertEquals("1号楼", saved.getBuildingName());
        assertEquals(DormBaseConstants.BUILDING_TYPE_EMPLOYEE, saved.getBuildingType());
        assertEquals(DormBaseConstants.BUILDING_STATUS_ACTIVE, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(20, saved.getRoomCount());
        assertEquals(80, saved.getBedCount());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        String json = jsonCaptor.getValue();
        assertTrue(json.contains("\"buildingCode\":\"B-01\""));
        assertTrue(json.contains("\"status\":\"ACTIVE\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_allowsDraftInitialStatus() {
        DormBuildingUpsertRequest request = createRequest();
        request.setStatus("draft");
        when(txService.create(any(DormBuilding.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(21L);
        service.create(request, "k");
        ArgumentCaptor<DormBuilding> buildingCaptor = ArgumentCaptor.forClass(DormBuilding.class);
        verify(txService).create(buildingCaptor.capture(), anyString(), anyString(), eq(operator), eq("k"),
                anyString());
        assertEquals(DormBaseConstants.BUILDING_STATUS_DRAFT, buildingCaptor.getValue().getStatus());
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsAndBadDates() {
        DormBuildingUpsertRequest blankCode = createRequest();
        blankCode.setBuildingCode(" ");
        assertEquals("楼栋编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormBuildingUpsertRequest blankName = createRequest();
        blankName.setBuildingName("");
        assertEquals("楼栋名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormBuildingUpsertRequest badType = createRequest();
        badType.setBuildingType("DORM");
        assertEquals("楼栋类型不正确：DORM", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        DormBuildingUpsertRequest missingLocation = createRequest();
        missingLocation.setLocationId(null);
        assertEquals("位置ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingLocation, "k")).getMessage());

        DormBuildingUpsertRequest negativeFloor = createRequest();
        negativeFloor.setFloorCount(-1);
        assertEquals("楼层数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeFloor, "k")).getMessage());

        DormBuildingUpsertRequest closedCreate = createRequest();
        closedCreate.setStatus("CLOSED");
        assertEquals("新建楼栋状态仅支持 DRAFT 或 ACTIVE", assertThrows(ServiceException.class,
                () -> service.create(closedCreate, "k")).getMessage());

        DormBuildingUpsertRequest badStatus = createRequest();
        badStatus.setStatus("UNKNOWN");
        assertEquals("楼栋状态不正确：UNKNOWN", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        DormBuildingUpsertRequest badDates = createRequest();
        badDates.setClosingDate(LocalDate.of(2025, 12, 31));
        assertEquals("停用日期不能早于启用日期", assertThrows(ServiceException.class,
                () -> service.create(badDates, "k")).getMessage());

        DormBuildingUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_duplicateCodeRejected() {
        when(buildingMapper.selectCount(any())).thenReturn(1L);
        assertEquals("楼栋编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_replayReturnsExistingIdBeforeUniquenessCheck() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(33L);
        assertEquals("33", service.create(createRequest(), "k"));
        verify(buildingMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsClosedCodeChangeStatusChangeAndCrossCompany() {
        DormBuildingUpsertRequest request = createRequest();
        request.setId(20L);

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("已关闭楼栋不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        request.setBuildingCode("B-02");
        assertEquals("楼栋编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setBuildingCode("B-01");
        request.setStatus("DRAFT");
        assertEquals("楼栋状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setStatus(null);
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_successKeepsCodeAndPassesBeforeAfterSnapshots() {
        DormBuilding current = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(buildingMapper.selectById(20L)).thenReturn(current);
        DormBuildingUpsertRequest request = createRequest();
        request.setId(20L);
        request.setBuildingCode(null);
        request.setBuildingName("1号楼改");
        request.setStatus("ACTIVE");

        service.update(request, "k");

        ArgumentCaptor<DormBuilding> afterCaptor = ArgumentCaptor.forClass(DormBuilding.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), afterCaptor.capture(), beforeJsonCaptor.capture(),
                afterJsonCaptor.capture(), eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator),
                eq("k"), anyString());
        assertEquals("B-01", afterCaptor.getValue().getBuildingCode());
        assertEquals("1号楼改", afterCaptor.getValue().getBuildingName());
        assertTrue(beforeJsonCaptor.getValue().contains("\"buildingName\":\"1号楼\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"buildingName\":\"1号楼改\""));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_replaySkipsChecks() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(20L);
        DormBuildingUpsertRequest request = createRequest();
        request.setId(20L);
        service.update(request, "k");
        verify(buildingMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void changeStatus_successPassesSnapshotsAndDefaultReason() {
        DormBuilding current = building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE);
        when(buildingMapper.selectById(20L)).thenReturn(current);
        DormBuildingStatusRequest request = new DormBuildingStatusRequest();
        request.setTargetStatus("suspended");

        service.changeStatus(1L, 20L, request, "k");

        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(DormBaseConstants.BUILDING_STATUS_SUSPENDED),
                beforeJsonCaptor.capture(), afterJsonCaptor.capture(),
                eq(DormBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());
        assertTrue(beforeJsonCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"status\":\"SUSPENDED\""));
    }

    @Test
    void changeStatus_enforcesMatrixClosedTerminalAndSameRejection() {
        DormBuildingStatusRequest request = new DormBuildingStatusRequest();
        request.setTargetStatus("ACTIVE");

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_CLOSED));
        assertEquals("楼栋状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, request, "k")).getMessage());

        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, request, "k")).getMessage());

        DormBuildingStatusRequest invalid = new DormBuildingStatusRequest();
        invalid.setTargetStatus("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, invalid, "k")).getMessage());

        DormBuildingStatusRequest suspended = new DormBuildingStatusRequest();
        suspended.setTargetStatus("SUSPENDED");
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 2L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, suspended, "k")).getMessage());

        verify(txService, never()).transition(any(), anyString(), anyString(), anyString(), anyString(),
                any(), anyString(), anyString());
    }

    @Test
    void changeStatus_replaySkips() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(20L);
        DormBuildingStatusRequest request = new DormBuildingStatusRequest();
        request.setTargetStatus("CLOSED");
        service.changeStatus(1L, 20L, request, "k");
        verify(buildingMapper, never()).selectById(any());
    }

    @Test
    void detail_isolatesByCompanyAndFormatsVo() {
        when(buildingMapper.selectById(20L)).thenReturn(building(20L, 1L,
                DormBaseConstants.BUILDING_STATUS_ACTIVE));
        DormBuildingVO vo = service.detail(1L, 20L);
        assertEquals("20", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2026-01-01", vo.getOpeningDate());
        assertEquals("2", vo.getCreatedBy());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 20L)).getMessage());
        when(buildingMapper.selectById(99L)).thenReturn(null);
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 99L)).getMessage());
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new DormBuildingQuery())).getMessage());
        DormBuildingQuery query = new DormBuildingQuery();
        query.setCompanyId(1L);
        query.setStatus("active");
        query.setBuildingType("employee");
        query.setLocationId(100L);
        query.setKeyword("1号");
        Page<DormBuilding> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(building(20L, 1L, DormBaseConstants.BUILDING_STATUS_ACTIVE)));
        when(buildingMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertNotNull(result.getRecords().get(0));
        assertEquals("20", result.getRecords().get(0).getId());
        assertEquals("1号楼", result.getRecords().get(0).getBuildingName());
    }

    @Test
    void page_normalizesNothingWhenMapperReturnsNull() {
        DormBuildingQuery query = new DormBuildingQuery();
        query.setCompanyId(1L);
        when(buildingMapper.selectPage(any(Page.class), any())).thenReturn(null);
        assertEquals(0L, service.page(query).getTotal());
    }

    @Test
    void create_missingIdempotencyKeyRejected() {
        when(idempotencyGuard.requireKey("missing"))
                .thenThrow(new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "missing"));
        assertTrue(ex.getMessage().contains("缺少幂等键"));
    }

    @Test
    void update_requiresIdBeforeReplay() {
        DormBuildingUpsertRequest request = createRequest();
        request.setId(null);
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());
        verify(idempotencyGuard, never()).findReplayResult(anyString(), anyString(), anyString());
    }

    @Test
    void detail_requiresCompanyAndId() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 20L)).getMessage());
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertTrue(true);
    }
}
