package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.dto.VehicleDriverQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDriverUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleDriverServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleDriverTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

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
 * 驾驶员档案：ACTIVE/PENDING 默认值、员工唯一校验、INACTIVE 不可改、
 * ACTIVE⇄SUSPENDED/INACTIVE 状态守卫及幂等重放/公司隔离。
 */
class VehicleDriverGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleDriverTxService txService;

    private VehicleDriverMapper driverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private VehicleDriverServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleDriverTxService.class);
        driverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new VehicleDriverServiceImpl(txService, driverMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(driverMapper.selectCount(any())).thenReturn(0L);
    }

    private VehicleDriverUpsertRequest request() {
        VehicleDriverUpsertRequest request = new VehicleDriverUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setEmployeeId(5L);
        request.setEmployeeName("张三");
        request.setEmployeeNo("E001");
        request.setDriverType("driver");
        request.setMobile("13800000000");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private VehicleDriver driver(long id, String status, String qualificationStatus) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(id);
        driver.setCompanyId(1L);
        driver.setSiteId(3L);
        driver.setEmployeeId(5L);
        driver.setEmployeeName("张三");
        driver.setDriverType("DRIVER");
        driver.setDriverStatus(status);
        driver.setQualificationStatus(qualificationStatus);
        return driver;
    }

    @Test
    void create_defaultsActiveAndPending() {
        when(txService.create(any(VehicleDriver.class), eq(operator), eq("k"), anyString())).thenReturn(201L);

        String result = service.create(request(), "k");

        assertEquals("201", result);
        ArgumentCaptor<VehicleDriver> captor = ArgumentCaptor.forClass(VehicleDriver.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleDriver saved = captor.getValue();
        assertEquals(VehicleDriverConstants.STATUS_ACTIVE, saved.getDriverStatus());
        assertEquals(VehicleDriverConstants.QUALIFICATION_PENDING, saved.getQualificationStatus());
        assertEquals("DRIVER", saved.getDriverType());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals(1L, saved.getCompanyId());
    }

    @Test
    void create_validatesTypeNameDateAndSite() {
        VehicleDriverUpsertRequest badType = request();
        badType.setDriverType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("驾驶员类型不正确"));

        VehicleDriverUpsertRequest noName = request();
        noName.setEmployeeName(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noName, "k"))
                .getMessage().contains("员工姓名不能为空"));

        VehicleDriverUpsertRequest noSite = request();
        noSite.setSiteId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noSite, "k"))
                .getMessage().contains("站点ID不能为空"));

        VehicleDriverUpsertRequest reversed = request();
        reversed.setEffectiveFrom(LocalDate.of(2026, 12, 31));
        reversed.setEffectiveTo(LocalDate.of(2026, 1, 1));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("生效开始日期不能晚于结束日期"));

        VehicleDriverUpsertRequest badQualification = request();
        badQualification.setQualificationStatus("UNKNOWN");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badQualification, "k"))
                .getMessage().contains("资格状态不正确"));
    }

    @Test
    void create_rejectsDuplicateEmployee() {
        when(driverMapper.selectCount(any())).thenReturn(1L);

        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("该员工已存在驾驶员档案"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenInactive() {
        VehicleDriverUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(driver(10L, VehicleDriverConstants.STATUS_INACTIVE,
                        VehicleDriverConstants.QUALIFICATION_QUALIFIED));

        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("已停用的驾驶员档案不可修改"));
        verify(txService, never()).updateActiveOrSuspended(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_succeedsRetainingEmployeeAndQualification() {
        VehicleDriver current = driver(10L, VehicleDriverConstants.STATUS_ACTIVE,
                VehicleDriverConstants.QUALIFICATION_QUALIFIED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        VehicleDriverUpsertRequest request = request();
        request.setId(10L);
        request.setEmployeeId(null);
        request.setQualificationStatus(null);
        request.setEmployeeName("张三丰");

        service.update(request, "k");

        ArgumentCaptor<VehicleDriver> captor = ArgumentCaptor.forClass(VehicleDriver.class);
        verify(txService).updateActiveOrSuspended(eq(1L), eq(current), captor.capture(), eq(operator),
                eq("k"), anyString());
        VehicleDriver patch = captor.getValue();
        assertEquals(5L, patch.getEmployeeId());
        assertEquals("张三丰", patch.getEmployeeName());
        assertEquals(VehicleDriverConstants.QUALIFICATION_QUALIFIED, patch.getQualificationStatus());
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void update_checksEmployeeUnique() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(driver(10L, VehicleDriverConstants.STATUS_ACTIVE,
                        VehicleDriverConstants.QUALIFICATION_PENDING));
        VehicleDriverUpsertRequest request = request();
        request.setId(10L);
        request.setEmployeeId(6L);
        when(driverMapper.selectCount(any())).thenReturn(1L);

        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("该员工已存在驾驶员档案"));
        verify(txService, never()).updateActiveOrSuspended(any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeStatus_activeToSuspendedAndSuspendedToActive() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(driver(10L, VehicleDriverConstants.STATUS_ACTIVE,
                        VehicleDriverConstants.QUALIFICATION_PENDING));
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(driver(11L, VehicleDriverConstants.STATUS_SUSPENDED,
                        VehicleDriverConstants.QUALIFICATION_PENDING));

        service.changeStatus(1L, 10L, "suspended", "外出培训", "k");
        service.changeStatus(1L, 11L, "ACTIVE", null, "k");

        ArgumentCaptor<VehicleDriver> captor = ArgumentCaptor.forClass(VehicleDriver.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleDriverConstants.STATUS_ACTIVE),
                captor.capture(), eq(VehicleDriverConstants.ACTION_SUSPEND), eq("外出培训"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleDriverConstants.STATUS_SUSPENDED, captor.getValue().getDriverStatus());

        ArgumentCaptor<VehicleDriver> captor2 = ArgumentCaptor.forClass(VehicleDriver.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleDriverConstants.STATUS_SUSPENDED),
                captor2.capture(), eq(VehicleDriverConstants.ACTION_ACTIVATE), eq(null),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleDriverConstants.STATUS_ACTIVE, captor2.getValue().getDriverStatus());
    }

    @Test
    void changeStatus_inactiveTerminalAndRejectsInvalidTargets() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(driver(10L, VehicleDriverConstants.STATUS_INACTIVE,
                        VehicleDriverConstants.QUALIFICATION_PENDING));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 10L, "ACTIVE", null, "k"))
                .getMessage().contains("驾驶员档案已停用"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(driver(11L, VehicleDriverConstants.STATUS_ACTIVE,
                        VehicleDriverConstants.QUALIFICATION_PENDING));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 11L, "ACTIVE", null, "k"))
                .getMessage().contains("不能从"));

        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 11L, "BAD", null, "k"))
                .getMessage().contains("驾驶员状态不正确"));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 11L, " ", null, "k"))
                .getMessage().contains("目标状态不能为空"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        service.changeStatus(1L, 10L, "SUSPENDED", null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("驾驶员档案不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleDriverQuery()))
                .getMessage().contains("缺少公司ID"));
    }
}
