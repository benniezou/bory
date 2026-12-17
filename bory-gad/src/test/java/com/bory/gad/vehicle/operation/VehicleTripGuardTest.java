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
import com.bory.gad.vehicle.operation.constants.VehicleTripConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.domain.VehicleTripStop;
import com.bory.gad.vehicle.operation.dto.VehicleTripDepartRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTripReturnRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripStopInput;
import com.bory.gad.vehicle.operation.dto.VehicleTripUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleDispatchMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleTaskMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleTripServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleTripTxService;
import com.bory.gad.vehicle.operation.vo.VehicleTripDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleTripVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆行程编排：编号默认 PREPARED、车辆/驾驶员/关联单据校验、仅 PREPARED 可改/可取消、
 * 停靠点整体替换（校验序号唯一与类型，仅 PREPARED/DEPARTED 可维护）、登记出车（里程/工时只增不减，
 * 记录出车操作人）、登记收车（计算行驶里程与运行小时增量、异常标识 0/1）、详情含停靠点与幂等重放。
 */
class VehicleTripGuardTest extends VehicleOperationGuardTestBase {

    private VehicleTripTxService txService;

    private VehicleDispatchMapper dispatchMapper;

    private VehicleTaskMapper taskMapper;

    private VehicleApplicationMapper applicationMapper;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleTripServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleTripTxService.class);
        dispatchMapper = mock(VehicleDispatchMapper.class);
        taskMapper = mock(VehicleTaskMapper.class);
        applicationMapper = mock(VehicleApplicationMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleTripServiceImpl(txService, dispatchMapper, taskMapper, applicationMapper,
                vehicleMapper, vehicleDriverMapper, idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleTripConstants.NUMBER_TRIP, null)).thenReturn("GAD-VTR-000001");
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

    private VehicleTripUpsertRequest createRequest() {
        VehicleTripUpsertRequest request = new VehicleTripUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setVehicleId(501L);
        request.setDriverId(601L);
        request.setTripType("official");
        request.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        return request;
    }

    private VehicleTrip trip(long id, String status) {
        VehicleTrip trip = new VehicleTrip();
        trip.setId(id);
        trip.setCompanyId(1L);
        trip.setSiteId(10L);
        trip.setTripNo("GAD-VTR-000001");
        trip.setVehicleId(501L);
        trip.setDriverId(601L);
        trip.setTripType("OFFICIAL");
        trip.setTripStatus(status);
        trip.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        trip.setVersion(0);
        return trip;
    }

    private VehicleTrip departedTrip(long id) {
        VehicleTrip trip = trip(id, VehicleTripConstants.STATUS_DEPARTED);
        trip.setActualDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 5, 0));
        trip.setDepartureMileage(new BigDecimal("1000"));
        trip.setDepartureOperatingHours(new BigDecimal("50"));
        trip.setDepartureOperator(2L);
        return trip;
    }

    private VehicleTripDepartRequest departRequest(BigDecimal mileage, BigDecimal hours) {
        VehicleTripDepartRequest request = new VehicleTripDepartRequest();
        request.setActualDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 5, 0));
        request.setDepartureMileage(mileage);
        request.setDepartureOperatingHours(hours);
        request.setDepartureLocationId(301L);
        request.setDepartureRemark(" 准时出车 ");
        return request;
    }

    private VehicleTripReturnRequest returnRequest(BigDecimal mileage, BigDecimal hours) {
        VehicleTripReturnRequest request = new VehicleTripReturnRequest();
        request.setActualReturnAt(LocalDateTime.of(2026, 12, 20, 17, 0, 0));
        request.setReturnMileage(mileage);
        request.setReturnOperatingHours(hours);
        request.setReturnLocationId(303L);
        request.setReturnRemark(" 安全返回 ");
        request.setAbnormalFlag(1);
        request.setAbnormalDescription(" 爆胎 ");
        return request;
    }

    private VehicleTripStopInput stopInput(int sequence, String type, String address, String description) {
        VehicleTripStopInput input = new VehicleTripStopInput();
        input.setStopSequence(sequence);
        input.setStopType(type);
        input.setLocationId(300L + sequence);
        input.setAddressSnapshot(address);
        input.setStopDescription(description);
        return input;
    }

    @Test
    void create_generatesNumberAndDefaultsPrepared() {
        when(txService.create(any(VehicleTrip.class), eq(operator), eq("k"), anyString()))
                .thenReturn(40L);

        String result = service.create(createRequest(), "k");

        assertEquals("40", result);
        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleTrip saved = captor.getValue();
        assertEquals(VehicleTripConstants.STATUS_PREPARED, saved.getTripStatus());
        assertEquals("GAD-VTR-000001", saved.getTripNo());
        assertEquals(0, saved.getVersion());
        assertEquals("OFFICIAL", saved.getTripType());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(601L, saved.getDriverId());
        assertEquals(LocalDateTime.of(2026, 12, 20, 8, 0, 0), saved.getPlannedDepartureAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_replaysIdempotentResultWithoutGeneratingNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(99L);

        String result = service.create(createRequest(), "k");

        assertEquals("99", result);
        verify(txService, never()).create(any(VehicleTrip.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesRequiredFieldsAndTripType() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleTripUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleTripUpsertRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleTripUpsertRequest noVehicle = createRequest();
        noVehicle.setVehicleId(null);
        ServiceException exVehicle = assertThrows(ServiceException.class, () -> service.create(noVehicle, "k"));
        assertTrue(exVehicle.getMessage().contains("车辆ID不能为空"));

        VehicleTripUpsertRequest noType = createRequest();
        noType.setTripType(" ");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(noType, "k"));
        assertTrue(exType.getMessage().contains("行程类型不能为空"));

        VehicleTripUpsertRequest badType = createRequest();
        badType.setTripType("FLIGHT");
        ServiceException exBadType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exBadType.getMessage().contains("行程类型不正确"));
        verify(txService, never()).create(any(VehicleTrip.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsUnusableVehicleAndInactiveDriver() {
        when(vehicleMapper.selectById(501L)).thenReturn(null);
        ServiceException exMissingVehicle = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exMissingVehicle.getMessage().contains("车辆不存在或已删除"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(2L, "NORMAL"));
        ServiceException exForeignVehicle = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exForeignVehicle.getMessage().contains("车辆不存在或无权访问"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "SCRAPPED"));
        ServiceException exScrapped = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能安排行程"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        when(vehicleDriverMapper.selectById(601L)).thenReturn(null);
        ServiceException exMissingDriver = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exMissingDriver.getMessage().contains("驾驶员不存在或无权访问"));

        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(1L, "SUSPENDED"));
        ServiceException exInactiveDriver = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertTrue(exInactiveDriver.getMessage().contains("驾驶员不是在岗状态（ACTIVE），不能指派"));
        verify(txService, never()).create(any(VehicleTrip.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesLinkedDocuments() {
        VehicleTripUpsertRequest request = createRequest();
        request.setDispatchId(701L);
        ServiceException exDispatch = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exDispatch.getMessage().contains("关联派车单不存在或无权访问"));

        when(dispatchMapper.selectOne(any())).thenReturn(new VehicleDispatch());
        request.setTaskId(801L);
        ServiceException exTask = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exTask.getMessage().contains("关联车辆任务不存在或无权访问"));

        when(taskMapper.selectOne(any())).thenReturn(new VehicleTask());
        request.setApplicationId(901L);
        ServiceException exApplication = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exApplication.getMessage().contains("关联用车申请不存在或无权访问"));

        when(applicationMapper.selectOne(any())).thenReturn(new VehicleApplication());
        when(txService.create(any(VehicleTrip.class), eq(operator), eq("k"), anyString()))
                .thenReturn(41L);

        String result = service.create(request, "k");

        assertEquals("41", result);
        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(701L, captor.getValue().getDispatchId());
        assertEquals(801L, captor.getValue().getTaskId());
        assertEquals(901L, captor.getValue().getApplicationId());
    }

    @Test
    void update_onlyPreparedAllowedAndPatchesFields() {
        VehicleTripUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少车辆行程ID"));

        VehicleTripUpsertRequest missing = createRequest();
        missing.setId(404L);
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(missing, "k"));
        assertTrue(exMissing.getMessage().contains("车辆行程不存在或无权访问"));

        VehicleTripUpsertRequest request = createRequest();
        request.setId(40L);
        request.setTripType(" logistics ");
        request.setDriverId(null);
        when(txService.selectInCompany(1L, 40L))
                .thenReturn(departedTrip(40L));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exStatus.getMessage().contains("仅准备状态的车辆行程可修改"));

        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);

        service.update(request, "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).updatePrepared(eq(1L), eq(prepared), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleTrip patch = captor.getValue();
        assertEquals(40L, patch.getId());
        assertEquals("LOGISTICS", patch.getTripType());
        assertEquals(10L, patch.getSiteId());
        assertEquals(501L, patch.getVehicleId());
        assertNull(patch.getDriverId());
    }

    @Test
    void replaceStops_replacesStopsForPreparedAndDepartedTrips() {
        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);
        List<VehicleTripStopInput> inputs = Arrays.asList(
                stopInput(1, "start", " 总部 ", "起点"),
                stopInput(2, "destination", "客户处", null));

        service.replaceStops(1L, 40L, inputs, "k");

        VehicleTrip departed = departedTrip(40L);
        when(txService.selectInCompany(1L, 40L)).thenReturn(departed);
        service.replaceStops(1L, 40L, Collections.singletonList(stopInput(1, "other", "中转站", "途经")), "k");

        ArgumentCaptor<List<VehicleTripStop>> stopsCaptor = stopsCaptor();
        ArgumentCaptor<VehicleTrip> tripCaptor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService, times(2)).replaceStops(eq(1L), tripCaptor.capture(), stopsCaptor.capture(),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleTripConstants.STATUS_PREPARED, tripCaptor.getAllValues().get(0).getTripStatus());
        assertEquals(VehicleTripConstants.STATUS_DEPARTED, tripCaptor.getAllValues().get(1).getTripStatus());
        List<VehicleTripStop> stops = stopsCaptor.getAllValues().get(0);
        assertEquals(2, stops.size());
        assertEquals(1, stops.get(0).getStopSequence());
        assertEquals(VehicleTripConstants.STOP_START, stops.get(0).getStopType());
        assertEquals("总部", stops.get(0).getAddressSnapshot());
        assertEquals(301L, stops.get(0).getLocationId());
        assertEquals("起点", stops.get(0).getStopDescription());
        assertEquals(2, stops.get(1).getStopSequence());
        assertEquals(VehicleTripConstants.STOP_DESTINATION, stops.get(1).getStopType());
        assertNull(stops.get(1).getStopDescription());
        List<VehicleTripStop> secondStops = stopsCaptor.getAllValues().get(1);
        assertEquals(1, secondStops.size());
        assertEquals(VehicleTripConstants.STOP_OTHER, secondStops.get(0).getStopType());
    }

    @Test
    void replaceStops_validatesSequenceTypeAndAddress() {
        VehicleTripStopInput nullItem = null;
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(nullItem), "k"));
        assertTrue(exNull.getMessage().contains("停靠点信息不能为空"));

        VehicleTripStopInput noSequence = stopInput(1, "start", "总部", null);
        noSequence.setStopSequence(null);
        ServiceException exNoSeq = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(noSequence), "k"));
        assertTrue(exNoSeq.getMessage().contains("停靠顺序必须大于 0"));

        ServiceException exZeroSeq = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(stopInput(0, "start", "总部", null)), "k"));
        assertTrue(exZeroSeq.getMessage().contains("停靠顺序必须大于 0"));

        ServiceException exDup = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Arrays.asList(
                        stopInput(1, "start", "总部", null), stopInput(1, "stop", "中转", null)), "k"));
        assertTrue(exDup.getMessage().contains("停靠顺序不能重复"));

        ServiceException exBlankType = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(stopInput(1, " ", "总部", null)), "k"));
        assertTrue(exBlankType.getMessage().contains("停靠类型不能为空"));

        ServiceException exBadType = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(stopInput(1, "HUB", "总部", null)), "k"));
        assertTrue(exBadType.getMessage().contains("停靠类型不正确"));

        StringBuilder longAddress = new StringBuilder();
        for (int i = 0; i < 501; i++) {
            longAddress.append('a');
        }
        ServiceException exLongAddress = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L,
                        Collections.singletonList(stopInput(1, "start", longAddress.toString(), null)), "k"));
        assertTrue(exLongAddress.getMessage().contains("地址快照超长，最多 500 字符"));
        verify(txService, never()).replaceStops(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void replaceStops_nullListTreatedAsEmpty() {
        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);

        service.replaceStops(1L, 40L, null, "k");

        ArgumentCaptor<List<VehicleTripStop>> stopsCaptor = stopsCaptor();
        verify(txService).replaceStops(eq(1L), eq(prepared), stopsCaptor.capture(), eq(operator), eq("k"),
                anyString());
        assertTrue(stopsCaptor.getValue().isEmpty());
    }

    @Test
    void replaceStops_rejectsNonEditableStatus() {
        when(txService.selectInCompany(1L, 40L))
                .thenReturn(trip(40L, VehicleTripConstants.STATUS_RETURNED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceStops(1L, 40L, Collections.singletonList(stopInput(1, "start", "总部", null)), "k"));

        assertTrue(ex.getMessage().contains("仅准备或已出发状态的行程可维护停靠点"));
        verify(txService, never()).replaceStops(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void depart_movesPreparedToDeparted() {
        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);

        service.depart(1L, 40L, departRequest(new BigDecimal("1200"), new BigDecimal("55")), "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).depart(eq(1L), eq(prepared), captor.capture(), eq(operator), eq("k"), anyString());
        VehicleTrip patch = captor.getValue();
        assertEquals(LocalDateTime.of(2026, 12, 20, 8, 5, 0), patch.getActualDepartureAt());
        assertEquals(0, new BigDecimal("1200").compareTo(patch.getDepartureMileage()));
        assertEquals(0, new BigDecimal("55").compareTo(patch.getDepartureOperatingHours()));
        assertEquals(301L, patch.getDepartureLocationId());
        assertEquals(2L, patch.getDepartureOperator());
        assertEquals("准时出车", patch.getDepartureRemark());
        verify(vehicleMapper).selectById(501L);
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void depart_withNullRequestUsesCurrentTimeAndOperator() {
        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);

        service.depart(1L, 40L, null, "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).depart(eq(1L), eq(prepared), captor.capture(), eq(operator), eq("k"), anyString());
        VehicleTrip patch = captor.getValue();
        assertNotNull(patch.getActualDepartureAt());
        assertEquals(2L, patch.getDepartureOperator());
        assertNull(patch.getDepartureMileage());
        assertNull(patch.getDepartureOperatingHours());
        verify(vehicleMapper, never()).selectById(any());
    }

    @Test
    void depart_rejectsNonPreparedStatus() {
        when(txService.selectInCompany(1L, 40L)).thenReturn(departedTrip(40L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.depart(1L, 40L, departRequest(null, null), "k"));

        assertTrue(ex.getMessage().contains("仅准备状态的车辆行程可登记出车"));
        verify(txService, never()).depart(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void depart_rejectsNegativeAndRegressedReadings() {
        VehicleTrip prepared = trip(40L, VehicleTripConstants.STATUS_PREPARED);
        when(txService.selectInCompany(1L, 40L)).thenReturn(prepared);

        ServiceException exMileage = assertThrows(ServiceException.class,
                () -> service.depart(1L, 40L, departRequest(new BigDecimal("-1"), null), "k"));
        assertTrue(exMileage.getMessage().contains("出车里程不能为负数"));

        ServiceException exHours = assertThrows(ServiceException.class,
                () -> service.depart(1L, 40L, departRequest(null, new BigDecimal("-1")), "k"));
        assertTrue(exHours.getMessage().contains("出车运行小时不能为负数"));

        ServiceException exMileageRegress = assertThrows(ServiceException.class,
                () -> service.depart(1L, 40L, departRequest(new BigDecimal("900"), null), "k"));
        assertTrue(exMileageRegress.getMessage().contains("出车里程不能低于车辆当前里程"));

        ServiceException exHoursRegress = assertThrows(ServiceException.class,
                () -> service.depart(1L, 40L, departRequest(null, new BigDecimal("40")), "k"));
        assertTrue(exHoursRegress.getMessage().contains("出车运行小时不能低于车辆当前运行小时"));
        verify(txService, never()).depart(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void returnTrip_movesDepartedToReturnedAndComputesDeltas() {
        VehicleTrip departed = departedTrip(40L);
        when(txService.selectInCompany(1L, 40L)).thenReturn(departed);

        service.returnTrip(1L, 40L, returnRequest(new BigDecimal("1250"), new BigDecimal("58")), "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).returnTrip(eq(1L), eq(departed), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleTrip patch = captor.getValue();
        assertEquals(LocalDateTime.of(2026, 12, 20, 17, 0, 0), patch.getActualReturnAt());
        assertEquals(0, new BigDecimal("1250").compareTo(patch.getReturnMileage()));
        assertEquals(0, new BigDecimal("58").compareTo(patch.getReturnOperatingHours()));
        assertEquals(0, new BigDecimal("250").compareTo(patch.getMileageDistance()));
        assertEquals(0, new BigDecimal("8").compareTo(patch.getOperatingHoursUsed()));
        assertEquals(303L, patch.getReturnLocationId());
        assertEquals(2L, patch.getReturnOperator());
        assertEquals("安全返回", patch.getReturnRemark());
        assertEquals(1, patch.getAbnormalFlag());
        assertEquals("爆胎", patch.getAbnormalDescription());
    }

    @Test
    void returnTrip_nullRequestDefaultsAbnormalFlagZero() {
        VehicleTrip departed = departedTrip(40L);
        when(txService.selectInCompany(1L, 40L)).thenReturn(departed);

        service.returnTrip(1L, 40L, null, "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).returnTrip(eq(1L), eq(departed), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleTrip patch = captor.getValue();
        assertNotNull(patch.getActualReturnAt());
        assertEquals(0, patch.getAbnormalFlag());
        assertEquals(2L, patch.getReturnOperator());
        assertNull(patch.getReturnMileage());
        assertNull(patch.getMileageDistance());
    }

    @Test
    void returnTrip_rejectsNonDepartedStatusAndBadAbnormalFlag() {
        when(txService.selectInCompany(1L, 40L))
                .thenReturn(trip(40L, VehicleTripConstants.STATUS_PREPARED));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, returnRequest(null, null), "k"));
        assertTrue(exStatus.getMessage().contains("仅已出发的车辆行程可登记收车"));

        when(txService.selectInCompany(1L, 40L)).thenReturn(departedTrip(40L));
        VehicleTripReturnRequest badFlag = returnRequest(new BigDecimal("1250"), new BigDecimal("58"));
        badFlag.setAbnormalFlag(2);
        ServiceException exFlag = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, badFlag, "k"));
        assertTrue(exFlag.getMessage().contains("是否异常标识不正确，仅支持 0 或 1"));
        verify(txService, never()).returnTrip(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void returnTrip_rejectsNegativeAndRegressedReadings() {
        when(txService.selectInCompany(1L, 40L)).thenReturn(departedTrip(40L));

        ServiceException exNegMileage = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, returnRequest(new BigDecimal("-1"), null), "k"));
        assertTrue(exNegMileage.getMessage().contains("收车里程不能为负数"));

        ServiceException exRegressMileage = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, returnRequest(new BigDecimal("900"), null), "k"));
        assertTrue(exRegressMileage.getMessage().contains("收车里程不能小于出车里程"));

        ServiceException exNegHours = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, returnRequest(null, new BigDecimal("-1")), "k"));
        assertTrue(exNegHours.getMessage().contains("收车运行小时不能为负数"));

        ServiceException exRegressHours = assertThrows(ServiceException.class,
                () -> service.returnTrip(1L, 40L, returnRequest(null, new BigDecimal("40")), "k"));
        assertTrue(exRegressHours.getMessage().contains("收车运行小时不能小于出车运行小时"));
        verify(txService, never()).returnTrip(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void complete_requiresReturnedAndTransitionsToCompleted() {
        when(txService.selectInCompany(1L, 40L)).thenReturn(departedTrip(40L));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 40L, "k"));
        assertTrue(ex.getMessage().contains("仅已收车的车辆行程可完成"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 40L))
                .thenReturn(trip(40L, VehicleTripConstants.STATUS_RETURNED));

        service.complete(1L, 40L, "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).transition(eq(1L), eq(40L), eq(VehicleTripConstants.STATUS_RETURNED),
                captor.capture(), eq(VehicleTripConstants.ACTION_COMPLETE), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleTripConstants.STATUS_COMPLETED, captor.getValue().getTripStatus());
    }

    @Test
    void cancel_requiresPreparedAndTransitionsToCancelled() {
        when(txService.selectInCompany(1L, 40L)).thenReturn(departedTrip(40L));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.cancel(1L, 40L, "k"));
        assertTrue(ex.getMessage().contains("仅准备状态的车辆行程可取消"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 40L))
                .thenReturn(trip(40L, VehicleTripConstants.STATUS_PREPARED));

        service.cancel(1L, 40L, "k");

        ArgumentCaptor<VehicleTrip> captor = ArgumentCaptor.forClass(VehicleTrip.class);
        verify(txService).transition(eq(1L), eq(40L), eq(VehicleTripConstants.STATUS_PREPARED),
                captor.capture(), eq(VehicleTripConstants.ACTION_CANCEL), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleTripConstants.STATUS_CANCELLED, captor.getValue().getTripStatus());
    }

    @Test
    void detail_includesStops() {
        VehicleTrip current = trip(40L, VehicleTripConstants.STATUS_DEPARTED);
        current.setDepartureMileage(new BigDecimal("1000"));
        when(txService.selectInCompany(1L, 40L)).thenReturn(current);
        VehicleTripStop stop = new VehicleTripStop();
        stop.setId(1L);
        stop.setTripId(40L);
        stop.setStopSequence(1);
        stop.setStopType(VehicleTripConstants.STOP_START);
        stop.setLocationId(301L);
        stop.setAddressSnapshot("总部");
        stop.setStopDescription("起点");
        when(txService.listStops(40L)).thenReturn(Collections.singletonList(stop));

        VehicleTripDetailVO detail = service.detail(1L, 40L);

        assertEquals("40", detail.getId());
        assertEquals("1", detail.getCompanyId());
        assertEquals("GAD-VTR-000001", detail.getTripNo());
        assertEquals("501", detail.getVehicleId());
        assertEquals("601", detail.getDriverId());
        assertEquals(VehicleTripConstants.STATUS_DEPARTED, detail.getTripStatus());
        assertEquals("2026-12-20 08:00:00", detail.getPlannedDepartureAt());
        assertEquals("1000", detail.getDepartureMileage());
        assertEquals(1, detail.getStops().size());
        assertEquals("1", detail.getStops().get(0).getId());
        assertEquals(1, detail.getStops().get(0).getStopSequence());
        assertEquals(VehicleTripConstants.STOP_START, detail.getStops().get(0).getStopType());
        assertEquals("总部", detail.getStops().get(0).getAddressSnapshot());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleTripQuery noCompany = new VehicleTripQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleTripQuery query = new VehicleTripQuery();
        query.setCompanyId(1L);
        query.setKeyword("GAD-VTR");
        query.setPageSize(500L);
        Page<VehicleTrip> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                trip(40L, VehicleTripConstants.STATUS_PREPARED)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        VehicleTripVO vo = result.getRecords().get(0);
        assertEquals("40", vo.getId());
        assertEquals("GAD-VTR-000001", vo.getTripNo());
        assertEquals(VehicleTripConstants.STATUS_PREPARED, vo.getTripStatus());
    }

    @Test
    void actions_replayIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(40L);

        service.replaceStops(1L, 40L, Collections.singletonList(stopInput(1, "start", "总部", null)), "k");
        service.depart(1L, 40L, departRequest(null, null), "k");
        service.returnTrip(1L, 40L, returnRequest(null, null), "k");
        service.complete(1L, 40L, "k");
        service.cancel(1L, 40L, "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).replaceStops(any(), any(), any(), any(), anyString(), anyString());
        verify(txService, never()).depart(any(), any(), any(), any(), anyString(), anyString());
        verify(txService, never()).returnTrip(any(), any(), any(), any(), anyString(), anyString());
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<List<VehicleTripStop>> stopsCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    }
}
