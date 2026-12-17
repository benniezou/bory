package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleCheckConstants;
import com.bory.gad.vehicle.archive.domain.VehicleCheckRecord;
import com.bory.gad.vehicle.archive.dto.VehicleCheckCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleCheckQuery;
import com.bory.gad.vehicle.archive.mapper.VehicleCheckRecordMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleCheckServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleCheckTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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

/**
 * 车辆日常检查：GAD_VEHICLE_CHECK 编号生成、异常项/限用默认值、字段/数值校验、
 * 车辆归属、复核一次性及幂等重放（重放不得消耗编号）/公司隔离。
 */
class VehicleCheckGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleCheckTxService txService;

    private VehicleCheckRecordMapper checkMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleCheckServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleCheckTxService.class);
        checkMapper = mock(VehicleCheckRecordMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleCheckServiceImpl(txService, checkMapper, vehicleMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleCheckConstants.NUMBER_BIZ, null)).thenReturn("GAD-VCK-000001");
    }

    private Vehicle vehicle(long id, long companyId, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleCheckCreateRequest request() {
        VehicleCheckCreateRequest request = new VehicleCheckCreateRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(9L);
        request.setCheckType("daily");
        request.setCheckAt(LocalDateTime.of(2026, 6, 1, 8, 30));
        request.setCheckerId(7L);
        request.setCheckerName("李四");
        request.setMileageReading(new BigDecimal("1000.00"));
        request.setOperatingHours(new BigDecimal("20.00"));
        request.setCheckResult("pass");
        return request;
    }

    private VehicleCheckRecord record(long id, Long confirmedBy) {
        VehicleCheckRecord record = new VehicleCheckRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setVehicleId(9L);
        record.setCheckNo("GAD-VCK-000001");
        record.setCheckResult("PASS");
        record.setConfirmedBy(confirmedBy);
        return record;
    }

    @Test
    void create_generatesCheckNoAndDefaults() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleCheckRecord.class), eq(operator), eq("k"), anyString())).thenReturn(701L);

        String result = service.create(request(), "k");

        assertEquals("701", result);
        ArgumentCaptor<VehicleCheckRecord> captor = ArgumentCaptor.forClass(VehicleCheckRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleCheckRecord saved = captor.getValue();
        assertEquals("GAD-VCK-000001", saved.getCheckNo());
        assertEquals(0, saved.getDefectCount());
        assertEquals(VehicleCheckConstants.RESTRICTED_NO, saved.getVehicleRestricted());
        assertEquals(VehicleCheckConstants.RESULT_PASS, saved.getCheckResult());
        assertEquals("DAILY", saved.getCheckType());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3L, saved.getSiteId());
        assertEquals(9L, saved.getVehicleId());
        assertEquals(7L, saved.getCheckerId());
        assertEquals("李四", saved.getCheckerName());
        verify(numberGenerator).next(VehicleCheckConstants.NUMBER_BIZ, null);
    }

    @Test
    void create_validatesRequiredFieldsAndEnums() {
        VehicleCheckCreateRequest badType = request();
        badType.setCheckType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("检查类型不正确"));

        VehicleCheckCreateRequest noTime = request();
        noTime.setCheckAt(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTime, "k"))
                .getMessage().contains("检查时间不能为空"));

        VehicleCheckCreateRequest noChecker = request();
        noChecker.setCheckerId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noChecker, "k"))
                .getMessage().contains("检查人ID不能为空"));

        VehicleCheckCreateRequest noCheckerName = request();
        noCheckerName.setCheckerName(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noCheckerName, "k"))
                .getMessage().contains("检查人姓名不能为空"));

        VehicleCheckCreateRequest badResult = request();
        badResult.setCheckResult("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badResult, "k"))
                .getMessage().contains("检查结果不正确"));
    }

    @Test
    void create_validatesCountsAndNumbers() {
        VehicleCheckCreateRequest negativeMileage = request();
        negativeMileage.setMileageReading(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeMileage, "k"))
                .getMessage().contains("检查时里程不能为负数"));

        VehicleCheckCreateRequest negativeHours = request();
        negativeHours.setOperatingHours(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeHours, "k"))
                .getMessage().contains("检查时运行小时不能为负数"));

        VehicleCheckCreateRequest negativeDefects = request();
        negativeDefects.setDefectCount(-1);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeDefects, "k"))
                .getMessage().contains("异常项数量不能为负数"));

        VehicleCheckCreateRequest badRestricted = request();
        badRestricted.setVehicleRestricted(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badRestricted, "k"))
                .getMessage().contains("是否限制继续使用只能为 0 或 1"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_requiresVehicleInCompany() {
        when(vehicleMapper.selectById(9L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 2L, "0"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "2"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));
        verify(txService, never()).create(any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void confirm_requiresUnconfirmedAndTransitions() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(record(10L, 8L));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 10L, "k"))
                .getMessage().contains("车辆检查记录已复核，不能重复确认"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(record(11L, null));
        service.confirm(1L, 11L, "k");

        verify(txService).confirm(eq(1L), eq(11L), eq(operator), eq("k"), anyString());
    }

    @Test
    void confirm_replayAndNotFound() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(68L);
        service.confirm(1L, 10L, "k");
        verify(txService, never()).confirm(any(), any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("车辆检查记录不存在或无权访问"));
    }

    @Test
    void create_replaySkipsNumberGeneration() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(56L);

        assertEquals("56", service.create(request(), "k"));

        verify(txService, never()).create(any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(vehicleMapper, never()).selectById(any());
    }

    @Test
    void queryGuards() {
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleCheckQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(null, 10L))
                .getMessage().contains("缺少公司ID"));
        when(txService.selectInCompany(1L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, 10L))
                .getMessage().contains("车辆检查记录不存在或无权访问"));
    }
}
