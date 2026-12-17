package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleContractConstants;
import com.bory.gad.vehicle.archive.domain.VehicleContract;
import com.bory.gad.vehicle.archive.dto.VehicleContractQuery;
import com.bory.gad.vehicle.archive.dto.VehicleContractUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleContractMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleContractServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleContractTxService;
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
 * 车辆合同：新建强制 DRAFT、车辆归属/编号唯一校验、仅 DRAFT 可改且车辆不可变、
 * DRAFT→ACTIVE→TERMINATED 流转、终止原因必填及公司隔离/幂等重放。
 */
class VehicleContractGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleContractTxService txService;

    private VehicleContractMapper contractMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private VehicleContractServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleContractTxService.class);
        contractMapper = mock(VehicleContractMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new VehicleContractServiceImpl(txService, contractMapper, vehicleMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(contractMapper.selectCount(any())).thenReturn(0L);
    }

    private Vehicle vehicle(long id, long companyId, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleContractUpsertRequest request() {
        VehicleContractUpsertRequest request = new VehicleContractUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(9L);
        request.setContractType("lease");
        request.setContractNo("VC-001");
        request.setSupplierId(20L);
        request.setSupplierName("供应商A");
        request.setStartDate(LocalDate.of(2026, 1, 1));
        request.setEndDate(LocalDate.of(2026, 12, 31));
        request.setSettlementMethod("monthly");
        request.setContractAmount(new BigDecimal("1000.00"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private VehicleContract contract(long id, String status) {
        VehicleContract contract = new VehicleContract();
        contract.setId(id);
        contract.setCompanyId(1L);
        contract.setVehicleId(9L);
        contract.setContractNo("VC-001");
        contract.setContractStatus(status);
        return contract;
    }

    @Test
    void create_forcesDraftAndSaves() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleContract.class), eq(operator), eq("k"), anyString())).thenReturn(101L);

        String result = service.create(request(), "k");

        assertEquals("101", result);
        ArgumentCaptor<VehicleContract> captor = ArgumentCaptor.forClass(VehicleContract.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleContract saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3L, saved.getSiteId());
        assertEquals(9L, saved.getVehicleId());
        assertEquals("LEASE", saved.getContractType());
        assertEquals("VC-001", saved.getContractNo());
        assertEquals("MONTHLY", saved.getSettlementMethod());
        assertEquals(VehicleContractConstants.STATUS_DRAFT, saved.getContractStatus());
        assertEquals(0, new BigDecimal("1000.00").compareTo(saved.getContractAmount()));
    }

    @Test
    void create_rejectsInvalidTypeAndRequiredFields() {
        VehicleContractUpsertRequest badType = request();
        badType.setContractType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("合同类型不正确"));

        VehicleContractUpsertRequest noSite = request();
        noSite.setSiteId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noSite, "k"))
                .getMessage().contains("站点ID不能为空"));

        VehicleContractUpsertRequest noNo = request();
        noNo.setContractNo(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noNo, "k"))
                .getMessage().contains("合同编号不能为空"));

        VehicleContractUpsertRequest noStart = request();
        noStart.setStartDate(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noStart, "k"))
                .getMessage().contains("合同开始日期不能为空"));

        VehicleContractUpsertRequest badSettlement = request();
        badSettlement.setSettlementMethod("WEEKLY");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badSettlement, "k"))
                .getMessage().contains("结算方式不正确"));
    }

    @Test
    void create_rejectsDateOrderAndNegativeAmount() {
        VehicleContractUpsertRequest reversed = request();
        reversed.setEndDate(LocalDate.of(2025, 12, 31));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("合同结束日期不能早于开始日期"));

        VehicleContractUpsertRequest negative = request();
        negative.setContractAmount(new BigDecimal("-0.01"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negative, "k"))
                .getMessage().contains("合同金额不能为负数"));
    }

    @Test
    void create_requiresVehicleInCompanyAndUniqueContractNo() {
        when(vehicleMapper.selectById(9L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 2L, "0"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "2"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(contractMapper.selectCount(any())).thenReturn(1L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("合同编号已存在"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_onlyDraftAllowedAndVehicleImmutable() {
        VehicleContractUpsertRequest activeRequest = request();
        activeRequest.setId(10L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, VehicleContractConstants.STATUS_ACTIVE));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(activeRequest, "k"))
                .getMessage().contains("仅草稿状态的车辆合同可修改"));

        VehicleContractUpsertRequest changeVehicle = request();
        changeVehicle.setId(11L);
        changeVehicle.setVehicleId(99L);
        when(txService.selectInCompany(1L, 11L)).thenReturn(contract(11L, VehicleContractConstants.STATUS_DRAFT));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(changeVehicle, "k"))
                .getMessage().contains("合同车辆不允许修改"));
        verify(txService, never()).updateDraft(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_draftSucceeds() {
        VehicleContract current = contract(10L, VehicleContractConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        VehicleContractUpsertRequest request = request();
        request.setId(10L);
        request.setContractNo("VC-002");

        service.update(request, "k");

        ArgumentCaptor<VehicleContract> captor = ArgumentCaptor.forClass(VehicleContract.class);
        verify(txService).updateDraft(eq(1L), eq(current), captor.capture(), eq(operator), eq("k"), anyString());
        VehicleContract patch = captor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals("VC-002", patch.getContractNo());
        assertEquals(9L, patch.getVehicleId());
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void activate_requiresDraftAndTransitions() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, VehicleContractConstants.STATUS_ACTIVE));
        assertTrue(assertThrows(ServiceException.class, () -> service.activate(1L, 10L, "k"))
                .getMessage().contains("仅草稿状态的车辆合同可生效"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(contract(11L, VehicleContractConstants.STATUS_DRAFT));
        service.activate(1L, 11L, "k");

        ArgumentCaptor<VehicleContract> captor = ArgumentCaptor.forClass(VehicleContract.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleContractConstants.STATUS_DRAFT),
                captor.capture(), eq(VehicleContractConstants.ACTION_ACTIVATE), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleContractConstants.STATUS_ACTIVE, captor.getValue().getContractStatus());
    }

    @Test
    void terminate_requiresActiveAndReason() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, VehicleContractConstants.STATUS_DRAFT));
        assertTrue(assertThrows(ServiceException.class, () -> service.terminate(1L, 10L, "到期", "k"))
                .getMessage().contains("仅生效状态的车辆合同可终止"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(contract(11L, VehicleContractConstants.STATUS_ACTIVE));
        assertTrue(assertThrows(ServiceException.class, () -> service.terminate(1L, 11L, " ", "k"))
                .getMessage().contains("终止原因不能为空"));

        when(txService.selectInCompany(1L, 12L)).thenReturn(contract(12L, VehicleContractConstants.STATUS_ACTIVE));
        service.terminate(1L, 12L, "提前终止", "k");

        ArgumentCaptor<VehicleContract> captor = ArgumentCaptor.forClass(VehicleContract.class);
        verify(txService).transition(eq(1L), eq(12L), eq(VehicleContractConstants.STATUS_ACTIVE),
                captor.capture(), eq(VehicleContractConstants.ACTION_TERMINATE), eq("提前终止"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleContractConstants.STATUS_TERMINATED, captor.getValue().getContractStatus());
    }

    @Test
    void actions_skipOnIdempotentReplay() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(77L);

        assertEquals("77", service.create(request(), "k"));
        service.activate(1L, 10L, "k");
        service.terminate(1L, 10L, "原因", "k");

        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
    }

    @Test
    void queryAndDetail_guards() {
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));

        VehicleContractQuery query = new VehicleContractQuery();
        assertTrue(assertThrows(ServiceException.class, () -> service.page(query))
                .getMessage().contains("缺少公司ID"));

        assertTrue(assertThrows(ServiceException.class, () -> service.detail(null, 10L))
                .getMessage().contains("缺少公司ID"));

        when(txService.selectInCompany(1L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, 10L))
                .getMessage().contains("车辆合同不存在或无权访问"));
    }
}
