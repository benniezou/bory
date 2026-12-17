package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleMeterConstants;
import com.bory.gad.vehicle.operation.domain.VehicleMeterRecord;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.dto.VehicleMeterCreateRequest;
import com.bory.gad.vehicle.operation.dto.VehicleMeterQuery;
import com.bory.gad.vehicle.operation.mapper.VehicleTripMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleMeterServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleMeterTxService;
import com.bory.gad.vehicle.operation.vo.VehicleMeterRecordVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆计量登记/复核编排：编号与增量计算、单调校验（CORRECTION 跳过且必须填修正原因）、
 * 复核一次且修正记录复核人与登记人分离、详情/分页与幂等重放。
 */
class VehicleMeterGuardTest extends VehicleOperationGuardTestBase {

    private VehicleMeterTxService txService;

    private VehicleTripMapper tripMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleMeterServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleMeterTxService.class);
        tripMapper = mock(VehicleTripMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleMeterServiceImpl(txService, tripMapper, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleMeterConstants.NUMBER_METER, null)).thenReturn("GAD-VMR-000001");
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
    }

    private Vehicle vehicle(long companyId, String status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(501L);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag("0");
        return vehicle;
    }

    private VehicleMeterCreateRequest createRequest() {
        VehicleMeterCreateRequest request = new VehicleMeterCreateRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setVehicleId(501L);
        request.setRecordType("periodic");
        request.setRecordedAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        request.setMileageValue(new BigDecimal("1200"));
        request.setOperatingHoursValue(new BigDecimal("60"));
        request.setSourceReference("REF-1");
        return request;
    }

    private VehicleMeterRecord latest(BigDecimal mileage, BigDecimal hours) {
        VehicleMeterRecord record = new VehicleMeterRecord();
        record.setId(1L);
        record.setVehicleId(501L);
        record.setMileageValue(mileage);
        record.setOperatingHoursValue(hours);
        return record;
    }

    private VehicleMeterRecord record(long id, String type, Long recordedBy, Long confirmedBy) {
        VehicleMeterRecord record = new VehicleMeterRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(10L);
        record.setVehicleId(501L);
        record.setTripId(40L);
        record.setRecordNo("GAD-VMR-000001");
        record.setRecordType(type);
        record.setRecordedAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        record.setMileageValue(new BigDecimal("1200"));
        record.setOperatingHoursValue(new BigDecimal("60"));
        record.setMileageDelta(new BigDecimal("100"));
        record.setOperatingHoursDelta(new BigDecimal("5"));
        record.setSourceType(VehicleMeterConstants.SOURCE_MANUAL);
        record.setSourceReference("REF-1");
        record.setRecordedBy(recordedBy);
        record.setConfirmedBy(confirmedBy);
        record.setCreatedAt(LocalDateTime.of(2026, 12, 20, 8, 0, 1));
        return record;
    }

    @Test
    void create_generatesRecordNoAndComputesDeltas() {
        when(txService.latestRecord(501L)).thenReturn(latest(new BigDecimal("1100"), new BigDecimal("55")));
        when(txService.create(any(VehicleMeterRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(50L);

        String result = service.create(createRequest(), "k");

        assertEquals("50", result);
        ArgumentCaptor<VehicleMeterRecord> captor = ArgumentCaptor.forClass(VehicleMeterRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleMeterRecord saved = captor.getValue();
        assertEquals("GAD-VMR-000001", saved.getRecordNo());
        assertEquals(VehicleMeterConstants.RECORD_TYPE_PERIODIC, saved.getRecordType());
        assertEquals(VehicleMeterConstants.SOURCE_MANUAL, saved.getSourceType());
        assertNull(saved.getCorrectionReason());
        assertEquals("REF-1", saved.getSourceReference());
        assertEquals(2L, saved.getRecordedBy());
        assertEquals(0, new BigDecimal("100").compareTo(saved.getMileageDelta()));
        assertEquals(0, new BigDecimal("5").compareTo(saved.getOperatingHoursDelta()));
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(LocalDateTime.of(2026, 12, 20, 8, 0, 0), saved.getRecordedAt());
        verify(numberGenerator).next(VehicleMeterConstants.NUMBER_METER, null);
    }

    @Test
    void create_withoutPreviousRecordLeavesDeltasNull() {
        when(txService.latestRecord(501L)).thenReturn(null);
        when(txService.create(any(VehicleMeterRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(51L);

        String result = service.create(createRequest(), "k");

        assertEquals("51", result);
        ArgumentCaptor<VehicleMeterRecord> captor = ArgumentCaptor.forClass(VehicleMeterRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getMileageDelta());
        assertNull(captor.getValue().getOperatingHoursDelta());
    }

    @Test
    void create_replaysIdempotentResultWithoutReadingLatest() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(66L);

        String result = service.create(createRequest(), "k");

        assertEquals("66", result);
        verify(txService, never()).latestRecord(any());
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesRequiredAndBasicFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleMeterCreateRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleMeterCreateRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleMeterCreateRequest noVehicle = createRequest();
        noVehicle.setVehicleId(null);
        ServiceException exVehicle = assertThrows(ServiceException.class, () -> service.create(noVehicle, "k"));
        assertTrue(exVehicle.getMessage().contains("车辆ID不能为空"));

        VehicleMeterCreateRequest noTime = createRequest();
        noTime.setRecordedAt(null);
        ServiceException exTime = assertThrows(ServiceException.class, () -> service.create(noTime, "k"));
        assertTrue(exTime.getMessage().contains("记录时间不能为空"));
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesRecordTypeAndSourceType() {
        VehicleMeterCreateRequest blankType = createRequest();
        blankType.setRecordType(" ");
        ServiceException exBlank = assertThrows(ServiceException.class, () -> service.create(blankType, "k"));
        assertTrue(exBlank.getMessage().contains("计量记录类型不能为空"));

        VehicleMeterCreateRequest badType = createRequest();
        badType.setRecordType("FLIGHT");
        ServiceException exBadType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exBadType.getMessage().contains("计量记录类型不正确"));

        VehicleMeterCreateRequest badSource = createRequest();
        badSource.setSourceType("DEVICE2");
        ServiceException exBadSource = assertThrows(ServiceException.class, () -> service.create(badSource, "k"));
        assertTrue(exBadSource.getMessage().contains("来源类型不正确，仅支持 MANUAL/TRIP/DEVICE/IMPORT"));
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesReadingsAndCorrectionReason() {
        VehicleMeterCreateRequest bothNull = createRequest();
        bothNull.setMileageValue(null);
        bothNull.setOperatingHoursValue(null);
        ServiceException exBothNull = assertThrows(ServiceException.class, () -> service.create(bothNull, "k"));
        assertTrue(exBothNull.getMessage().contains("里程读数和运行小时读数至少填写一项"));

        VehicleMeterCreateRequest negMileage = createRequest();
        negMileage.setMileageValue(new BigDecimal("-1"));
        ServiceException exNegMileage = assertThrows(ServiceException.class, () -> service.create(negMileage, "k"));
        assertTrue(exNegMileage.getMessage().contains("里程读数不能为负数"));

        VehicleMeterCreateRequest negHours = createRequest();
        negHours.setOperatingHoursValue(new BigDecimal("-1"));
        ServiceException exNegHours = assertThrows(ServiceException.class, () -> service.create(negHours, "k"));
        assertTrue(exNegHours.getMessage().contains("运行小时读数不能为负数"));

        VehicleMeterCreateRequest correctionNoReason = createRequest();
        correctionNoReason.setRecordType("correction");
        ServiceException exReason = assertThrows(ServiceException.class,
                () -> service.create(correctionNoReason, "k"));
        assertTrue(exReason.getMessage().contains("修正原因不能为空"));
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_correctionSkipsMonotonicCheckAndKeepsTrimmedReason() {
        when(txService.latestRecord(501L)).thenReturn(latest(new BigDecimal("5000"), new BigDecimal("500")));
        when(txService.create(any(VehicleMeterRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(52L);
        VehicleMeterCreateRequest request = createRequest();
        request.setRecordType("correction");
        request.setCorrectionReason(" 表显错误 ");

        String result = service.create(request, "k");

        assertEquals("52", result);
        ArgumentCaptor<VehicleMeterRecord> captor = ArgumentCaptor.forClass(VehicleMeterRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(VehicleMeterConstants.RECORD_TYPE_CORRECTION, captor.getValue().getRecordType());
        assertEquals("表显错误", captor.getValue().getCorrectionReason());
    }

    @Test
    void create_rejectsRegressedReadings() {
        when(txService.latestRecord(501L)).thenReturn(latest(new BigDecimal("1300"), new BigDecimal("70")));
        ServiceException exMileage = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMileage.getMessage().contains("里程读数回退，不能小于上次读数"));

        when(txService.latestRecord(501L)).thenReturn(latest(new BigDecimal("1100"), new BigDecimal("70")));
        ServiceException exHours = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exHours.getMessage().contains("运行小时读数回退，不能小于上次读数"));
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsUnusableVehicleAndMissingTrip() {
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
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能登记计量"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        when(tripMapper.selectOne(any())).thenReturn(null);
        VehicleMeterCreateRequest withTrip = createRequest();
        withTrip.setTripId(801L);
        ServiceException exTrip = assertThrows(ServiceException.class, () -> service.create(withTrip, "k"));
        assertTrue(exTrip.getMessage().contains("关联车辆行程不存在或无权访问"));
        verify(txService, never()).create(any(VehicleMeterRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_acceptsExistingTrip() {
        when(tripMapper.selectOne(any())).thenReturn(new VehicleTrip());
        when(txService.create(any(VehicleMeterRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(53L);
        VehicleMeterCreateRequest withTrip = createRequest();
        withTrip.setTripId(801L);

        String result = service.create(withTrip, "k");

        assertEquals("53", result);
        ArgumentCaptor<VehicleMeterRecord> captor = ArgumentCaptor.forClass(VehicleMeterRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(801L, captor.getValue().getTripId());
    }

    @Test
    void confirm_confirmsUnconfirmedRecord() {
        VehicleMeterRecord current = record(50L, VehicleMeterConstants.RECORD_TYPE_PERIODIC, 2L, null);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);

        service.confirm(1L, 50L, "k");

        verify(txService).confirm(eq(1L), eq(current), eq(operator), eq("k"), anyString());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void confirm_rejectsInvalidStates() {
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.confirm(1L, 404L, "k"));
        assertTrue(exMissing.getMessage().contains("计量记录不存在或无权访问"));

        when(txService.selectInCompany(1L, 50L))
                .thenReturn(record(50L, VehicleMeterConstants.RECORD_TYPE_PERIODIC, 100L, 99L));
        ServiceException exConfirmed = assertThrows(ServiceException.class, () -> service.confirm(1L, 50L, "k"));
        assertTrue(exConfirmed.getMessage().contains("计量记录已确认，不能重复确认"));

        when(txService.selectInCompany(1L, 50L))
                .thenReturn(record(50L, VehicleMeterConstants.RECORD_TYPE_CORRECTION, 2L, null));
        ServiceException exSelf = assertThrows(ServiceException.class, () -> service.confirm(1L, 50L, "k"));
        assertTrue(exSelf.getMessage().contains("修正记录的复核人不能与登记人相同"));
        verify(txService, never()).confirm(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_allowsRecorderToConfirmNonCorrection() {
        VehicleMeterRecord current = record(50L, VehicleMeterConstants.RECORD_TYPE_PERIODIC, 2L, null);
        when(txService.selectInCompany(1L, 50L)).thenReturn(current);

        service.confirm(1L, 50L, "k");

        verify(txService).confirm(eq(1L), eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void detail_mapsRecordVO() {
        when(txService.selectInCompany(1L, 50L))
                .thenReturn(record(50L, VehicleMeterConstants.RECORD_TYPE_PERIODIC, 100L, null));

        VehicleMeterRecordVO vo = service.detail(1L, 50L);

        assertEquals("50", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getSiteId());
        assertEquals("501", vo.getVehicleId());
        assertEquals("40", vo.getTripId());
        assertEquals("GAD-VMR-000001", vo.getRecordNo());
        assertEquals(VehicleMeterConstants.RECORD_TYPE_PERIODIC, vo.getRecordType());
        assertEquals("2026-12-20 08:00:00", vo.getRecordedAt());
        assertEquals("1200", vo.getMileageValue());
        assertEquals("60", vo.getOperatingHoursValue());
        assertEquals("100", vo.getMileageDelta());
        assertEquals("5", vo.getOperatingHoursDelta());
        assertEquals(VehicleMeterConstants.SOURCE_MANUAL, vo.getSourceType());
        assertEquals("REF-1", vo.getSourceReference());
        assertEquals("100", vo.getRecordedBy());
        assertNull(vo.getConfirmedBy());
        assertEquals("2026-12-20 08:00:01", vo.getCreatedAt());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleMeterQuery noCompany = new VehicleMeterQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleMeterQuery query = new VehicleMeterQuery();
        query.setCompanyId(1L);
        query.setKeyword("GAD-VMR");
        query.setPageSize(500L);
        Page<VehicleMeterRecord> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                record(50L, VehicleMeterConstants.RECORD_TYPE_PERIODIC, 100L, null)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("50", result.getRecords().get(0).getId());
        assertEquals("GAD-VMR-000001", result.getRecords().get(0).getRecordNo());
    }

    @Test
    void confirm_replaysIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(50L);

        service.confirm(1L, 50L, "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).confirm(any(), any(), any(), anyString(), anyString());
    }
}
