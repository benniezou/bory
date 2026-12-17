package com.bory.gad.vehicle.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.constants.VehicleDocumentConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDocument;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleDocumentMapper;
import com.bory.gad.vehicle.archive.service.impl.VehicleDocumentServiceImpl;
import com.bory.gad.vehicle.archive.service.impl.VehicleDocumentTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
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
 * 车辆证照：VALID 默认值、车辆归属校验、REVOKED 不可改且车辆不可变、
 * VALID/EXPIRED/REVOKED 状态流转、幂等重放与公司隔离。
 */
class VehicleDocumentGuardTest extends VehicleArchiveGuardTestBase {

    private VehicleDocumentTxService txService;

    private VehicleDocumentMapper documentMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private VehicleDocumentServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleDocumentTxService.class);
        documentMapper = mock(VehicleDocumentMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new VehicleDocumentServiceImpl(txService, documentMapper, vehicleMapper,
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

    private VehicleDocumentUpsertRequest request() {
        VehicleDocumentUpsertRequest request = new VehicleDocumentUpsertRequest();
        request.setCompanyId(1L);
        request.setVehicleId(9L);
        request.setDocumentType("registration");
        request.setDocumentNo("DOC-001");
        request.setDocumentName("行驶证");
        request.setIssuingAuthority("车管所");
        request.setIssueDate(LocalDate.of(2026, 1, 1));
        request.setExpiryDate(LocalDate.of(2027, 1, 1));
        return request;
    }

    private VehicleDocument document(long id, String status) {
        VehicleDocument document = new VehicleDocument();
        document.setId(id);
        document.setCompanyId(1L);
        document.setVehicleId(9L);
        document.setDocumentType("REGISTRATION");
        document.setDocumentNo("DOC-001");
        document.setDocumentName("行驶证");
        document.setDocumentStatus(status);
        return document;
    }

    @Test
    void create_forcesValidAndSaves() {
        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "0"));
        when(txService.create(any(VehicleDocument.class), eq(operator), eq("k"), anyString())).thenReturn(401L);

        String result = service.create(request(), "k");

        assertEquals("401", result);
        ArgumentCaptor<VehicleDocument> captor = ArgumentCaptor.forClass(VehicleDocument.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleDocument saved = captor.getValue();
        assertEquals(VehicleDocumentConstants.STATUS_VALID, saved.getDocumentStatus());
        assertEquals("REGISTRATION", saved.getDocumentType());
        assertEquals("DOC-001", saved.getDocumentNo());
        assertEquals("行驶证", saved.getDocumentName());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(9L, saved.getVehicleId());
    }

    @Test
    void create_requiresVehicleAndValidatesFields() {
        when(vehicleMapper.selectById(9L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(request(), "k"))
                .getMessage().contains("车辆不存在或不属于当前公司"));

        VehicleDocumentUpsertRequest badType = request();
        badType.setDocumentType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("证照类型不正确"));

        VehicleDocumentUpsertRequest noName = request();
        noName.setDocumentName(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noName, "k"))
                .getMessage().contains("证照名称不能为空"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_validatesDateOrder() {
        VehicleDocumentUpsertRequest reversed = request();
        reversed.setIssueDate(LocalDate.of(2027, 1, 2));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("签发日期不能晚于有效期截止日期"));
    }

    @Test
    void update_blockedWhenRevokedAndVehicleImmutable() {
        VehicleDocumentUpsertRequest revokedRequest = request();
        revokedRequest.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(document(10L, VehicleDocumentConstants.STATUS_REVOKED));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(revokedRequest, "k"))
                .getMessage().contains("已吊销的车辆证照不可修改"));

        VehicleDocumentUpsertRequest changeVehicle = request();
        changeVehicle.setId(11L);
        changeVehicle.setVehicleId(99L);
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(document(11L, VehicleDocumentConstants.STATUS_VALID));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(changeVehicle, "k"))
                .getMessage().contains("证照所属车辆不允许修改"));
        verify(txService, never()).updateNotRevoked(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_validSucceeds() {
        VehicleDocument current = document(12L, VehicleDocumentConstants.STATUS_VALID);
        when(txService.selectInCompany(1L, 12L)).thenReturn(current);
        VehicleDocumentUpsertRequest request = request();
        request.setId(12L);
        request.setVehicleId(null);
        request.setDocumentNo("DOC-002");

        service.update(request, "k");

        ArgumentCaptor<VehicleDocument> captor = ArgumentCaptor.forClass(VehicleDocument.class);
        verify(txService).updateNotRevoked(eq(1L), eq(current), captor.capture(), eq(operator),
                eq("k"), anyString());
        VehicleDocument patch = captor.getValue();
        assertEquals(12L, patch.getId());
        assertEquals(9L, patch.getVehicleId());
        assertEquals("DOC-002", patch.getDocumentNo());
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void changeStatus_allowedFlow() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(document(10L, VehicleDocumentConstants.STATUS_VALID));
        when(txService.selectInCompany(1L, 11L))
                .thenReturn(document(11L, VehicleDocumentConstants.STATUS_EXPIRED));
        when(txService.selectInCompany(1L, 12L))
                .thenReturn(document(12L, VehicleDocumentConstants.STATUS_VALID));

        service.changeStatus(1L, 10L, "expired", "已过有效期", "k");
        service.changeStatus(1L, 11L, "VALID", null, "k");
        service.changeStatus(1L, 12L, "REVOKED", "依法吊销", "k");

        ArgumentCaptor<VehicleDocument> captor = ArgumentCaptor.forClass(VehicleDocument.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleDocumentConstants.STATUS_VALID),
                captor.capture(), eq(VehicleDocumentConstants.ACTION_EXPIRE), eq("已过有效期"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleDocumentConstants.STATUS_EXPIRED, captor.getValue().getDocumentStatus());

        ArgumentCaptor<VehicleDocument> captor2 = ArgumentCaptor.forClass(VehicleDocument.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleDocumentConstants.STATUS_EXPIRED),
                captor2.capture(), eq(VehicleDocumentConstants.ACTION_VALIDATE), eq(null),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleDocumentConstants.STATUS_VALID, captor2.getValue().getDocumentStatus());

        ArgumentCaptor<VehicleDocument> captor3 = ArgumentCaptor.forClass(VehicleDocument.class);
        verify(txService).transition(eq(1L), eq(12L), eq(VehicleDocumentConstants.STATUS_VALID),
                captor3.capture(), eq(VehicleDocumentConstants.ACTION_REVOKE), eq("依法吊销"),
                eq(operator), eq("k"), anyString());
        assertEquals(VehicleDocumentConstants.STATUS_REVOKED, captor3.getValue().getDocumentStatus());
    }

    @Test
    void changeStatus_rejectsTerminalSameAndInvalidTarget() {
        when(txService.selectInCompany(1L, 13L))
                .thenReturn(document(13L, VehicleDocumentConstants.STATUS_REVOKED));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 13L, "VALID", null, "k"))
                .getMessage().contains("已吊销的车辆证照状态不可再变更"));

        when(txService.selectInCompany(1L, 14L))
                .thenReturn(document(14L, VehicleDocumentConstants.STATUS_VALID));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 14L, "VALID", null, "k"))
                .getMessage().contains("不能从"));
        assertTrue(assertThrows(ServiceException.class, () -> service.changeStatus(1L, 14L, "BAD", null, "k"))
                .getMessage().contains("车辆证照状态不正确"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(66L);
        assertEquals("66", service.create(request(), "k"));
        service.changeStatus(1L, 10L, "REVOKED", null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("车辆证照不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleDocumentQuery()))
                .getMessage().contains("缺少公司ID"));
    }
}
