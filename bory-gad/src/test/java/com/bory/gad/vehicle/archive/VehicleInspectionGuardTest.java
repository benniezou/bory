package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleInspectionConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInspection;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionQuery;
import com.bory.gad.vehicle.archive.mapper.VehicleInspectionMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleInspectionServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleInspectionTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆年检：检验结果驱动整改状态（PASS 强制 NOT_REQUIRED、FAIL 必填问题且强制 PENDING、
 * CONDITIONAL 允许 NOT_REQUIRED/PENDING）、字段/日期/费用校验、仅 PENDING 可整改及幂等重放。
 */
class VehicleInspectionGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleInspectionTxService txService;

    private VehicleInspectionMapper inspectionMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private VehicleInspectionServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleInspectionTxService.class);
        inspectionMapper = mock(VehicleInspectionMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new VehicleInspectionServiceImpl(txService, inspectionMapper, vehicleMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private Vehicle vehicle(long id, long companyId, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleInspectionCreateRequest request() {
        VehicleInspectionCreateRequest request = new VehicleInspectionCreateRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(9L);
        request.setInspectionType("annual");
        request.setInspectionDate(LocalDate.of(2026, 6, 1));
        request.setNextInspectionDate(LocalDate.of(2027, 6, 1));
        request.setInspectionOrg("检测站");
        request.setInspectionResult("PASS");
        request.setInspectionFee(new BigDecimal("300.00"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private VehicleInspection inspection(long id, String rectificationStatus) {
        VehicleInspection inspection = new VehicleInspection();
        inspection.setId(id);
        inspection.setCompanyId(1L);
        inspection.setVehicleId(9L);
        inspection.setInspectionDate(LocalDate.of(2026, 6, 1));
        inspection.setRectificationStatus(rectificationStatus);
        return inspection;
    }

    @Test
    void create_passForcesNotRequired() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleInspection.class), eq(operator), eq("k"), anyString())).thenReturn(601L);
        VehicleInspectionCreateRequest request = request();
        request.setRectificationStatus("PENDING");

        String result = service.create(request, "k");

        assertEquals("601", result);
        ArgumentCaptor<VehicleInspection> captor = ArgumentCaptor.forClass(VehicleInspection.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleInspection saved = captor.getValue();
        assertEquals(VehicleInspectionConstants.RECTIFICATION_NOT_REQUIRED, saved.getRectificationStatus());
        assertEquals(VehicleInspectionConstants.RESULT_PASS, saved.getInspectionResult());
        assertEquals("ANNUAL", saved.getInspectionType());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3L, saved.getSiteId());
        assertEquals(9L, saved.getVehicleId());
        assertEquals(2L, saved.getOperatorId());
    }

    @Test
    void create_failRequiresDefectAndPending() {
        VehicleInspectionCreateRequest noDefect = request();
        noDefect.setInspectionResult("FAIL");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDefect, "k"))
                .getMessage().contains("检验不合格时必须填写问题描述"));

        VehicleInspectionCreateRequest wrongTarget = request();
        wrongTarget.setInspectionResult("FAIL");
        wrongTarget.setDefectDescription("刹车异常");
        wrongTarget.setRectificationStatus("NOT_REQUIRED");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(wrongTarget, "k"))
                .getMessage().contains("检验不合格时整改状态必须为待整改"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleInspection.class), eq(operator), eq("k"), anyString())).thenReturn(602L);
        VehicleInspectionCreateRequest fail = request();
        fail.setInspectionResult("FAIL");
        fail.setDefectDescription("刹车异常");
        fail.setRectificationStatus(null);
        String result = service.create(fail, "k");

        assertEquals("602", result);
        ArgumentCaptor<VehicleInspection> captor = ArgumentCaptor.forClass(VehicleInspection.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(VehicleInspectionConstants.RECTIFICATION_PENDING, captor.getValue().getRectificationStatus());
        assertEquals("刹车异常", captor.getValue().getDefectDescription());
    }

    @Test
    void create_conditionalAllowsNotRequiredOrPending() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleInspection.class), eq(operator), eq("k"), anyString()))
                .thenReturn(603L, 604L);

        VehicleInspectionCreateRequest defaulted = request();
        defaulted.setInspectionResult("CONDITIONAL");
        defaulted.setRectificationStatus(null);
        assertEquals("603", service.create(defaulted, "k"));

        VehicleInspectionCreateRequest pending = request();
        pending.setInspectionResult("conditional");
        pending.setRectificationStatus("pending");
        assertEquals("604", service.create(pending, "k"));

        ArgumentCaptor<VehicleInspection> captor = ArgumentCaptor.forClass(VehicleInspection.class);
        verify(txService, times(2)).create(captor.capture(), eq(operator), eq("k"), anyString());
        List<VehicleInspection> saved = captor.getAllValues();
        assertEquals(VehicleInspectionConstants.RECTIFICATION_NOT_REQUIRED,
                saved.get(0).getRectificationStatus());
        assertEquals(VehicleInspectionConstants.RECTIFICATION_PENDING,
                saved.get(1).getRectificationStatus());

        VehicleInspectionCreateRequest completed = request();
        completed.setInspectionResult("CONDITIONAL");
        completed.setRectificationStatus("COMPLETED");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(completed, "k"))
                .getMessage().contains("检验结果为 CONDITIONAL 时整改状态只能为 NOT_REQUIRED 或 PENDING"));

        VehicleInspectionCreateRequest invalid = request();
        invalid.setRectificationStatus("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(invalid, "k"))
                .getMessage().contains("整改状态不正确"));
    }

    @Test
    void create_validatesTypeResultDateFeeAndVehicle() {
        VehicleInspectionCreateRequest badType = request();
        badType.setInspectionType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("检验类型不正确"));

        VehicleInspectionCreateRequest badResult = request();
        badResult.setInspectionResult("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badResult, "k"))
                .getMessage().contains("检验结果不正确"));

        VehicleInspectionCreateRequest noDate = request();
        noDate.setInspectionDate(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDate, "k"))
                .getMessage().contains("检验日期不能为空"));

        VehicleInspectionCreateRequest nextNotAfter = request();
        nextNotAfter.setNextInspectionDate(LocalDate.of(2026, 6, 1));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nextNotAfter, "k"))
                .getMessage().contains("下次检验日期必须晚于检验日期"));

        VehicleInspectionCreateRequest negativeFee = request();
        negativeFee.setInspectionFee(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeFee, "k"))
                .getMessage().contains("检验费用不能为负数"));

        when(vehicleMapper.selectById(9L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void rectify_onlyPendingAllowedAndTransitions() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(inspection(10L, VehicleInspectionConstants.RECTIFICATION_NOT_REQUIRED));
        assertTrue(assertThrows(ServiceException.class, () -> service.rectify(1L, 10L, "已修复", "k"))
                .getMessage().contains("仅待整改状态的车辆年检记录可完成整改，当前状态：NOT_REQUIRED"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(inspection(11L, VehicleInspectionConstants.RECTIFICATION_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.rectify(1L, 11L, "已修复", "k"))
                .getMessage().contains("当前状态：COMPLETED"));

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(inspection(12L, VehicleInspectionConstants.RECTIFICATION_PENDING));
        service.rectify(1L, 12L, "已修复", "k");

        verify(txService).rectify(eq(1L), eq(12L), eq("已修复"), eq(operator), eq("k"), anyString());
    }

    @Test
    void replaySkipsCreationAndRectify() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(55L);

        assertEquals("55", service.create(request(), "k"));
        service.rectify(1L, 10L, "已修复", "k");

        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).rectify(any(), any(), any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(vehicleMapper, never()).selectById(any());
    }

    @Test
    void queryAndDetailGuards() {
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleInspectionQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(null, 10L))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.rectify(null, 10L, null, "k"))
                .getMessage().contains("缺少公司ID"));

        when(txService.selectInCompany(1L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, 10L))
                .getMessage().contains("车辆年检记录不存在或无权访问"));
    }
}
