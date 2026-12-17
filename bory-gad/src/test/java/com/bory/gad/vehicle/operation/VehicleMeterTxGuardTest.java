package com.bory.gad.vehicle.operation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleMeterConstants;
import com.bory.gad.vehicle.operation.domain.VehicleMeterRecord;
import com.bory.gad.vehicle.operation.mapper.VehicleMeterRecordMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleMeterTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 计量记录写事务：新建/复核 CAS、车辆里程工时缓存回写（非修正新建与修正复核回写、修正新建不回写、
 * 缺失一侧从车辆缓存补齐）、行程联动 recordForTrip、编号冲突翻译、审计与幂等键落库。
 */
class VehicleMeterTxGuardTest extends VehicleOperationGuardTestBase {

    private static final String BIZ = VehicleMeterConstants.BIZ_METER;

    private VehicleMeterRecordMapper meterMapper;

    private VehicleMapper vehicleMapper;

    private BusinessNumberGenerator numberGenerator;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private VehicleMeterTxService txService;

    @BeforeEach
    void setUp() {
        meterMapper = mock(VehicleMeterRecordMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new VehicleMeterTxService(meterMapper, vehicleMapper, numberGenerator, auditTrail,
                idempotencyGuard);
        when(meterMapper.update(any(), any())).thenReturn(1);
        when(meterMapper.insert(any(VehicleMeterRecord.class))).thenReturn(1);
        when(numberGenerator.next(VehicleMeterConstants.NUMBER_METER, null)).thenReturn("GAD-VMR-000001");
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private VehicleMeterRecord record(long id, long companyId, String recordType,
                                      BigDecimal mileage, BigDecimal hours) {
        VehicleMeterRecord record = new VehicleMeterRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setSiteId(10L);
        record.setVehicleId(501L);
        record.setRecordNo("GAD-VMR-000001");
        record.setRecordType(recordType);
        record.setMileageValue(mileage);
        record.setOperatingHoursValue(hours);
        record.setRecordedBy(100L);
        return record;
    }

    private Vehicle vehicle(BigDecimal mileage, BigDecimal hours) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(501L);
        vehicle.setCompanyId(1L);
        vehicle.setCurrentMileageKm(mileage);
        vehicle.setCurrentWorkHours(hours);
        return vehicle;
    }

    @Test
    void create_insertsRecordRefreshesCacheAuditsAndRecordsIdempotency() {
        VehicleMeterRecord record = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), bd("60"));

        Long result = txService.create(record, operator, "k", "fp");

        assertEquals(50L, result);
        assertNotNull(record.getCreatedAt());
        verify(meterMapper).insert(eq(record));
        verify(vehicleMapper).refreshMeterCache(501L, bd("1200"), bd("60"), 50L);
        verify(vehicleMapper, never()).selectById(any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(50L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleMeterConstants.RECORD_TYPE_PERIODIC), eq(VehicleMeterConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 50L, 1L, 2L);
    }

    @Test
    void create_correctionSkipsCacheRefresh() {
        VehicleMeterRecord record = record(51L, 1L, VehicleMeterConstants.RECORD_TYPE_CORRECTION,
                bd("1200"), bd("60"));

        Long result = txService.create(record, operator, "k", "fp");

        assertEquals(51L, result);
        verify(vehicleMapper, never()).refreshMeterCache(any(), any(), any(), any());
        verify(vehicleMapper, never()).selectById(any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(51L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleMeterConstants.RECORD_TYPE_CORRECTION), eq(VehicleMeterConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 51L, 1L, 2L);
    }

    @Test
    void create_duplicateKeyTranslated() {
        when(meterMapper.insert(any(VehicleMeterRecord.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        VehicleMeterRecord record = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), bd("60"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(record, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("计量记录编号已存在"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void confirm_alreadyConfirmedAndSelfCorrectionRejected() {
        VehicleMeterRecord confirmed = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), bd("60"));
        confirmed.setConfirmedBy(99L);
        ServiceException exConfirmed = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, confirmed, operator, "k", "fp"));
        assertTrue(exConfirmed.getMessage().contains("计量记录已确认，不能重复确认"));

        VehicleMeterRecord correction = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_CORRECTION,
                bd("1200"), bd("60"));
        correction.setRecordedBy(2L);
        ServiceException exSelf = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, correction, operator, "k", "fp"));
        assertTrue(exSelf.getMessage().contains("修正记录的复核人不能与登记人相同"));

        verify(meterMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void confirm_updatesConfirmedByRefreshesCorrectionCacheAndAudits() {
        VehicleMeterRecord correction = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_CORRECTION,
                bd("1200"), bd("60"));

        txService.confirm(1L, correction, operator, "k", "fp");

        verify(meterMapper).update(isNull(), any());
        verify(vehicleMapper).refreshMeterCache(501L, bd("1200"), bd("60"), 50L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(50L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleMeterConstants.RECORD_TYPE_CORRECTION), eq(VehicleMeterConstants.STATUS_CONFIRMED),
                eq(VehicleMeterConstants.ACTION_CONFIRM), eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 50L, 1L, 2L);
    }

    @Test
    void confirm_nonCorrectionUpdatesWithoutCacheRefresh() {
        VehicleMeterRecord periodic = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), bd("60"));

        txService.confirm(1L, periodic, operator, "k", "fp");

        verify(meterMapper).update(isNull(), any());
        verify(vehicleMapper, never()).refreshMeterCache(any(), any(), any(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(50L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleMeterConstants.RECORD_TYPE_PERIODIC), eq(VehicleMeterConstants.STATUS_CONFIRMED),
                eq(VehicleMeterConstants.ACTION_CONFIRM), eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 50L, 1L, 2L);
    }

