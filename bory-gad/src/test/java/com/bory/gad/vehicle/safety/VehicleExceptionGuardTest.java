package com.bory.gad.vehicle.safety;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.VehicleExceptionConstants;
import com.bory.gad.vehicle.safety.domain.VehicleException;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionProcessRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionQuery;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionUpsertRequest;
import com.bory.gad.vehicle.safety.service.impl.VehicleExceptionServiceImpl;
import com.bory.gad.vehicle.safety.service.impl.VehicleExceptionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 车辆异常及故障登记：OPEN/NORMAL/stop_vehicle=0 默认值、异常类型/严重程度/停用标志校验、
 * CLOSED 不可修改、状态机（处理默认责任人/解决需处理结果/关闭）、幂等重放与公司隔离。
 */
class VehicleExceptionGuardTest extends VehicleSafetyGuardTestBase {

    private VehicleExceptionTxService txService;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleExceptionServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleExceptionTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleExceptionServiceImpl(txService, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VEP-000001");
        when(vehicleMapper.selectById(5L)).thenReturn(vehicle(5L, 1L, "IDLE", "0"));
    }

    private Vehicle vehicle(long id, long companyId, String status, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleExceptionUpsertRequest request() {
        VehicleExceptionUpsertRequest request = new VehicleExceptionUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setExceptionType("fault");
        request.setExceptionAt(LocalDateTime.of(2026, 3, 3, 9, 0));
        request.setExceptionDescription("仪表盘故障灯常亮");
        return request;
    }

    private VehicleException exception(long id, String status) {
        VehicleException record = new VehicleException();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(3L);
        record.setExceptionNo("GAD-VEP-000001");
        record.setVehicleId(5L);
        record.setHandlingStatus(status);
        return record;
    }

    @Test
    void create_defaultsOpenNormalStopVehicleZeroAndRecordsHistory() {
        when(txService.create(any(VehicleException.class), eq(operator), eq("k"), anyString())).thenReturn(900L);

        String result = service.create(request(), "k");

        assertEquals("900", result);
        ArgumentCaptor<VehicleException> captor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleException saved = captor.getValue();
        assertEquals(VehicleExceptionConstants.STATUS_OPEN, saved.getHandlingStatus());
        assertEquals(VehicleExceptionConstants.SEVERITY_NORMAL, saved.getSeverityLevel());
        assertEquals(0, saved.getStopVehicle());
        assertEquals("FAULT", saved.getExceptionType());
        assertEquals(2L, saved.getReportedBy());
        assertEquals("GAD-VEP-000001", saved.getExceptionNo());
        verify(historyService).record(eq(1L), eq(VehicleExceptionConstants.HISTORY_BUSINESS_TYPE), eq(900L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_validatesFieldsStopFlagAndVehicle() {
        VehicleExceptionUpsertRequest noTime = request();
        noTime.setExceptionAt(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTime, "k"))
                .getMessage().contains("异常发生时间不能为空"));

        VehicleExceptionUpsertRequest badType = request();
        badType.setExceptionType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("异常类型不正确，仅支持 FAULT/DAMAGE/SAFETY/OPERATION/OTHER"));

        VehicleExceptionUpsertRequest badSeverity = request();
        badSeverity.setSeverityLevel("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badSeverity, "k"))
                .getMessage().contains("异常严重程度不正确，仅支持 LOW/NORMAL/HIGH/CRITICAL"));

        VehicleExceptionUpsertRequest badStop = request();
        badStop.setStopVehicle(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badStop, "k"))
                .getMessage().contains("是否要求停用车辆只能为 0 或 1"));

