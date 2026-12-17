package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.DriverQualificationConstants;
import com.bory.gad.vehicle.archive.domain.DriverQualification;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.dto.DriverQualificationQuery;
import com.bory.gad.vehicle.archive.dto.DriverQualificationUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.DriverQualificationMapper;
import com.bory.gad.vehicle.archive.service.impl.DriverQualificationServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.DriverQualificationTxService;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 驾驶员资格证照：VALID 默认值、所属驾驶员存在性/编号唯一、REVOKED 不可改且驾驶员不可变、
 * 状态机许可/吊销终态、核验一次性以及幂等重放/公司隔离。
 */
class DriverQualificationGuardTest extends VehicleArchiveGuardTestBase {

    private DriverQualificationTxService txService;

    private DriverQualificationMapper qualificationMapper;

    private VehicleDriverTxService driverTxService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DriverQualificationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DriverQualificationTxService.class);
        qualificationMapper = mock(DriverQualificationMapper.class);
        driverTxService = mock(VehicleDriverTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DriverQualificationServiceImpl(txService, qualificationMapper, driverTxService,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(qualificationMapper.selectCount(any())).thenReturn(0L);
    }

    private VehicleDriver driver(long id) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(id);
        driver.setCompanyId(1L);
        return driver;
    }

    private DriverQualificationUpsertRequest request() {
        DriverQualificationUpsertRequest request = new DriverQualificationUpsertRequest();
        request.setCompanyId(1L);
        request.setDriverId(5L);
        request.setQualificationType("driving_license");
        request.setQualificationNo("LIC-001");
        request.setQualificationLevel("C1");
        request.setIssuingAuthority("交通局");
        request.setIssueDate(LocalDate.of(2026, 1, 1));
        request.setExpiryDate(LocalDate.of(2028, 1, 1));
        return request;
    }

    private DriverQualification qualification(long id, String status) {
        DriverQualification qualification = new DriverQualification();
        qualification.setId(id);
        qualification.setCompanyId(1L);
        qualification.setDriverId(5L);
        qualification.setQualificationType("DRIVING_LICENSE");
        qualification.setQualificationNo("LIC-001");
        qualification.setQualificationStatus(status);
        return qualification;
    }

    @Test
    void create_forcesValidAndSaves() {
        when(driverTxService.selectInCompany(1L, 5L)).thenReturn(driver(5L));
        when(txService.create(any(DriverQualification.class), eq(operator), eq("k"), anyString())).thenReturn(301L);

        String result = service.create(request(), "k");

        assertEquals("301", result);
        ArgumentCaptor<DriverQualification> captor = ArgumentCaptor.forClass(DriverQualification.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        DriverQualification saved = captor.getValue();
        assertEquals(DriverQualificationConstants.STATUS_VALID, saved.getQualificationStatus());
        assertEquals("DRIVING_LICENSE", saved.getQualificationType());
        assertEquals("LIC-001", saved.getQualificationNo());
        assertEquals(5L, saved.getDriverId());
        assertEquals(1L, saved.getCompanyId());
    }

    @Test
    void create_requiresExistingDriverInCompany() {
        when(driverTxService.selectInCompany(1L, 5L)).thenReturn(null);

        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("驾驶员档案不存在或无权访问"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_validatesTypeNoAndDates() {
        DriverQualificationUpsertRequest badType = request();
        badType.setQualificationType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("证照类型不正确"));

        DriverQualificationUpsertRequest noNo = request();
        noNo.setQualificationNo(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noNo, "k"))
                .getMessage().contains("证照编号不能为空"));

        DriverQualificationUpsertRequest reversed = request();
        reversed.setIssueDate(LocalDate.of(2028, 1, 2));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("发证日期不能晚于有效期截止日期"));
    }

    @Test
    void create_rejectsDuplicateQualificationNo() {
        when(driverTxService.selectInCompany(1L, 5L)).thenReturn(driver(5L));
        when(qualificationMapper.selectCount(any())).thenReturn(1L);

        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("证照编号已存在"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenRevokedAndDriverImmutable() {
        DriverQualificationUpsertRequest revokedRequest = request();
        revokedRequest.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(qualification(10L, DriverQualificationConstants.STATUS_REVOKED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(revokedRequest, "k"))
                .getMessage().contains("已吊销的资格证照不可修改"));

        DriverQualificationUpsertRequest changeDriver = request();
        changeDriver.setId(11L);
        changeDriver.setDriverId(6L);
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(qualification(11L, DriverQualificationConstants.STATUS_VALID));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(changeDriver, "k"))
                .getMessage().contains("证照所属驾驶员不允许修改"));
        verify(txService, never()).updateNotRevoked(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_validSucceedsAndChecksUnique() {
        DriverQualification current = qualification(12L, DriverQualificationConstants.STATUS_VALID);
        when(txService.selectInCompany(1L, 12L)).thenReturn(current);
        DriverQualificationUpsertRequest request = request();
        request.setId(12L);
        request.setDriverId(null);
        request.setQualificationNo("LIC-002");

        service.update(request, "k");

        ArgumentCaptor<DriverQualification> captor = ArgumentCaptor.forClass(DriverQualification.class);
        verify(txService).updateNotRevoked(eq(1L), eq(current), captor.capture(), eq(operator),
                eq("k"), anyString());
        DriverQualification patch = captor.getValue();
        assertEquals(12L, patch.getId());
        assertEquals(5L, patch.getDriverId());
        assertEquals("LIC-002", patch.getQualificationNo());
        assertNotNull(patch.getUpdatedAt());

        DriverQualification other = qualification(13L, DriverQualificationConstants.STATUS_VALID);
        when(txService.selectInCompany(1L, 13L)).thenReturn(other);
        when(qualificationMapper.selectCount(any())).thenReturn(1L);
        DriverQualificationUpsertRequest duplicate = request();
        duplicate.setId(13L);
        duplicate.setQualificationNo("LIC-999");
        assertTrue(assertThrows(ServiceException.class, () -> service.update(duplicate, "k"))
                .getMessage().contains("证照编号已存在"));
    }

    @Test
    void changeStatus_allowedTransitions() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(qualification(10L, DriverQualificationConstants.STATUS_VALID));
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(qualification(11L, DriverQualificationConstants.STATUS_EXPIRED));
        when(txService.selectInCompany(1L, 12L))
                .thenReturn(qualification(12L, DriverQualificationConstants.STATUS_VALID));

        service.changeStatus(1L, 10L, "suspended", "暂停使用", "k");
        service.changeStatus(1L, 11L, "valid", null, "k");
        service.changeStatus(1L, 12L, "REVOKED", "违规吊销", "k");

        ArgumentCaptor<DriverQualification> captor = ArgumentCaptor.forClass(DriverQualification.class);
        verify(txService).transition(eq(1L), eq(10L), eq(DriverQualificationConstants.STATUS_VALID),
                captor.capture(), eq(DriverQualificationConstants.ACTION_SUSPEND), eq("暂停使用"),
                eq(operator), eq("k"), anyString());
        assertEquals(DriverQualificationConstants.STATUS_SUSPENDED, captor.getValue().getQualificationStatus());

        ArgumentCaptor<DriverQualification> captor2 = ArgumentCaptor.forClass(DriverQualification.class);
        verify(txService).transition(eq(1L), eq(11L), eq(DriverQualificationConstants.STATUS_EXPIRED),
                captor2.capture(), eq(DriverQualificationConstants.ACTION_VALIDATE), isNull(),
                eq(operator), eq("k"), anyString());
        assertEquals(DriverQualificationConstants.STATUS_VALID, captor2.getValue().getQualificationStatus());

        ArgumentCaptor<DriverQualification> captor3 = ArgumentCaptor.forClass(DriverQualification.class);
        verify(txService).transition(eq(1L), eq(12L), eq(DriverQualificationConstants.STATUS_VALID),
                captor3.capture(), eq(DriverQualificationConstants.ACTION_REVOKE), eq("违规吊销"),
                eq(operator), eq("k"), anyString());
        assertEquals(DriverQualificationConstants.STATUS_REVOKED, captor3.getValue().getQualificationStatus());
    }

    @Test
    void changeStatus_rejectsRevokedTerminalSameAndIllegal() {
        when(txService.selectInCompany(1L, 13L))
                .thenReturn(qualification(13L, DriverQualificationConstants.STATUS_REVOKED));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 13L, "VALID", null, "k"))
                .getMessage().contains("已吊销的资格证照状态不可再变更"));

        when(txService.selectInCompany(1L, 14L))
                .thenReturn(qualification(14L, DriverQualificationConstants.STATUS_VALID));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 14L, "VALID", null, "k"))
                .getMessage().contains("不能从"));

        when(txService.selectInCompany(1L, 15L))
                .thenReturn(qualification(15L, DriverQualificationConstants.STATUS_SUSPENDED));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 15L, "EXPIRED", null, "k"))
                .getMessage().contains("不允许从"));

        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 15L, "BAD", null, "k"))
                .getMessage().contains("资格证照状态不正确"));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 15L, " ", null, "k"))
                .getMessage().contains("目标状态不能为空"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void verify_setsVerifierAndRejectsAlreadyVerifiedOrRevoked() {
        DriverQualification pending = qualification(16L, DriverQualificationConstants.STATUS_VALID);
        when(txService.selectInCompany(1L, 16L)).thenReturn(pending);

        service.verify(1L, 16L, "k");

        verify(txService).verify(eq(1L), eq(pending), eq(operator), eq("k"), anyString());

        DriverQualification verified = qualification(17L, DriverQualificationConstants.STATUS_VALID);
        verified.setVerifiedBy(8L);
        when(txService.selectInCompany(1L, 17L)).thenReturn(verified);
        assertTrue(assertThrows(ServiceException.class, () -> service.verify(1L, 17L, "k"))
                .getMessage().contains("证照已核验"));

        when(txService.selectInCompany(1L, 18L))
                .thenReturn(qualification(18L, DriverQualificationConstants.STATUS_REVOKED));
        assertTrue(assertThrows(ServiceException.class, () -> service.verify(1L, 18L, "k"))
                .getMessage().contains("已吊销的资格证照不能核验"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(99L);
        assertEquals("99", service.create(request(), "k"));
        service.changeStatus(1L, 10L, "SUSPENDED", null, "k");
        service.verify(1L, 10L, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("资格证照不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new DriverQualificationQuery()))
                .getMessage().contains("缺少公司ID"));
    }
}
