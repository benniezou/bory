package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleInsuranceConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInsurance;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceQuery;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleInsuranceMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleInsuranceServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleInsuranceTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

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

/**
 * 车辆保险：ACTIVE 默认值、车辆归属/保单号唯一、仅 ACTIVE 可改且车辆不可变、
 * ACTIVE→CANCELLED 取消流转、幂等重放与公司隔离。
 */
class VehicleInsuranceGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleInsuranceTxService txService;

    private VehicleInsuranceMapper insuranceMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private VehicleInsuranceServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleInsuranceTxService.class);
        insuranceMapper = mock(VehicleInsuranceMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new VehicleInsuranceServiceImpl(txService, insuranceMapper, vehicleMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(insuranceMapper.selectCount(any())).thenReturn(0L);
    }

    private Vehicle vehicle(long id, long companyId, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleInsuranceUpsertRequest request() {
        VehicleInsuranceUpsertRequest request = new VehicleInsuranceUpsertRequest();
        request.setCompanyId(1L);
        request.setVehicleId(9L);
        request.setInsuranceType("compulsory");
        request.setInsuranceCompany("平安保险");
        request.setPolicyNo("POL-001");
        request.setInsuredAmount(new BigDecimal("100000.00"));
        request.setPremiumAmount(new BigDecimal("2000.00"));
        request.setCurrencyCode("CNY");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private VehicleInsurance insurance(long id, String status) {
        VehicleInsurance insurance = new VehicleInsurance();
        insurance.setId(id);
        insurance.setCompanyId(1L);
        insurance.setVehicleId(9L);
        insurance.setPolicyNo("POL-001");
        insurance.setInsuranceStatus(status);
        return insurance;
    }

    @Test
    void create_forcesActiveAndSaves() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleInsurance.class), eq(operator), eq("k"), anyString())).thenReturn(501L);

        String result = service.create(request(), "k");

        assertEquals("501", result);
        ArgumentCaptor<VehicleInsurance> captor = ArgumentCaptor.forClass(VehicleInsurance.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleInsurance saved = captor.getValue();
        assertEquals(VehicleInsuranceConstants.STATUS_ACTIVE, saved.getInsuranceStatus());
        assertEquals("COMPULSORY", saved.getInsuranceType());
        assertEquals("平安保险", saved.getInsuranceCompany());
        assertEquals("POL-001", saved.getPolicyNo());
        assertEquals(0, new BigDecimal("100000.00").compareTo(saved.getInsuredAmount()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(saved.getPremiumAmount()));
        assertEquals(1L, saved.getCompanyId());
        assertEquals(9L, saved.getVehicleId());
    }

    @Test
    void create_requiresVehicleAndValidatesRequiredFields() {
        when(vehicleMapper.selectById(9L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        VehicleInsuranceUpsertRequest badType = request();
        badType.setInsuranceType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("保险类型不正确"));

        VehicleInsuranceUpsertRequest noCompany = request();
        noCompany.setInsuranceCompany(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noCompany, "k"))
                .getMessage().contains("保险公司不能为空"));

        VehicleInsuranceUpsertRequest noPolicy = request();
        noPolicy.setPolicyNo(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noPolicy, "k"))
                .getMessage().contains("保单号不能为空"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_validatesDatesAndAmounts() {
        VehicleInsuranceUpsertRequest negativeInsured = request();
        negativeInsured.setInsuredAmount(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeInsured, "k"))
                .getMessage().contains("保险金额不能为负数"));

        VehicleInsuranceUpsertRequest negativePremium = request();
        negativePremium.setPremiumAmount(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativePremium, "k"))
                .getMessage().contains("保费不能为负数"));

        VehicleInsuranceUpsertRequest noFrom = request();
        noFrom.setEffectiveFrom(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noFrom, "k"))
                .getMessage().contains("保险开始日期不能为空"));

        VehicleInsuranceUpsertRequest noTo = request();
        noTo.setEffectiveTo(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTo, "k"))
                .getMessage().contains("保险结束日期不能为空"));

        VehicleInsuranceUpsertRequest reversed = request();
        reversed.setEffectiveTo(LocalDate.of(2025, 12, 31));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("保险结束日期不能早于开始日期"));
    }

    @Test
    void create_rejectsDuplicatePolicyNo() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(insuranceMapper.selectCount(any())).thenReturn(1L);

        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("保单号已存在"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_onlyActiveAllowed() {
        VehicleInsuranceUpsertRequest cancelledRequest = request();
        cancelledRequest.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(insurance(10L, VehicleInsuranceConstants.STATUS_CANCELLED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(cancelledRequest, "k"))
                .getMessage().contains("仅生效状态的车辆保险可修改，当前状态：CANCELLED"));

        VehicleInsuranceUpsertRequest expiredRequest = request();
        expiredRequest.setId(11L);
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(insurance(11L, VehicleInsuranceConstants.STATUS_EXPIRED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(expiredRequest, "k"))
                .getMessage().contains("仅生效状态的车辆保险可修改，当前状态：EXPIRED"));
        verify(txService, never()).updateActive(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_activeSucceedsAndVehicleImmutable() {
        VehicleInsurance current = insurance(12L, VehicleInsuranceConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 12L)).thenReturn(current);

        VehicleInsuranceUpsertRequest changeVehicle = request();
        changeVehicle.setId(12L);
        changeVehicle.setVehicleId(99L);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(changeVehicle, "k"))
                .getMessage().contains("保险所属车辆不允许修改"));

        VehicleInsuranceUpsertRequest request = request();
        request.setId(12L);
        request.setVehicleId(null);
        request.setPremiumAmount(new BigDecimal("2500.00"));
        service.update(request, "k");

        ArgumentCaptor<VehicleInsurance> captor = ArgumentCaptor.forClass(VehicleInsurance.class);
        verify(txService).updateActive(eq(1L), eq(current), captor.capture(), eq(operator),
                eq("k"), anyString());
        VehicleInsurance patch = captor.getValue();
        assertEquals(12L, patch.getId());
        assertEquals(9L, patch.getVehicleId());
        assertEquals("POL-001", patch.getPolicyNo());
        assertEquals(0, new BigDecimal("2500.00").compareTo(patch.getPremiumAmount()));
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void cancel_requiresActiveAndTransitions() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(insurance(10L, VehicleInsuranceConstants.STATUS_CANCELLED));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 10L, "退保", "k"))
                .getMessage().contains("仅生效状态的车辆保险可取消，当前状态：CANCELLED"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(insurance(11L, VehicleInsuranceConstants.STATUS_ACTIVE));
        when(txService.selectInCompany(1L, 12L))
                .thenReturn(insurance(12L, VehicleInsuranceConstants.STATUS_ACTIVE));

        service.cancel(1L, 11L, "退保", "k");
        service.cancel(1L, 12L, null, "k");

        ArgumentCaptor<VehicleInsurance> captor = ArgumentCaptor.forClass(VehicleInsurance.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleInsuranceConstants.STATUS_ACTIVE),
                captor.capture(), eq(VehicleInsuranceConstants.ACTION_CANCEL), eq("退保"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleInsuranceConstants.STATUS_CANCELLED, captor.getValue().getInsuranceStatus());

        verify(txService).transition(eq(1L), eq(12L), eq(VehicleInsuranceConstants.STATUS_ACTIVE),
                any(VehicleInsurance.class), eq(VehicleInsuranceConstants.ACTION_CANCEL), isNull(),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(67L);
        assertEquals("67", service.create(request(), "k"));
        service.cancel(1L, 10L, "退保", "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("车辆保险不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleInsuranceQuery()))
                .getMessage().contains("缺少公司ID"));
    }
}