    @Test
    void confirm_casFailureThrowsAndSkipsSideEffects() {
        when(meterMapper.update(any(), any())).thenReturn(0);
        VehicleMeterRecord periodic = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), bd("60"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, periodic, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
        verify(vehicleMapper, never()).refreshMeterCache(any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void recordForTrip_insertsRecordWithDeltasRefreshesCacheAndAudits() {
        VehicleMeterRecord previous = record(1L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1000"), bd("50"));
        when(meterMapper.selectOne(any())).thenReturn(previous);
        when(meterMapper.insert(any(VehicleMeterRecord.class))).thenAnswer(inv -> {
            VehicleMeterRecord inserted = inv.getArgument(0);
            inserted.setId(88L);
            return 1;
        });
        LocalDateTime recordedAt = LocalDateTime.of(2026, 12, 20, 8, 0, 0);

        Long id = txService.recordForTrip(1L, 10L, 501L, 40L, VehicleMeterConstants.RECORD_TYPE_DEPARTURE,
                VehicleMeterConstants.SOURCE_TRIP, "GAD-VTR-000001", recordedAt, bd("1050"), bd("52"),
                operator);

        assertEquals(88L, id);
        ArgumentCaptor<VehicleMeterRecord> captor = ArgumentCaptor.forClass(VehicleMeterRecord.class);
        verify(meterMapper).insert(captor.capture());
        VehicleMeterRecord saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(40L, saved.getTripId());
        assertEquals("GAD-VMR-000001", saved.getRecordNo());
        assertEquals(VehicleMeterConstants.RECORD_TYPE_DEPARTURE, saved.getRecordType());
        assertEquals(recordedAt, saved.getRecordedAt());
        assertEquals(0, bd("1050").compareTo(saved.getMileageValue()));
        assertEquals(0, bd("52").compareTo(saved.getOperatingHoursValue()));
        assertEquals(0, bd("50").compareTo(saved.getMileageDelta()));
        assertEquals(0, bd("2").compareTo(saved.getOperatingHoursDelta()));
        assertEquals(VehicleMeterConstants.SOURCE_TRIP, saved.getSourceType());
        assertEquals("GAD-VTR-000001", saved.getSourceReference());
        assertEquals(2L, saved.getRecordedBy());
        assertNotNull(saved.getCreatedAt());
        verify(vehicleMapper).refreshMeterCache(501L, bd("1050"), bd("52"), 88L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(88L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleMeterConstants.RECORD_TYPE_DEPARTURE), eq(VehicleMeterConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void recordForTrip_returnsNullWhenBothReadingsMissing() {
        Long id = txService.recordForTrip(1L, 10L, 501L, 40L, VehicleMeterConstants.RECORD_TYPE_DEPARTURE,
                VehicleMeterConstants.SOURCE_TRIP, "GAD-VTR-000001", LocalDateTime.of(2026, 12, 20, 8, 0, 0),
                null, null, operator);

        assertNull(id);
        verify(meterMapper, never()).selectOne(any());
        verify(meterMapper, never()).insert(any(VehicleMeterRecord.class));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
    }

    @Test
    void recordForTrip_rejectsRegressedReadings() {
        VehicleMeterRecord previous = record(1L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1000"), bd("50"));
        when(meterMapper.selectOne(any())).thenReturn(previous);
        LocalDateTime recordedAt = LocalDateTime.of(2026, 12, 20, 8, 0, 0);

        ServiceException exMileage = assertThrows(ServiceException.class,
                () -> txService.recordForTrip(1L, 10L, 501L, 40L, VehicleMeterConstants.RECORD_TYPE_DEPARTURE,
                        VehicleMeterConstants.SOURCE_TRIP, "GAD-VTR-000001", recordedAt, bd("900"),
                        bd("52"), operator));
        assertTrue(exMileage.getMessage().contains("里程读数回退，不能小于上次读数"));

        ServiceException exHours = assertThrows(ServiceException.class,
                () -> txService.recordForTrip(1L, 10L, 501L, 40L, VehicleMeterConstants.RECORD_TYPE_DEPARTURE,
                        VehicleMeterConstants.SOURCE_TRIP, "GAD-VTR-000001", recordedAt, bd("1050"),
                        bd("40"), operator));
        assertTrue(exHours.getMessage().contains("运行小时读数回退，不能小于上次读数"));
        verify(meterMapper, never()).insert(any(VehicleMeterRecord.class));
    }

    @Test
    void refreshVehicleCache_fillsMissingSideFromVehicleCache() {
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(bd("1000"), bd("60")));
        VehicleMeterRecord record = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                bd("1200"), null);

        Long result = txService.create(record, operator, "k", "fp");

        assertEquals(50L, result);
        verify(vehicleMapper).selectById(501L);
        verify(vehicleMapper).refreshMeterCache(501L, bd("1200"), bd("60"), 50L);
    }

    @Test
    void refreshVehicleCache_skipsWhenFallbackStillIncomplete() {
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(null, bd("60")));
        VehicleMeterRecord record = record(50L, 1L, VehicleMeterConstants.RECORD_TYPE_PERIODIC,
                null, bd("60"));

        Long result = txService.create(record, operator, "k", "fp");

        assertEquals(50L, result);
        verify(vehicleMapper).selectById(501L);
        verify(vehicleMapper, never()).refreshMeterCache(any(), any(), any(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(50L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleMeterConstants.RECORD_TYPE_PERIODIC), eq(VehicleMeterConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 50L, 1L, 2L);
    }
}
