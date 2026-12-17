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
import com.bory.gad.vehicle.safety.constants.VehicleViolationConstants;
import com.bory.gad.vehicle.safety.domain.VehicleViolation;
import com.bory.gad.vehicle.safety.dto.VehicleViolationActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleViolationQuery;
import com.bory.gad.vehicle.safety.dto.VehicleViolationUpsertRequest;
import com.bory.gad.vehicle.safety.service.impl.VehicleViolationServiceImpl;
import com.bory.gad.vehicle.safety.service.impl.VehicleViolationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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
 * 车辆违章记录：UNPROCESSED 默认值、车辆/驾驶员档案校验、金额与责任类型校验、
 * 状态机（处理/申诉/完成/取消）、幂等重放与公司隔离。
 */
class VehicleViolationGuardTest extends VehicleSafetyGuardTestBase {

    private VehicleViolationTxService txService;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleViolationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleViolationTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleViolationServiceImpl(txService, vehicleMapper, vehicleDriverMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VVO-000001");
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
        driver.setDriverType("DRIVER");
        return driver;
    }

    private VehicleViolationUpsertRequest request() {
        VehicleViolationUpsertRequest request = new VehicleViolationUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setDriverId(6L);
        request.setViolationAt(LocalDateTime.of(2026, 3, 1, 8, 30));
        request.setViolationLocation("XX路口");
        request.setViolationType("闯红灯");
        request.setViolationDescription("早高峰闯红灯");
        request.setPenaltyAmount(new BigDecimal("200.00"));
        request.setPenaltyPoints(3);
        request.setResponsibilityType("driver");
        request.setCurrencyCode("CNY");
        return request;
    }

    private VehicleViolation violation(long id, String status) {
        VehicleViolation record = new VehicleViolation();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(3L);
        record.setViolationNo("GAD-VVO-000001");
        record.setVehicleId(5L);
        record.setDriverId(6L);
        record.setHandlingStatus(status);
        return record;
    }

    @Test
    void create_defaultsUnprocessedAndRecordsHistory() {
        when(txService.create(any(VehicleViolation.class), eq(operator), eq("k"), anyString())).thenReturn(700L);

        String result = service.create(request(), "k");

        assertEquals("700", result);
        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleViolation saved = captor.getValue();
        assertEquals(VehicleViolationConstants.STATUS_UNPROCESSED, saved.getHandlingStatus());
        assertEquals("DRIVER", saved.getResponsibilityType());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals("GAD-VVO-000001", saved.getViolationNo());
        assertEquals(6L, saved.getDriverId());
        assertEquals(3, saved.getPenaltyPoints());
        verify(historyService).record(eq(1L), eq(VehicleViolationConstants.HISTORY_BUSINESS_TYPE), eq(700L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_validatesFieldsVehicleAndDriverScope() {
        VehicleViolationUpsertRequest noTime = request();
        noTime.setViolationAt(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTime, "k"))
                .getMessage().contains("违章发生时间不能为空"));

        VehicleViolationUpsertRequest noType = request();
        noType.setViolationType(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noType, "k"))
                .getMessage().contains("违章类型不能为空"));

