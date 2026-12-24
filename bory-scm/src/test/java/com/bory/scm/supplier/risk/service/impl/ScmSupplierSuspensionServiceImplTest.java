package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspensionHistory;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.SuspensionCreateRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionHistoryMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionDetailVO;

class ScmSupplierSuspensionServiceImplTest
{
    private ScmSupplierSuspensionMapper suspensionMapper;
    private ScmSupplierSuspensionHistoryMapper historyMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierSuspensionServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierSuspension.class);
        initTableInfo(ScmSupplierSuspensionHistory.class);
        suspensionMapper = mock(ScmSupplierSuspensionMapper.class);
        historyMapper = mock(ScmSupplierSuspensionHistoryMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(suspensionMapper.insert(any(ScmSupplierSuspension.class))).thenReturn(1);
        when(suspensionMapper.updateById(any(ScmSupplierSuspension.class))).thenReturn(1);
        when(historyMapper.insert(any(ScmSupplierSuspensionHistory.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_SUSPENSION"), anyLong()))
                .thenReturn("SCM-SP-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierSuspensionServiceImpl(suspensionMapper, historyMapper, supplierMapper,
                numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static SuspensionCreateRequest request(boolean emergency)
    {
        return new SuspensionCreateRequest(10L, "SUPPLIER", null, null, "RISK_CRITICAL", 70L, 80L,
                1, LocalDateTime.of(2027, 1, 15, 0, 0), "发现重大合规风险", emergency);
    }

    @Test
    void createNormalSuspensionStartsPendingApprovalWithHistory()
    {
        SuspensionDetailVO result = service.createSuspension(request(false), 99L);

        ArgumentCaptor<ScmSupplierSuspension> sCap = ArgumentCaptor.forClass(ScmSupplierSuspension.class);
        verify(suspensionMapper).insert(sCap.capture());
        ScmSupplierSuspension suspension = sCap.getValue();
        assertNotNull(suspension.getId());
        assertEquals("SCM-SP-202612-000001", suspension.getSuspensionCode());
        assertEquals(10L, suspension.getSupplierId());
        assertEquals("SUPPLIER", suspension.getSuspensionScope());
        assertEquals("SUPPLIER", suspension.getTargetType());
        assertEquals(10L, suspension.getTargetId());
        assertEquals("RISK_CRITICAL", suspension.getSuspensionReasonType());
        assertEquals(70L, suspension.getRiskEventId());
        assertEquals(80L, suspension.getRiskAssessmentId());
        assertEquals("PENDING_APPROVAL", suspension.getSuspensionStatus());
        assertEquals(1, suspension.getApprovalRequired());
        assertNull(suspension.getSuspendedAt());
        assertEquals(LocalDateTime.of(2027, 1, 15, 0, 0), suspension.getPlannedRestoreAt());
        assertEquals(99L, suspension.getCreatedBy());
        assertNotNull(suspension.getCreatedAt());

        ArgumentCaptor<ScmSupplierSuspensionHistory> hCap = ArgumentCaptor.forClass(
                ScmSupplierSuspensionHistory.class);
        verify(historyMapper).insert(hCap.capture());
        ScmSupplierSuspensionHistory history = hCap.getValue();
        assertEquals(suspension.getId(), history.getSuspensionId());
        assertEquals(1, history.getTransitionNo());
        assertNull(history.getOldStatus());
        assertEquals("PENDING_APPROVAL", history.getNewStatus());
        assertEquals("CREATE", history.getOperationType());
        assertEquals(99L, history.getOperatorId());
        assertEquals("PENDING_APPROVAL", result.suspension().suspensionStatus());
        assertEquals(1, result.histories().size());
    }

    @Test
    void emergencySuspensionActivatesImmediatelyButStillRecordsReviewFields()
    {
        service.createSuspension(request(true), 99L);

        ArgumentCaptor<ScmSupplierSuspension> sCap = ArgumentCaptor.forClass(ScmSupplierSuspension.class);
        verify(suspensionMapper).insert(sCap.capture());
        ScmSupplierSuspension suspension = sCap.getValue();
        assertEquals("ACTIVE", suspension.getSuspensionStatus());
        assertEquals(1, suspension.getApprovalRequired());
        assertNotNull(suspension.getSuspendedAt());
        ArgumentCaptor<ScmSupplierSuspensionHistory> hCap = ArgumentCaptor.forClass(
                ScmSupplierSuspensionHistory.class);
        verify(historyMapper).insert(hCap.capture());
        assertEquals("EMERGENCY_CREATE", hCap.getValue().getOperationType());
        assertEquals("ACTIVE", hCap.getValue().getNewStatus());
    }

    @Test
    void duplicateOpenSuspensionForSameScopeIsRejected()
    {
        when(suspensionMapper.countOpenByScope(10L, "SUPPLIER", 10L)).thenReturn(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createSuspension(request(false), 99L));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("该供应商目标范围已存在未结束的暂停记录", ex.getMessage());
    }

    @Test
    void approveSuspensionActivatesAndRecordsHistory()
    {
        ScmSupplierSuspension suspension = suspension("PENDING_APPROVAL");
        when(suspensionMapper.selectByIdForUpdate(600L)).thenReturn(suspension);
        when(historyMapper.selectMaxTransitionNo(600L)).thenReturn(1);

        service.approveSuspension(600L, new OperationReasonRequest("审批通过"), 77L);

        assertEquals("ACTIVE", suspension.getSuspensionStatus());
        assertEquals(77L, suspension.getApprovedBy());
        assertNotNull(suspension.getApprovedAt());
        assertNotNull(suspension.getSuspendedAt());
        ArgumentCaptor<ScmSupplierSuspensionHistory> cap = ArgumentCaptor.forClass(
                ScmSupplierSuspensionHistory.class);
        verify(historyMapper).insert(cap.capture());
        assertEquals(2, cap.getValue().getTransitionNo());
        assertEquals("PENDING_APPROVAL", cap.getValue().getOldStatus());
        assertEquals("ACTIVE", cap.getValue().getNewStatus());
        assertEquals("APPROVE", cap.getValue().getOperationType());
        assertEquals(77L, cap.getValue().getOperatorId());
    }

    @Test
    void rejectAndCancelOnlyAllowedFromPendingApproval()
    {
        ScmSupplierSuspension rejected = suspension("PENDING_APPROVAL");
        when(suspensionMapper.selectByIdForUpdate(601L)).thenReturn(rejected);
        service.rejectSuspension(601L, new OperationReasonRequest("证据不足"), 77L);
        assertEquals("REJECTED", rejected.getSuspensionStatus());
        assertEquals(77L, rejected.getApprovedBy());
        assertNotNull(rejected.getApprovedAt());

        ScmSupplierSuspension cancelled = suspension("PENDING_APPROVAL");
        when(suspensionMapper.selectByIdForUpdate(602L)).thenReturn(cancelled);
        service.cancelSuspension(602L, new OperationReasonRequest("误报"), 77L);
        assertEquals("CANCELLED", cancelled.getSuspensionStatus());

        ScmSupplierSuspension active = suspension("ACTIVE");
        when(suspensionMapper.selectByIdForUpdate(603L)).thenReturn(active);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rejectSuspension(603L, new OperationReasonRequest("x"), 77L));
        assertEquals("暂停状态不允许从 ACTIVE 变更为 REJECTED", ex.getMessage());
    }

    @Test
    void restoreRequiresRequestThenApproval()
    {
        ScmSupplierSuspension suspension = suspension("ACTIVE");
        when(suspensionMapper.selectByIdForUpdate(604L)).thenReturn(suspension);
        when(historyMapper.selectMaxTransitionNo(604L)).thenReturn(4);

        service.requestRestore(604L, new OperationReasonRequest("整改验证通过"), 77L);
        assertEquals("RELEASE_PENDING", suspension.getSuspensionStatus());

        service.approveRestore(604L, new OperationReasonRequest("批准恢复"), 78L);
        assertEquals("RELEASED", suspension.getSuspensionStatus());
        assertNotNull(suspension.getReinstatedAt());

        ArgumentCaptor<ScmSupplierSuspensionHistory> cap = ArgumentCaptor.forClass(
                ScmSupplierSuspensionHistory.class);
        verify(historyMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
        assertEquals("REQUEST_RESTORE", cap.getAllValues().get(0).getOperationType());
        assertEquals("RELEASE_PENDING", cap.getAllValues().get(0).getNewStatus());
        assertEquals("APPROVE_RESTORE", cap.getAllValues().get(1).getOperationType());
        assertEquals("RELEASED", cap.getAllValues().get(1).getNewStatus());
        assertEquals(78L, cap.getAllValues().get(1).getOperatorId());
    }

    private static ScmSupplierSuspension suspension(String status)
    {
        ScmSupplierSuspension suspension = new ScmSupplierSuspension();
        suspension.setId(600L);
        suspension.setSuspensionCode("SCM-SP-202612-000001");
        suspension.setSupplierId(10L);
        suspension.setSuspensionScope("SUPPLIER");
        suspension.setTargetType("SUPPLIER");
        suspension.setTargetId(10L);
        suspension.setSuspensionReasonType("RISK_CRITICAL");
        suspension.setSuspensionStatus(status);
        suspension.setApprovalRequired(1);
        suspension.setSuspensionReason("测试");
        suspension.setCreatedBy(99L);
        suspension.setCreatedAt(LocalDateTime.now().minusDays(1));
        return suspension;
    }
}
