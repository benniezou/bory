package com.bory.gad.vehicle.safety;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.VehicleAccidentConstants;
import com.bory.gad.vehicle.safety.domain.VehicleAccident;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentQuery;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentUpsertRequest;
import com.bory.gad.vehicle.safety.service.impl.VehicleAccidentServiceImpl;
import com.bory.gad.vehicle.safety.service.impl.VehicleAccidentTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆事故记录：REPORTED/MINOR 默认值、事故类型/严重程度/损失金额/驾驶员校验、CLOSED 不可修改、
 * 状态机（调查/处理/解决需调查结论/结案）、幂等重放与公司隔离。
 */
class VehicleAccidentGuardTest extends VehicleSafetyGuardTestBase {

    private VehicleAccidentTxService txService;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleAccidentServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleAccidentTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleAccidentServiceImpl(txService, vehicleMapper, vehicleDriverMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VAC-000001");
        when(vehicleMapper.selectById(5L)).thenReturn(vehicle(5L, 1L, "IDLE", "0"));
        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L));
    }

    private Vehicle vehicle(long id, long companyId, String status, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleDriver driver(long id, long companyId) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(id);
        driver.setCompanyId(companyId);
        return driver;
    }

    private VehicleAccidentUpsertRequest request() {
        VehicleAccidentUpsertRequest request = new VehicleAccidentUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setDriverId(6L);
        request.setAccidentAt(LocalDateTime.of(2026, 3, 2, 14, 0));
        request.setAccidentLocation("厂区东门");
        request.setAccidentType("collision");
        request.setAccidentDescription("倒车时刮碰护栏");
        request.setInjuryDescription("无人员受伤");
        request.setPropertyLossAmount(new BigDecimal("1500.00"));
        request.setCurrencyCode("CNY");
        request.setResponsibilityType("driver");
        return request;
    }

    private VehicleAccident accident(long id, String status) {
        VehicleAccident record = new VehicleAccident();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(3L);
        record.setAccidentNo("GAD-VAC-000001");
        record.setVehicleId(5L);
        record.setDriverId(6L);
        record.setHandlingStatus(status);
        return record;
    }

    @Test
    void create_defaultsReportedMinorAndRecordsHistory() {
        when(txService.create(any(VehicleAccident.class), eq(operator), eq("k"), anyString())).thenReturn(800L);

        String result = service.create(request(), "k");

        assertEquals("800", result);
        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleAccident saved = captor.getValue();
        assertEquals(VehicleAccidentConstants.STATUS_REPORTED, saved.getHandlingStatus());
        assertEquals(VehicleAccidentConstants.SEVERITY_MINOR, saved.getSeverityLevel());
        assertEquals("COLLISION", saved.getAccidentType());
        assertEquals("DRIVER", saved.getResponsibilityType());
        assertEquals(2L, saved.getReportedBy());
        assertNotNull(saved.getReportedAt());
        assertEquals("GAD-VAC-000001", saved.getAccidentNo());
        verify(historyService).record(eq(1L), eq(VehicleAccidentConstants.HISTORY_BUSINESS_TYPE), eq(800L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_validatesFieldsVehicleAndDriver() {
        VehicleAccidentUpsertRequest noTime = request();
        noTime.setAccidentAt(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTime, "k"))
                .getMessage().contains("事故发生时间不能为空"));

        VehicleAccidentUpsertRequest badType = request();
        badType.setAccidentType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("事故类型不正确，仅支持 COLLISION/PROPERTY_DAMAGE/INJURY/OTHER"));

        VehicleAccidentUpsertRequest badSeverity = request();
        badSeverity.setSeverityLevel("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badSeverity, "k"))
                .getMessage().contains("事故严重程度不正确，仅支持 MINOR/MODERATE/MAJOR/CRITICAL"));

        VehicleAccidentUpsertRequest noDesc = request();
        noDesc.setAccidentDescription(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDesc, "k"))
                .getMessage().contains("事故经过及说明不能为空"));

        VehicleAccidentUpsertRequest negativeLoss = request();
        negativeLoss.setPropertyLossAmount(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeLoss, "k"))
                .getMessage().contains("财产损失金额不能为负数"));

        VehicleAccidentUpsertRequest badResponsibility = request();
        badResponsibility.setResponsibilityType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badResponsibility, "k"))
                .getMessage().contains("责任类型不正确，仅支持 DRIVER/COMPANY/SHARED/THIRD_PARTY/UNKNOWN"));

        VehicleAccidentUpsertRequest missingDriver = request();
        missingDriver.setDriverId(8L);
        when(vehicleDriverMapper.selectById(8L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(missingDriver, "k"))
                .getMessage().contains("驾驶员档案不存在或无权访问"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "SCRAPPED", "0"));
        VehicleAccidentUpsertRequest scrapped = request();
        scrapped.setVehicleId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记事故记录"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenClosedButAllowedWhenProcessing() {
        VehicleAccidentUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(accident(10L, VehicleAccidentConstants.STATUS_CLOSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("已结案的事故记录不可修改"));
        verify(txService, never()).updateEditable(any(), any(), any(), any(), any(), any());

        VehicleAccident processing = accident(11L, VehicleAccidentConstants.STATUS_PROCESSING);
        when(txService.selectInCompany(1L, 11L)).thenReturn(processing);
        VehicleAccidentUpsertRequest update = request();
        update.setId(11L);
        update.setAccidentDescription("倒车时刮碰护栏并损坏车灯");
        service.update(update, "k");

        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).updateEditable(eq(1L), eq(processing), captor.capture(), eq(operator), eq("k"),
                anyString());
        assertEquals("倒车时刮碰护栏并损坏车灯", captor.getValue().getAccidentDescription());
    }

    @Test
    void investigate_requiresReported() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(accident(10L, VehicleAccidentConstants.STATUS_REPORTED));
        VehicleAccidentActionRequest request = new VehicleAccidentActionRequest();
        request.setReason("启动调查");

        service.investigate(1L, 10L, request, "k");

        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleAccidentConstants.STATUS_REPORTED),
                captor.capture(), eq(VehicleAccidentConstants.ACTION_INVESTIGATE), eq("启动调查"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleAccidentConstants.STATUS_INVESTIGATING, captor.getValue().getHandlingStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(accident(11L, VehicleAccidentConstants.STATUS_PROCESSING));
        assertTrue(assertThrows(ServiceException.class, () -> service.investigate(1L, 11L, null, "k"))
                .getMessage().contains("仅已报告的事故记录可调查"));
    }

    @Test
    void process_setsHandledByOnlyWhenAbsent() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(accident(10L, VehicleAccidentConstants.STATUS_INVESTIGATING));

        service.process(1L, 10L, null, "k");

        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleAccidentConstants.STATUS_INVESTIGATING),
                captor.capture(), eq(VehicleAccidentConstants.ACTION_PROCESS), eq(null), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleAccidentConstants.STATUS_PROCESSING, captor.getValue().getHandlingStatus());
        assertEquals(2L, captor.getValue().getHandledBy());

        VehicleAccident handled = accident(11L, VehicleAccidentConstants.STATUS_INVESTIGATING);
        handled.setHandledBy(5L);
        when(txService.selectInCompany(1L, 11L)).thenReturn(handled);
        service.process(1L, 11L, null, "k");
        ArgumentCaptor<VehicleAccident> secondCaptor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleAccidentConstants.STATUS_INVESTIGATING),
                secondCaptor.capture(), eq(VehicleAccidentConstants.ACTION_PROCESS), eq(null), eq(operator),
                eq("k"), anyString());
        assertNull(secondCaptor.getValue().getHandledBy());

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(accident(12L, VehicleAccidentConstants.STATUS_REPORTED));
        assertTrue(assertThrows(ServiceException.class, () -> service.process(1L, 12L, null, "k"))
                .getMessage().contains("仅调查中的事故记录可处理"));
    }

    @Test
    void resolve_requiresInvestigationResultAndProcessingStatus() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(accident(10L, VehicleAccidentConstants.STATUS_PROCESSING));
        VehicleAccidentResolveRequest request = new VehicleAccidentResolveRequest();
        request.setInvestigationResult(" 驾驶员疲劳驾驶 ");
        request.setCorrectiveAction(" 加强安全培训 ");
        request.setReason("处理完成");

        service.resolve(1L, 10L, request, "k");

        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleAccidentConstants.STATUS_PROCESSING),
                captor.capture(), eq(VehicleAccidentConstants.ACTION_RESOLVE), eq("处理完成"),
                eq(operator), eq("k"), anyString());
        VehicleAccident patch = captor.getValue();
        assertEquals(VehicleAccidentConstants.STATUS_RESOLVED, patch.getHandlingStatus());
        assertEquals("驾驶员疲劳驾驶", patch.getInvestigationResult());
        assertEquals("加强安全培训", patch.getCorrectiveAction());
        assertEquals(2L, patch.getHandledBy());

        assertTrue(assertThrows(ServiceException.class, () -> service.resolve(1L, 10L, null, "k"))
                .getMessage().contains("调查结论不能为空"));

        VehicleAccident withResult = accident(11L, VehicleAccidentConstants.STATUS_PROCESSING);
        withResult.setInvestigationResult("已存在的调查结论");
        withResult.setHandledBy(5L);
        when(txService.selectInCompany(1L, 11L)).thenReturn(withResult);
        service.resolve(1L, 11L, null, "k");
        ArgumentCaptor<VehicleAccident> fallbackCaptor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleAccidentConstants.STATUS_PROCESSING),
                fallbackCaptor.capture(), eq(VehicleAccidentConstants.ACTION_RESOLVE), eq(null),
                eq(operator), eq("k"), anyString());
        assertEquals("已存在的调查结论", fallbackCaptor.getValue().getInvestigationResult());
        assertNull(fallbackCaptor.getValue().getHandledBy());

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(accident(12L, VehicleAccidentConstants.STATUS_INVESTIGATING));
        assertTrue(assertThrows(ServiceException.class, () -> service.resolve(1L, 12L, request, "k"))
                .getMessage().contains("仅处理中的事故记录可解决"));
    }

    @Test
    void close_requiresResolvedAndSetsClosedAt() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(accident(10L, VehicleAccidentConstants.STATUS_RESOLVED));

        service.close(1L, 10L, null, "k");

        ArgumentCaptor<VehicleAccident> captor = ArgumentCaptor.forClass(VehicleAccident.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleAccidentConstants.STATUS_RESOLVED),
                captor.capture(), eq(VehicleAccidentConstants.ACTION_CLOSE), eq(null), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleAccidentConstants.STATUS_CLOSED, captor.getValue().getHandlingStatus());
        assertNotNull(captor.getValue().getClosedAt());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(accident(11L, VehicleAccidentConstants.STATUS_PROCESSING));
        assertTrue(assertThrows(ServiceException.class, () -> service.close(1L, 11L, null, "k"))
                .getMessage().contains("仅已解决的事故记录可结案"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        service.investigate(1L, 10L, null, "k");
        service.close(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("事故记录不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleAccidentQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
        VehicleAccidentUpsertRequest noId = request();
        assertTrue(assertThrows(ServiceException.class, () -> service.update(noId, "k"))
                .getMessage().contains("缺少事故记录ID"));
    }
}