        VehicleExceptionUpsertRequest noDesc = request();
        noDesc.setExceptionDescription(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDesc, "k"))
                .getMessage().contains("异常描述不能为空"));

        VehicleExceptionUpsertRequest badMaintenance = request();
        badMaintenance.setMaintenanceId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badMaintenance, "k"))
                .getMessage().contains("关联维修保养单ID不正确"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "SCRAPPED", "0"));
        VehicleExceptionUpsertRequest scrapped = request();
        scrapped.setVehicleId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记异常记录"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenClosedButAllowedWhenOpen() {
        VehicleExceptionUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(exception(10L, VehicleExceptionConstants.STATUS_CLOSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("已关闭的异常记录不可修改"));
        verify(txService, never()).updateEditable(any(), any(), any(), any(), any(), any());

        VehicleException open = exception(11L, VehicleExceptionConstants.STATUS_OPEN);
        when(txService.selectInCompany(1L, 11L)).thenReturn(open);
        VehicleExceptionUpsertRequest update = request();
        update.setId(11L);
        update.setStopVehicle(1);
        update.setSeverityLevel("high");
        service.update(update, "k");

        ArgumentCaptor<VehicleException> captor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).updateEditable(eq(1L), eq(open), captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1, captor.getValue().getStopVehicle());
        assertEquals("HIGH", captor.getValue().getSeverityLevel());
    }

    @Test
    void process_defaultsResponsibleToOperatorAndValidatesProvided() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(exception(10L, VehicleExceptionConstants.STATUS_OPEN));

        service.process(1L, 10L, null, "k");

        ArgumentCaptor<VehicleException> captor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleExceptionConstants.STATUS_OPEN),
                captor.capture(), eq(VehicleExceptionConstants.ACTION_PROCESS), eq(null), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleExceptionConstants.STATUS_PROCESSING, captor.getValue().getHandlingStatus());
        assertEquals(2L, captor.getValue().getResponsibleId());

        VehicleExceptionProcessRequest request = new VehicleExceptionProcessRequest();
        request.setResponsibleId(9L);
        request.setReason("指派维修班组");
        service.process(1L, 10L, request, "k");
        ArgumentCaptor<VehicleException> secondCaptor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleExceptionConstants.STATUS_OPEN),
                secondCaptor.capture(), eq(VehicleExceptionConstants.ACTION_PROCESS), eq("指派维修班组"),
                eq(operator), eq("k"), anyString());
        assertEquals(9L, secondCaptor.getValue().getResponsibleId());

        VehicleExceptionProcessRequest badResponsible = new VehicleExceptionProcessRequest();
        badResponsible.setResponsibleId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.process(1L, 10L, badResponsible, "k"))
                .getMessage().contains("处理责任人ID不正确"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(exception(11L, VehicleExceptionConstants.STATUS_PROCESSING));
        assertTrue(assertThrows(ServiceException.class, () -> service.process(1L, 11L, null, "k"))
                .getMessage().contains("仅待处理的异常记录可开始处理"));
    }

    @Test
    void resolve_requiresProcessingAndEffectiveResolution() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(exception(10L, VehicleExceptionConstants.STATUS_PROCESSING));
        VehicleExceptionResolveRequest request = new VehicleExceptionResolveRequest();
        request.setResolution(" 更换组合仪表 ");
        request.setReason("维修完成");

        service.resolve(1L, 10L, request, "k");

        ArgumentCaptor<VehicleException> captor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleExceptionConstants.STATUS_PROCESSING),
                captor.capture(), eq(VehicleExceptionConstants.ACTION_RESOLVE), eq("维修完成"),
                eq(operator), eq("k"), anyString());
        VehicleException patch = captor.getValue();
        assertEquals(VehicleExceptionConstants.STATUS_RESOLVED, patch.getHandlingStatus());
        assertEquals("更换组合仪表", patch.getResolution());
        assertNotNull(patch.getResolvedAt());

        assertTrue(assertThrows(ServiceException.class, () -> service.resolve(1L, 10L, null, "k"))
                .getMessage().contains("处理结果不能为空"));

        VehicleException withResolution = exception(11L, VehicleExceptionConstants.STATUS_PROCESSING);
        withResolution.setResolution("已存在的处理结果");
        when(txService.selectInCompany(1L, 11L)).thenReturn(withResolution);
        service.resolve(1L, 11L, null, "k");
        ArgumentCaptor<VehicleException> fallbackCaptor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleExceptionConstants.STATUS_PROCESSING),
                fallbackCaptor.capture(), eq(VehicleExceptionConstants.ACTION_RESOLVE), eq(null),
                eq(operator), eq("k"), anyString());
        assertEquals("已存在的处理结果", fallbackCaptor.getValue().getResolution());

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(exception(12L, VehicleExceptionConstants.STATUS_OPEN));
        assertTrue(assertThrows(ServiceException.class, () -> service.resolve(1L, 12L, request, "k"))
                .getMessage().contains("仅处理中的异常记录可解决"));
    }

    @Test
    void close_requiresResolved() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(exception(10L, VehicleExceptionConstants.STATUS_RESOLVED));
        VehicleExceptionActionRequest request = new VehicleExceptionActionRequest();
        request.setComment("验证通过关闭");

        service.close(1L, 10L, request, "k");

        ArgumentCaptor<VehicleException> captor = ArgumentCaptor.forClass(VehicleException.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleExceptionConstants.STATUS_RESOLVED),
                captor.capture(), eq(VehicleExceptionConstants.ACTION_CLOSE), eq("验证通过关闭"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleExceptionConstants.STATUS_CLOSED, captor.getValue().getHandlingStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(exception(11L, VehicleExceptionConstants.STATUS_PROCESSING));
        assertTrue(assertThrows(ServiceException.class, () -> service.close(1L, 11L, null, "k"))
                .getMessage().contains("仅已解决的异常记录可关闭"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        service.process(1L, 10L, null, "k");
        service.close(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("异常记录不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleExceptionQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
        VehicleExceptionUpsertRequest noId = request();
        assertTrue(assertThrows(ServiceException.class, () -> service.update(noId, "k"))
                .getMessage().contains("缺少异常记录ID"));
    }
}