        VehicleViolationUpsertRequest negativeAmount = request();
        negativeAmount.setPenaltyAmount(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeAmount, "k"))
                .getMessage().contains("罚款金额不能为负数"));

        VehicleViolationUpsertRequest negativePoints = request();
        negativePoints.setPenaltyPoints(-1);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativePoints, "k"))
                .getMessage().contains("扣分不能为负数"));

        VehicleViolationUpsertRequest badResponsibility = request();
        badResponsibility.setResponsibilityType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badResponsibility, "k"))
                .getMessage().contains("责任类型不正确，仅支持 DRIVER/COMPANY/SHARED/UNKNOWN"));

        VehicleViolationUpsertRequest badDriverId = request();
        badDriverId.setDriverId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badDriverId, "k"))
                .getMessage().contains("驾驶员档案ID不正确"));

        VehicleViolationUpsertRequest foreignDriver = request();
        foreignDriver.setDriverId(7L);
        when(vehicleDriverMapper.selectById(7L)).thenReturn(driver(7L, 9L));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(foreignDriver, "k"))
                .getMessage().contains("驾驶员档案不存在或无权访问"));

        VehicleViolationUpsertRequest missingDriver = request();
        missingDriver.setDriverId(8L);
        when(vehicleDriverMapper.selectById(8L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(missingDriver, "k"))
                .getMessage().contains("驾驶员档案不存在或无权访问"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "SCRAPPED", "0"));
        VehicleViolationUpsertRequest scrapped = request();
        scrapped.setVehicleId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记违章记录"));

        when(vehicleMapper.selectById(10L)).thenReturn(vehicle(10L, 1L, "IDLE", "2"));
        VehicleViolationUpsertRequest deleted = request();
        deleted.setVehicleId(10L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(deleted, "k"))
                .getMessage().contains("车辆不存在或已删除"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_allowsOptionalDriverNull() {
        when(txService.create(any(VehicleViolation.class), eq(operator), eq("k"), anyString())).thenReturn(701L);
        VehicleViolationUpsertRequest request = request();
        request.setDriverId(null);

        assertEquals("701", service.create(request, "k"));
        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(null, captor.getValue().getDriverId());
    }

    @Test
    void update_editableOnlyWhenUnprocessedOrDisputed() {
        VehicleViolationUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(violation(10L, VehicleViolationConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("仅未处理或申诉中的违章记录可修改"));
        verify(txService, never()).updateEditable(any(), any(), any(), any(), any(), any());

        VehicleViolation disputed = violation(11L, VehicleViolationConstants.STATUS_DISPUTED);
        when(txService.selectInCompany(1L, 11L)).thenReturn(disputed);
        VehicleViolationUpsertRequest update = request();
        update.setId(11L);
        update.setViolationDescription("已申诉补充说明");
        service.update(update, "k");

        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).updateEditable(eq(1L), eq(disputed), captor.capture(), eq(operator), eq("k"),
                anyString());
        assertEquals("已申诉补充说明", captor.getValue().getViolationDescription());
    }

    @Test
    void handle_movesToProcessingAndRejectsTerminal() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(violation(10L, VehicleViolationConstants.STATUS_DISPUTED));
        VehicleViolationActionRequest request = new VehicleViolationActionRequest();
        request.setComment("申诉材料已核实");

        service.handle(1L, 10L, request, "k");

        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleViolationConstants.STATUS_DISPUTED),
                captor.capture(), eq(VehicleViolationConstants.ACTION_HANDLE), eq("申诉材料已核实"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleViolationConstants.STATUS_PROCESSING, captor.getValue().getHandlingStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(violation(11L, VehicleViolationConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.handle(1L, 11L, null, "k"))
                .getMessage().contains("当前状态不可处理：COMPLETED"));
    }

    @Test
    void dispute_movesProcessingToDisputedAndRejectsCompleted() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(violation(10L, VehicleViolationConstants.STATUS_PROCESSING));
        VehicleViolationActionRequest request = new VehicleViolationActionRequest();
        request.setReason("车辆被套牌");

        service.dispute(1L, 10L, request, "k");

        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleViolationConstants.STATUS_PROCESSING),
                captor.capture(), eq(VehicleViolationConstants.ACTION_DISPUTE), eq("车辆被套牌"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleViolationConstants.STATUS_DISPUTED, captor.getValue().getHandlingStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(violation(11L, VehicleViolationConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.dispute(1L, 11L, null, "k"))
                .getMessage().contains("当前状态不可申诉：COMPLETED"));
    }

    @Test
    void complete_requiresProcessingAndSetsHandledFields() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(violation(10L, VehicleViolationConstants.STATUS_PROCESSING));

        service.complete(1L, 10L, null, "k");

        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleViolationConstants.STATUS_PROCESSING),
                captor.capture(), eq(VehicleViolationConstants.ACTION_COMPLETE), eq(null), eq(operator),
                eq("k"), anyString());
        VehicleViolation patch = captor.getValue();
        assertEquals(VehicleViolationConstants.STATUS_COMPLETED, patch.getHandlingStatus());
        assertEquals(2L, patch.getHandledBy());
        assertNotNull(patch.getHandledAt());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(violation(11L, VehicleViolationConstants.STATUS_DISPUTED));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, null, "k"))
                .getMessage().contains("仅处理中的违章记录可完成"));
    }

    @Test
    void cancel_allowedUntilCompleted() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(violation(10L, VehicleViolationConstants.STATUS_DISPUTED));
        VehicleViolationActionRequest request = new VehicleViolationActionRequest();
        request.setRemark("重复录入");

        service.cancel(1L, 10L, request, "k");

        ArgumentCaptor<VehicleViolation> captor = ArgumentCaptor.forClass(VehicleViolation.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleViolationConstants.STATUS_DISPUTED),
                captor.capture(), eq(VehicleViolationConstants.ACTION_CANCEL), eq("重复录入"), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleViolationConstants.STATUS_CANCELLED, captor.getValue().getHandlingStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(violation(11L, VehicleViolationConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 11L, null, "k"))
                .getMessage().contains("当前状态不可取消：COMPLETED"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        service.handle(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("违章记录不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleViolationQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
        VehicleViolationUpsertRequest noId = request();
        assertTrue(assertThrows(ServiceException.class, () -> service.update(noId, "k"))
                .getMessage().contains("缺少违章记录ID"));
    }
}
