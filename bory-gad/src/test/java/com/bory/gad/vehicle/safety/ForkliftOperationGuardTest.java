package com.bory.gad.vehicle.safety;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.DriverQualificationMapper;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.ForkliftOperationConstants;
import com.bory.gad.vehicle.safety.domain.ForkliftOperationRecord;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationAbnormalRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationActionRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCompleteRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCreateRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationQuery;
import com.bory.gad.vehicle.safety.service.impl.ForkliftOperationServiceImpl;
import com.bory.gad.vehicle.safety.service.impl.ForkliftOperationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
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
 * 叉车操作运行记录：登记前操作人员档案类型/状态/资格/有效期与有效叉车证校验、IN_PROGRESS 默认值、
 * 完成（结束时间/累计小时/异常标志校验与运行小时差）、异常登记、取消、幂等重放与公司隔离。
 */
class ForkliftOperationGuardTest extends VehicleSafetyGuardTestBase {

    private ForkliftOperationTxService txService;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private DriverQualificationMapper driverQualificationMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private ForkliftOperationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ForkliftOperationTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        driverQualificationMapper = mock(DriverQualificationMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new ForkliftOperationServiceImpl(txService, vehicleMapper, vehicleDriverMapper,
                driverQualificationMapper, idempotencyGuard, companyScopeResolver, numberGenerator,
                historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VFO-000001");
        when(vehicleMapper.selectById(5L)).thenReturn(vehicle(5L, 1L, "IDLE", "0"));
        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "FORKLIFT_OPERATOR", "ACTIVE", "QUALIFIED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        when(driverQualificationMapper.selectCount(any())).thenReturn(1L);
    }

    private Vehicle vehicle(long id, long companyId, String status, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleDriver driver(long id, long companyId, String driverType, String driverStatus,
                                 String qualificationStatus, LocalDate effectiveFrom, LocalDate effectiveTo) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(id);
        driver.setCompanyId(companyId);
        driver.setDriverType(driverType);
        driver.setDriverStatus(driverStatus);
        driver.setQualificationStatus(qualificationStatus);
        driver.setEffectiveFrom(effectiveFrom);
        driver.setEffectiveTo(effectiveTo);
        return driver;
    }

    private ForkliftOperationCreateRequest request() {
        ForkliftOperationCreateRequest request = new ForkliftOperationCreateRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setOperatorDriverId(6L);
        request.setOperationDate(LocalDate.of(2026, 3, 5));
        request.setStartAt(LocalDateTime.of(2026, 3, 5, 8, 0));
        request.setStartOperatingHours(new BigDecimal("100.50"));
        request.setWorkDescription("装卸原料");
        return request;
    }

    private ForkliftOperationRecord record(long id, String status) {
        ForkliftOperationRecord record = new ForkliftOperationRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(3L);
        record.setOperationNo("GAD-VFO-000001");
        record.setVehicleId(5L);
        record.setOperatorDriverId(6L);
        record.setOperationDate(LocalDate.of(2026, 3, 5));
        record.setStartAt(LocalDateTime.of(2026, 3, 5, 8, 0));
        record.setStartOperatingHours(new BigDecimal("100.50"));
        record.setOperationStatus(status);
        record.setAbnormalFlag(0);
        return record;
    }

    @Test
    void create_defaultsInProgressAndRecordsHistory() {
        when(txService.create(any(ForkliftOperationRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(1000L);

        String result = service.create(request(), "k");

        assertEquals("1000", result);
        ArgumentCaptor<ForkliftOperationRecord> captor = ArgumentCaptor.forClass(ForkliftOperationRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ForkliftOperationRecord saved = captor.getValue();
        assertEquals(ForkliftOperationConstants.STATUS_IN_PROGRESS, saved.getOperationStatus());
        assertEquals(0, saved.getAbnormalFlag());
        assertEquals(2L, saved.getRecordedBy());
        assertEquals("GAD-VFO-000001", saved.getOperationNo());
        assertEquals(new BigDecimal("100.50"), saved.getStartOperatingHours());
        assertEquals("装卸原料", saved.getWorkDescription());
        verify(historyService).record(eq(1L), eq(ForkliftOperationConstants.HISTORY_BUSINESS_TYPE), eq(1000L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_rejectsUnqualifiedOperatorArchive() {
        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "DRIVER", "ACTIVE", "QUALIFIED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员不具备叉车操作资格类型"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "FORKLIFT_OPERATOR", "SUSPENDED", "QUALIFIED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员档案非启用状态"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "FORKLIFT_OPERATOR", "ACTIVE", "PENDING",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员资格状态未达标"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "FORKLIFT_OPERATOR", "ACTIVE", "QUALIFIED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 4)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作日期不在操作人员档案有效期内"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "FORKLIFT_OPERATOR", "ACTIVE", "QUALIFIED",
                LocalDate.of(2026, 3, 6), LocalDate.of(2026, 12, 31)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作日期不在操作人员档案有效期内"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员档案不存在或无权访问"));

        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 9L,
                "FORKLIFT_OPERATOR", "ACTIVE", "QUALIFIED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员档案不存在或无权访问"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_rejectsMissingValidForkliftCert() {
        when(driverQualificationMapper.selectCount(any())).thenReturn(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员无有效叉车证"));

        when(driverQualificationMapper.selectCount(any())).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("操作人员无有效叉车证"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_allowsBothTypeAndOptionalFields() {
        when(vehicleDriverMapper.selectById(6L)).thenReturn(driver(6L, 1L,
                "BOTH", "ACTIVE", "QUALIFIED", null, null));
        when(txService.create(any(ForkliftOperationRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(1001L);
        ForkliftOperationCreateRequest request = request();
        request.setTaskId(12L);
        request.setWorkLocationId(7L);

        assertEquals("1001", service.create(request, "k"));

        ArgumentCaptor<ForkliftOperationRecord> captor = ArgumentCaptor.forClass(ForkliftOperationRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(12L, captor.getValue().getTaskId());
        assertEquals(7L, captor.getValue().getWorkLocationId());
    }

    @Test
    void create_validatesBasicFieldsAndVehicle() {
        ForkliftOperationCreateRequest noSite = request();
        noSite.setSiteId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noSite, "k"))
                .getMessage().contains("站点ID不能为空"));

        ForkliftOperationCreateRequest noDate = request();
        noDate.setOperationDate(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDate, "k"))
                .getMessage().contains("运行日期不能为空"));

        ForkliftOperationCreateRequest noStart = request();
        noStart.setStartAt(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noStart, "k"))
                .getMessage().contains("开始时间不能为空"));

        ForkliftOperationCreateRequest noHours = request();
        noHours.setStartOperatingHours(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noHours, "k"))
                .getMessage().contains("开始累计运行小时不能为空"));

        ForkliftOperationCreateRequest negativeHours = request();
        negativeHours.setStartOperatingHours(new BigDecimal("-0.01"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeHours, "k"))
                .getMessage().contains("开始累计运行小时不能为负数"));

        ForkliftOperationCreateRequest badTask = request();
        badTask.setTaskId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badTask, "k"))
                .getMessage().contains("关联任务ID不正确"));

        ForkliftOperationCreateRequest badOperatorId = request();
        badOperatorId.setOperatorDriverId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badOperatorId, "k"))
                .getMessage().contains("操作人员档案ID不能为空"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "SCRAPPED", "0"));
        ForkliftOperationCreateRequest scrapped = request();
        scrapped.setVehicleId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记叉车运行记录"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void complete_computesOperatingHoursUsedAndUpdatesFields() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(record(10L, ForkliftOperationConstants.STATUS_IN_PROGRESS));
        ForkliftOperationCompleteRequest request = new ForkliftOperationCompleteRequest();
        request.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        request.setEndOperatingHours(new BigDecimal("103.75"));
        request.setWorkLocationId(8L);
        request.setWorkDescription("完成装卸");
        request.setAbnormalFlag(1);
        request.setAbnormalDescription("轻微异响");

        service.complete(1L, 10L, request, "k");

        ArgumentCaptor<ForkliftOperationRecord> captor = ArgumentCaptor.forClass(ForkliftOperationRecord.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ForkliftOperationConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(ForkliftOperationConstants.ACTION_COMPLETE), eq(null), eq(operator),
                eq("k"), anyString());
        ForkliftOperationRecord patch = captor.getValue();
        assertEquals(ForkliftOperationConstants.STATUS_COMPLETED, patch.getOperationStatus());
        assertEquals(LocalDateTime.of(2026, 3, 5, 11, 0), patch.getEndAt());
        assertEquals(new BigDecimal("103.75"), patch.getEndOperatingHours());
        assertEquals(new BigDecimal("3.25"), patch.getOperatingHoursUsed());
        assertEquals(8L, patch.getWorkLocationId());
        assertEquals("完成装卸", patch.getWorkDescription());
        assertEquals(1, patch.getAbnormalFlag());
        assertEquals("轻微异响", patch.getAbnormalDescription());
        verify(historyService).record(eq(1L), eq(ForkliftOperationConstants.HISTORY_BUSINESS_TYPE), eq(10L),
                eq("STATUS_CHANGE"), anyString(), anyString(), eq(null), eq(2L));
    }

    @Test
    void complete_validatesStatusTimeHoursAndAbnormalFlag() {
        ForkliftOperationCompleteRequest request = new ForkliftOperationCompleteRequest();
        request.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        request.setEndOperatingHours(new BigDecimal("102.00"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(record(10L, ForkliftOperationConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 10L, request, "k"))
                .getMessage().contains("仅进行中的叉车运行记录可完成"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(record(11L, ForkliftOperationConstants.STATUS_IN_PROGRESS));
        ForkliftOperationCompleteRequest early = new ForkliftOperationCompleteRequest();
        early.setEndAt(LocalDateTime.of(2026, 3, 5, 7, 0));
        early.setEndOperatingHours(new BigDecimal("102.00"));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, early, "k"))
                .getMessage().contains("结束时间不能早于开始时间"));

        ForkliftOperationCompleteRequest noEndHours = new ForkliftOperationCompleteRequest();
        noEndHours.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, noEndHours, "k"))
                .getMessage().contains("结束累计运行小时不能为空"));

        ForkliftOperationCompleteRequest lessHours = new ForkliftOperationCompleteRequest();
        lessHours.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        lessHours.setEndOperatingHours(new BigDecimal("99.00"));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, lessHours, "k"))
                .getMessage().contains("结束累计运行小时不能小于开始累计运行小时"));

        ForkliftOperationCompleteRequest badFlag = new ForkliftOperationCompleteRequest();
        badFlag.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        badFlag.setEndOperatingHours(new BigDecimal("102.00"));
        badFlag.setAbnormalFlag(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, badFlag, "k"))
                .getMessage().contains("是否异常只能为 0 或 1"));

        assertTrue(assertThrows(ServiceException.class, () -> service.complete(1L, 11L, null, "k"))
                .getMessage().contains("请求体不能为空"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void abnormal_requiresInProgressAndDescription() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(record(10L, ForkliftOperationConstants.STATUS_IN_PROGRESS));
        ForkliftOperationAbnormalRequest request = new ForkliftOperationAbnormalRequest();
        request.setAbnormalDescription(" 液压系统泄漏 ");

        service.abnormal(1L, 10L, request, "k");

        ArgumentCaptor<ForkliftOperationRecord> captor = ArgumentCaptor.forClass(ForkliftOperationRecord.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ForkliftOperationConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(ForkliftOperationConstants.ACTION_ABNORMAL), eq("液压系统泄漏"),
                eq(operator), eq("k"), anyString());
        assertEquals(ForkliftOperationConstants.STATUS_ABNORMAL, captor.getValue().getOperationStatus());
        assertEquals(1, captor.getValue().getAbnormalFlag());
        assertEquals("液压系统泄漏", captor.getValue().getAbnormalDescription());

        ForkliftOperationAbnormalRequest blank = new ForkliftOperationAbnormalRequest();
        blank.setAbnormalDescription(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.abnormal(1L, 10L, blank, "k"))
                .getMessage().contains("异常说明不能为空"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(record(11L, ForkliftOperationConstants.STATUS_CANCELLED));
        assertTrue(assertThrows(ServiceException.class, () -> service.abnormal(1L, 11L, request, "k"))
                .getMessage().contains("仅进行中的叉车运行记录可登记异常"));

        assertTrue(assertThrows(ServiceException.class, () -> service.abnormal(1L, 10L, null, "k"))
                .getMessage().contains("请求体不能为空"));
    }

    @Test
    void cancel_onlyFromInProgress() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(record(10L, ForkliftOperationConstants.STATUS_IN_PROGRESS));
        ForkliftOperationActionRequest request = new ForkliftOperationActionRequest();
        request.setReason("临时调度变更");

        service.cancel(1L, 10L, request, "k");

        ArgumentCaptor<ForkliftOperationRecord> captor = ArgumentCaptor.forClass(ForkliftOperationRecord.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ForkliftOperationConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(ForkliftOperationConstants.ACTION_CANCEL), eq("临时调度变更"),
                eq(operator), eq("k"), anyString());
        assertEquals(ForkliftOperationConstants.STATUS_CANCELLED, captor.getValue().getOperationStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(record(11L, ForkliftOperationConstants.STATUS_ABNORMAL));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 11L, null, "k"))
                .getMessage().contains("仅进行中的叉车运行记录可取消"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        ForkliftOperationCompleteRequest complete = new ForkliftOperationCompleteRequest();
        complete.setEndAt(LocalDateTime.of(2026, 3, 5, 11, 0));
        complete.setEndOperatingHours(new BigDecimal("102.00"));
        service.complete(1L, 10L, complete, "k");
        service.cancel(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("叉车运行记录不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new ForkliftOperationQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
        assertNotNull(new ForkliftOperationRecord());
    }
}
