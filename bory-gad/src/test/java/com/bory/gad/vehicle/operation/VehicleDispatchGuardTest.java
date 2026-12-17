package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleDispatchConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchQuery;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleDispatchServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleDispatchTxService;
import com.bory.gad.vehicle.operation.vo.VehicleDispatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆派车单编排：编号默认草稿、车辆/驾驶员校验（报废车禁止派车、非在岗驾驶员禁止指派）、
 * 关联申请必须存在、仅草稿可修改、确认前计划时间完整性、仅 CONFIRMED 可开始、仅 IN_PROGRESS 可归还、
 * 仅 RETURNED 可完成、取消原因穿透与状态守卫、详情/分页与幂等重放。
 */
class VehicleDispatchGuardTest extends VehicleOperationGuardTestBase {

    private VehicleDispatchTxService txService;

    private VehicleApplicationMapper applicationMapper;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleDispatchServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleDispatchTxService.class);
        applicationMapper = mock(VehicleApplicationMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleDispatchServiceImpl(txService, applicationMapper, vehicleMapper,
                vehicleDriverMapper, idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleDispatchConstants.NUMBER_DISPATCH, null)).thenReturn("GAD-VDP-000001");
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(1L, "ACTIVE"));
    }

    private Vehicle vehicle(long companyId, String status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(501L);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag("0");
        vehicle.setCurrentMileageKm(new BigDecimal("1000"));
        vehicle.setCurrentWorkHours(new BigDecimal("50"));
        return vehicle;
    }

    private VehicleDriver driver(long companyId, String status) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(601L);
        driver.setCompanyId(companyId);
        driver.setDriverStatus(status);
        return driver;
    }

    private VehicleDispatchUpsertRequest createRequest() {
        VehicleDispatchUpsertRequest request = new VehicleDispatchUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setVehicleId(501L);
        request.setDriverId(601L);
        request.setDispatchType("official");
        request.setDispatchSource("application");
        request.setDispatchDate(LocalDate.of(2026, 12, 20));
        request.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        request.setPlannedReturnAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        request.setStartLocationId(301L);
        request.setDestinationLocationId(302L);
        request.setDispatchPurpose("接送客户");
        request.setPassengerSnapshot("张三");
        request.setRemark("备注");
        return request;
    }

    private VehicleDispatch dispatch(long id, String status) {
        VehicleDispatch dispatch = new VehicleDispatch();
        dispatch.setId(id);
        dispatch.setCompanyId(1L);
        dispatch.setSiteId(10L);
        dispatch.setDispatchNo("GAD-VDP-000001");
        dispatch.setVehicleId(501L);
        dispatch.setDriverId(601L);
        dispatch.setDispatchType("OFFICIAL");
        dispatch.setDispatchSource("APPLICATION");
        dispatch.setDispatchDate(LocalDate.of(2026, 12, 20));
        dispatch.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        dispatch.setPlannedReturnAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        dispatch.setDispatchPurpose("接送客户");
        dispatch.setPassengerSnapshot("张三");
        dispatch.setDispatchStatus(status);
        dispatch.setVersion(0);
        dispatch.setCreatedBy(2L);
        return dispatch;
    }

    private VehicleActionRequest actionRequest(String reason) {
        VehicleActionRequest request = new VehicleActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesNumberAndDefaultsDraft() {
        when(txService.create(any(VehicleDispatch.class), eq(operator), eq("k"), anyString()))
                .thenReturn(20L);

        String result = service.create(createRequest(), "k");

        assertEquals("20", result);
        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleDispatch saved = captor.getValue();
        assertEquals(VehicleDispatchConstants.STATUS_DRAFT, saved.getDispatchStatus());
        assertEquals("GAD-VDP-000001", saved.getDispatchNo());
        assertEquals(0, saved.getVersion());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(601L, saved.getDriverId());
        assertEquals("OFFICIAL", saved.getDispatchType());
        assertEquals("APPLICATION", saved.getDispatchSource());
        assertEquals(LocalDate.of(2026, 12, 20), saved.getDispatchDate());
        assertEquals(301L, saved.getStartLocationId());
        assertEquals(302L, saved.getDestinationLocationId());
        assertEquals("接送客户", saved.getDispatchPurpose());
        assertEquals("张三", saved.getPassengerSnapshot());
        assertEquals("备注", saved.getRemark());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(vehicleMapper).selectById(501L);
        verify(vehicleDriverMapper).selectById(601L);
    }

    @Test
    void create_allowsNullDriverAndNoApplication() {
        VehicleDispatchUpsertRequest request = createRequest();
        request.setDriverId(null);
        request.setApplicationId(null);
        when(txService.create(any(VehicleDispatch.class), eq(operator), eq("k"), anyString()))
                .thenReturn(21L);

        String result = service.create(request, "k");

        assertEquals("21", result);
        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getDriverId());
        assertNull(captor.getValue().getApplicationId());
        verify(vehicleDriverMapper, never()).selectById(any());
        verify(applicationMapper, never()).selectOne(any());
    }

    @Test
    void create_replaysIdempotentResultWithoutGeneratingNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(55L);

        String result = service.create(createRequest(), "k");

        assertEquals("55", result);
        verify(txService, never()).create(any(VehicleDispatch.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesRequiredFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleDispatchUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleDispatchUpsertRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleDispatchUpsertRequest noVehicle = createRequest();
        noVehicle.setVehicleId(null);
        ServiceException exVehicle = assertThrows(ServiceException.class, () -> service.create(noVehicle, "k"));
        assertTrue(exVehicle.getMessage().contains("车辆ID不能为空"));

        VehicleDispatchUpsertRequest noType = createRequest();
        noType.setDispatchType(" ");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(noType, "k"));
        assertTrue(exType.getMessage().contains("派车类型不能为空"));

        VehicleDispatchUpsertRequest noSource = createRequest();
        noSource.setDispatchSource("");
        ServiceException exSource = assertThrows(ServiceException.class, () -> service.create(noSource, "k"));
        assertTrue(exSource.getMessage().contains("派车来源不能为空"));

        VehicleDispatchUpsertRequest noDate = createRequest();
        noDate.setDispatchDate(null);
        ServiceException exDate = assertThrows(ServiceException.class, () -> service.create(noDate, "k"));
        assertTrue(exDate.getMessage().contains("派车日期不能为空"));
    }

    @Test
    void create_rejectsInvalidEnumsAndBadSchedule() {
        VehicleDispatchUpsertRequest badType = createRequest();
        badType.setDispatchType("AIR");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("派车类型不正确"));

        VehicleDispatchUpsertRequest badSource = createRequest();
        badSource.setDispatchSource("PHONE");
        ServiceException exSource = assertThrows(ServiceException.class, () -> service.create(badSource, "k"));
        assertTrue(exSource.getMessage().contains("派车来源不正确"));

        VehicleDispatchUpsertRequest badReturn = createRequest();
        LocalDateTime departure = LocalDateTime.of(2026, 12, 20, 8, 0, 0);
        badReturn.setPlannedDepartureAt(departure);
        badReturn.setPlannedReturnAt(departure);
        ServiceException exReturn = assertThrows(ServiceException.class, () -> service.create(badReturn, "k"));
        assertTrue(exReturn.getMessage().contains("计划返回时间必须晚于计划出发时间"));
    }

    @Test
    void create_rejectsUnusableVehicle() {
        when(vehicleMapper.selectById(501L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("车辆不存在或已删除"));

        Vehicle deleted = vehicle(1L, "NORMAL");
        deleted.setDelFlag("2");
        when(vehicleMapper.selectById(501L)).thenReturn(deleted);
        ServiceException exDeleted = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exDeleted.getMessage().contains("车辆不存在或已删除"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(2L, "NORMAL"));
        ServiceException exForeign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exForeign.getMessage().contains("车辆不存在或无权访问"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "SCRAPPED"));
        ServiceException exScrapped = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能派车"));
        verify(txService, never()).create(any(VehicleDispatch.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsInactiveOrForeignDriver() {
        when(vehicleDriverMapper.selectById(601L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("驾驶员不存在或无权访问"));

        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(2L, "ACTIVE"));
        ServiceException exForeign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exForeign.getMessage().contains("驾驶员不存在或无权访问"));

        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(1L, "SUSPENDED"));
        ServiceException exInactive = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exInactive.getMessage().contains("驾驶员不是在岗状态（ACTIVE），不能指派"));
        verify(txService, never()).create(any(VehicleDispatch.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesLinkedApplicationExists() {
        VehicleDispatchUpsertRequest request = createRequest();
        request.setApplicationId(701L);
        when(applicationMapper.selectOne(any())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("关联用车申请不存在或无权访问"));

        VehicleApplication application = new VehicleApplication();
        application.setId(701L);
        when(applicationMapper.selectOne(any())).thenReturn(application);
        when(txService.create(any(VehicleDispatch.class), eq(operator), eq("k"), anyString()))
                .thenReturn(22L);

        String result = service.create(request, "k");

        assertEquals("22", result);
        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(701L, captor.getValue().getApplicationId());
    }

    @Test
    void update_onlyDraftAllowedAndPatchesFields() {
        VehicleDispatchUpsertRequest request = createRequest();
        request.setId(20L);
        request.setDispatchPurpose(" 机场接送 ");
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(ex.getMessage().contains("仅草稿状态的派车单可修改"));

        VehicleDispatch draft = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 20L)).thenReturn(draft);

        service.update(request, "k");

        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).updateDraft(eq(1L), eq(draft), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleDispatch patch = captor.getValue();
        assertEquals(20L, patch.getId());
        assertEquals(10L, patch.getSiteId());
        assertEquals(501L, patch.getVehicleId());
        assertEquals(601L, patch.getDriverId());
        assertEquals("OFFICIAL", patch.getDispatchType());
        assertEquals("APPLICATION", patch.getDispatchSource());
        assertEquals("机场接送", patch.getDispatchPurpose());
    }

    @Test
    void update_rejectsMissingIdAndMissingDispatch() {
        VehicleDispatchUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少派车单ID"));

        VehicleDispatchUpsertRequest missing = createRequest();
        missing.setId(404L);
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(missing, "k"));
        assertTrue(exMissing.getMessage().contains("派车单不存在或无权访问"));
    }

    @Test
    void confirm_requiresDraftAndPlannedTimesThenDelegates() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.confirm(1L, 20L, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿派车单可确认"));

        VehicleDispatch incomplete = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT);
        incomplete.setPlannedReturnAt(null);
        when(txService.selectInCompany(1L, 20L)).thenReturn(incomplete);
        ServiceException exTimes = assertThrows(ServiceException.class, () -> service.confirm(1L, 20L, "k"));
        assertTrue(exTimes.getMessage().contains("确认派车前必须填写计划出发时间和计划返回时间"));
        verify(txService, never()).confirm(any(), any(), any(), anyString(), anyString());

        when(txService.selectInCompany(1L, 20L)).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT));
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.confirm(1L, 404L, "k"));
        assertTrue(exMissing.getMessage().contains("派车单不存在或无权访问"));

        service.confirm(1L, 20L, "k");

        verify(txService).confirm(eq(1L), eq(20L), eq(operator), eq("k"), anyString());
        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
    }

    @Test
    void start_onlyConfirmedAllowedAndTransitionsToInProgress() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(1L, 20L, "k"));
        assertTrue(ex.getMessage().contains("仅已确认的派车单可开始执行"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED));

        service.start(1L, 20L, "k");

        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).transition(eq(1L), eq(20L), eq(VehicleDispatchConstants.STATUS_CONFIRMED),
                captor.capture(), eq(VehicleDispatchConstants.ACTION_START), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleDispatchConstants.STATUS_IN_PROGRESS, captor.getValue().getDispatchStatus());
    }

    @Test
    void markReturned_onlyInProgressAllowedAndTransitionsToReturned() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.markReturned(1L, 20L, "k"));
        assertTrue(ex.getMessage().contains("仅执行中的派车单可登记归还"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_IN_PROGRESS));

        service.markReturned(1L, 20L, "k");

        ArgumentCaptor<VehicleDispatch> captor = ArgumentCaptor.forClass(VehicleDispatch.class);
        verify(txService).transition(eq(1L), eq(20L), eq(VehicleDispatchConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(VehicleDispatchConstants.ACTION_RETURN), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleDispatchConstants.STATUS_RETURNED, captor.getValue().getDispatchStatus());
    }

    @Test
    void complete_onlyReturnedAllowedAndDelegates() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_IN_PROGRESS));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 20L, "k"));
        assertTrue(ex.getMessage().contains("仅已归还的派车单可完成"));
        verify(txService, never()).complete(any(), any(), any(), anyString(), anyString());

        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_RETURNED));

        service.complete(1L, 20L, "k");

        verify(txService).complete(eq(1L), eq(20L), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_validatesStatusAndPassesReason() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_RETURNED));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, actionRequest("取消"), "k"));
        assertTrue(ex.getMessage().contains("当前状态不可取消"));
        verify(txService, never()).cancel(any(), any(), any(), any(), anyString(), anyString());

        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED));

        service.cancel(1L, 20L, actionRequest(" 计划变更 "), "k");

        verify(txService).cancel(eq(1L), eq(20L), eq("计划变更"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_fallsBackToCommentRemarkAndNullRequest() {
        when(txService.selectInCompany(1L, 20L))
                .thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT));

        VehicleActionRequest commentOnly = new VehicleActionRequest();
        commentOnly.setComment(" 车辆故障 ");
        service.cancel(1L, 20L, commentOnly, "k");
        verify(txService).cancel(eq(1L), eq(20L), eq("车辆故障"), eq(operator), eq("k"), anyString());

        VehicleActionRequest remarkOnly = new VehicleActionRequest();
        remarkOnly.setRemark("临时调整");
        service.cancel(1L, 20L, remarkOnly, "k");
        verify(txService).cancel(eq(1L), eq(20L), eq("临时调整"), eq(operator), eq("k"), anyString());

        service.cancel(1L, 20L, null, "k");
        verify(txService).cancel(eq(1L), eq(20L), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void detail_mapsDispatchVO() {
        VehicleDispatch dispatch = dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED);
        dispatch.setConfirmedBy(2L);
        dispatch.setConfirmedAt(LocalDateTime.of(2026, 12, 20, 7, 30, 0));
        when(txService.selectInCompany(1L, 20L)).thenReturn(dispatch);

        VehicleDispatchVO vo = service.detail(1L, 20L);

        assertEquals("20", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getSiteId());
        assertEquals("GAD-VDP-000001", vo.getDispatchNo());
        assertEquals("501", vo.getVehicleId());
        assertEquals("601", vo.getDriverId());
        assertEquals("OFFICIAL", vo.getDispatchType());
        assertEquals("APPLICATION", vo.getDispatchSource());
        assertEquals("2026-12-20", vo.getDispatchDate());
        assertEquals("2026-12-20 08:00:00", vo.getPlannedDepartureAt());
        assertEquals("2026-12-20 12:00:00", vo.getPlannedReturnAt());
        assertEquals("2", vo.getConfirmedBy());
        assertEquals("2026-12-20 07:30:00", vo.getConfirmedAt());
        assertEquals(VehicleDispatchConstants.STATUS_CONFIRMED, vo.getDispatchStatus());
        assertEquals("2", vo.getCreatedBy());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleDispatchQuery noCompany = new VehicleDispatchQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleDispatchQuery query = new VehicleDispatchQuery();
        query.setCompanyId(1L);
        query.setKeyword("接送");
        query.setPageSize(500L);
        Page<VehicleDispatch> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        VehicleDispatchVO vo = result.getRecords().get(0);
        assertEquals("20", vo.getId());
        assertEquals("GAD-VDP-000001", vo.getDispatchNo());
        assertEquals(VehicleDispatchConstants.STATUS_DRAFT, vo.getDispatchStatus());
    }

    @Test
    void actions_replayIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(20L);

        service.confirm(1L, 20L, "k");
        service.start(1L, 20L, "k");
        service.markReturned(1L, 20L, "k");
        service.complete(1L, 20L, "k");
        service.cancel(1L, 20L, actionRequest("取消"), "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).confirm(any(), any(), any(), anyString(), anyString());
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
        verify(txService, never()).complete(any(), any(), any(), anyString(), anyString());
        verify(txService, never()).cancel(any(), any(), any(), any(), anyString(), anyString());
    }
}
