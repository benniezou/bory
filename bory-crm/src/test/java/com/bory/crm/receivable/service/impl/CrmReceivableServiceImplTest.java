package com.bory.crm.receivable.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;
import com.bory.crm.receivable.domain.CrmPaymentRecord;
import com.bory.crm.receivable.domain.CrmReceiptAllocationSync;
import com.bory.crm.receivable.domain.CrmReceiptSync;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;
import com.bory.crm.receivable.domain.CrmReceivableSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;
import com.bory.crm.receivable.mapper.CrmCollectionFollowupMapper;
import com.bory.crm.receivable.mapper.CrmPaymentRecordMapper;
import com.bory.crm.receivable.mapper.CrmReceiptAllocationSyncMapper;
import com.bory.crm.receivable.mapper.CrmReceiptSyncMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanAdjustmentMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanMapper;
import com.bory.crm.receivable.mapper.CrmReceivableSyncMapper;
import com.bory.crm.receivable.vo.CrmCollectionFollowupVO;
import com.bory.crm.receivable.vo.CrmOverdueReceivableVO;
import com.bory.crm.receivable.vo.CrmPaymentRecordVO;
import com.bory.crm.receivable.vo.CrmReceiptAllocationSyncVO;
import com.bory.crm.receivable.vo.CrmReceiptSyncVO;
import com.bory.crm.receivable.vo.CrmReceivableAdjustmentVO;
import com.bory.crm.receivable.vo.CrmReceivableContractRefVO;
import com.bory.crm.receivable.vo.CrmReceivablePlanVO;
import com.bory.crm.receivable.vo.CrmReceivableSyncVO;

class CrmReceivableServiceImplTest
{
    private CrmReceivablePlanMapper planMapper;
    private CrmReceivablePlanAdjustmentMapper adjustmentMapper;
    private CrmPaymentRecordMapper paymentMapper;
    private CrmCollectionFollowupMapper followupMapper;
    private CrmReceivableSyncMapper receivableSyncMapper;
    private CrmReceiptSyncMapper receiptSyncMapper;
    private CrmReceiptAllocationSyncMapper allocationSyncMapper;
    private CrmCustomerMapper customerMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmReceivableServiceImpl service;

    private final LocalDate planDate = LocalDate.of(2026, 12, 31);
    private final LocalDateTime followupAt = LocalDateTime.of(2026, 12, 23, 9, 0);

    @BeforeEach
    void setUp()
    {
        planMapper = mock(CrmReceivablePlanMapper.class);
        adjustmentMapper = mock(CrmReceivablePlanAdjustmentMapper.class);
        paymentMapper = mock(CrmPaymentRecordMapper.class);
        followupMapper = mock(CrmCollectionFollowupMapper.class);
        receivableSyncMapper = mock(CrmReceivableSyncMapper.class);
        receiptSyncMapper = mock(CrmReceiptSyncMapper.class);
        allocationSyncMapper = mock(CrmReceiptAllocationSyncMapper.class);
        customerMapper = mock(CrmCustomerMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq("CRM_RECEIVABLE_PLAN"), anyLong())).thenReturn("CRM-RP-202612-000001");
        when(numberService.next(eq("CRM_RECEIVABLE_ADJUSTMENT"), anyLong())).thenReturn("CRM-RA-202612-000001");
        when(numberService.next(eq("CRM_PAYMENT"), anyLong())).thenReturn("CRM-PY-202612-000001");
        when(numberService.next(eq("CRM_COLLECTION_FOLLOWUP"), anyLong())).thenReturn("CRM-CF-202612-000001");
        when(planMapper.insert(any(CrmReceivablePlan.class))).thenReturn(1);
        when(planMapper.updateById(any(CrmReceivablePlan.class))).thenReturn(1);
        when(adjustmentMapper.insert(any(CrmReceivablePlanAdjustment.class))).thenReturn(1);
        when(adjustmentMapper.updateById(any(CrmReceivablePlanAdjustment.class))).thenReturn(1);
        when(paymentMapper.insert(any(CrmPaymentRecord.class))).thenReturn(1);
        when(followupMapper.insert(any(CrmCollectionFollowup.class))).thenReturn(1);
        service = new CrmReceivableServiceImpl(planMapper, adjustmentMapper, paymentMapper, followupMapper,
                receivableSyncMapper, receiptSyncMapper, allocationSyncMapper, customerMapper, companyContext,
                dataScopeSupport, employeeValidator, numberService);
    }

    // ==================== 应收计划 ====================

    @Test
    void createPlanInitializesDraftFieldsAndNumber()
    {
        CrmReceivableContractRefVO contract = contract(20L, 10L);
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.countByContractInstallment(20L, 1, null)).thenReturn(0);

        CrmReceivablePlanVO vo = service.createPlan(planRequest(10L, 20L, 1, " 第一期 ", " 预付款 ",
                new BigDecimal("0.300000"), " CNY ", new BigDecimal("1000.000000"),
                LocalDate.of(2027, 1, 10), " 备注内容 ", null), 99L);

        ArgumentCaptor<CrmReceivablePlan> captor = ArgumentCaptor.forClass(CrmReceivablePlan.class);
        verify(planMapper).insert(captor.capture());
        CrmReceivablePlan saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("DRAFT", saved.getPlanStatus());
        assertEquals("CRM-RP-202612-000001", saved.getPlanNo());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(20L, saved.getContractId());
        assertEquals(1, saved.getInstallmentNo());
        assertEquals("第一期", saved.getInstallmentName());
        assertEquals("预付款", saved.getPaymentCondition());
        assertEquals(new BigDecimal("0.300000"), saved.getPlanRatio());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(new BigDecimal("1000.000000"), saved.getPlanAmount());
        assertEquals(LocalDate.of(2027, 1, 10), saved.getPlanDate());
        assertEquals("备注内容", saved.getRemarks());
        assertNull(saved.getErpReceivableId());
        assertNull(saved.getErpReceivableCode());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals(99L, saved.getUpdateBy());
        assertEquals("0", saved.getDelFlag());
        assertNotNull(saved.getCreateTime());
        assertNotNull(saved.getUpdateTime());
        verify(planMapper).countByContractInstallment(20L, 1, null);
        verify(numberService).next("CRM_RECEIVABLE_PLAN", saved.getId());
        verify(dataScopeSupport).assertAccessible(1L, 300L, 400L, "crm:receivable:adjust");
        assertEquals("CRM-RP-202612-000001", vo.planNo());
        assertEquals("客户10", vo.customerName());
        assertEquals("HT-20", vo.contractNo());
        assertEquals("合同20", vo.contractName());
        assertFalse(vo.erpSynced());
    }

    @Test
    void createPlanRejectsCrossCompanyContractAndCustomerMismatch()
    {
        CrmReceivableContractRefVO otherCompany = contract(20L, 10L);
        otherCompany.setCompanyId(2L);
        when(planMapper.selectContract(20L, 1L)).thenReturn(otherCompany);
        ServiceException crossCompany = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("合同不存在或不属于当前公司", crossCompany.getMessage());
        verify(planMapper, never()).insert(any(CrmReceivablePlan.class));
        verify(numberService, never()).next(eq("CRM_RECEIVABLE_PLAN"), anyLong());

        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(customerMapper.selectById(11L)).thenReturn(customer(11L));
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(11L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("客户与合同所属客户不一致", mismatch.getMessage());

        when(customerMapper.selectById(12L)).thenReturn(null);
        ServiceException noCustomer = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(12L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("客户不存在或不属于当前公司", noCustomer.getMessage());
        verify(planMapper, never()).insert(any(CrmReceivablePlan.class));
    }

    @Test
    void createPlanRejectsInvalidAmountRatioDateAndDuplicateInstallment()
    {
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        ServiceException zeroAmount = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        BigDecimal.ZERO, planDate, null, null), 99L));
        assertEquals("计划应收金额必须大于0", zeroAmount.getMessage());

        ServiceException badRatio = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 1, "第一期", null, new BigDecimal("1.5"), "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("计划付款比例必须大于0且不超过1", badRatio.getMessage());

        ServiceException noDate = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), null, null, null), 99L));
        assertEquals("计划应收日期不能为空", noDate.getMessage());

        ServiceException badInstallment = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 0, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("分期期次必须大于0", badInstallment.getMessage());

        when(planMapper.countByContractInstallment(20L, 1, null)).thenReturn(1);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1000"), planDate, null, null), 99L));
        assertEquals("该合同期次已存在", duplicate.getMessage());
        verify(planMapper, never()).insert(any(CrmReceivablePlan.class));
        verify(numberService, never()).next(eq("CRM_RECEIVABLE_PLAN"), anyLong());
    }

    @Test
    void updatePlanRejectsSyncedPlanAndCompletedPlan()
    {
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        CrmReceivablePlan synced = plan(100L, 10L, 20L, "ACTIVE");
        synced.setErpReceivableId("ERP-AR-1");
        when(planMapper.selectById(100L)).thenReturn(synced);
        ServiceException syncedError = assertThrows(ServiceException.class,
                () -> service.updatePlan(100L, planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, 1), 99L));
        assertEquals("应收计划已同步 ERP，不允许直接修改", syncedError.getMessage());

        CrmReceivablePlan completed = plan(101L, 10L, 20L, "COMPLETED");
        completed.setErpReceivableCode("ERP-AR-CODE");
        when(planMapper.selectById(101L)).thenReturn(completed);
        ServiceException completedError = assertThrows(ServiceException.class,
                () -> service.updatePlan(101L, planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, 1), 99L));
        assertEquals("应收计划已同步 ERP，不允许直接修改", completedError.getMessage());

        CrmReceivablePlan cancelled = plan(102L, 10L, 20L, "CANCELLED");
        when(planMapper.selectById(102L)).thenReturn(cancelled);
        ServiceException cancelledError = assertThrows(ServiceException.class,
                () -> service.updatePlan(102L, planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, 1), 99L));
        assertEquals("已完成或已取消的应收计划不允许修改", cancelledError.getMessage());
        verify(planMapper, never()).updateById(any(CrmReceivablePlan.class));
    }

    @Test
    void updatePlanRequiresVersionAndThrowsConflict()
    {
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        CrmReceivablePlan draft = plan(100L, 10L, 20L, "DRAFT");
        draft.setVersion(2);
        when(planMapper.selectById(100L)).thenReturn(draft);

        ServiceException missingVersion = assertThrows(ServiceException.class,
                () -> service.updatePlan(100L, planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missingVersion.getCode());

        ServiceException staleVersion = assertThrows(ServiceException.class,
                () -> service.updatePlan(100L, planRequest(10L, 20L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, staleVersion.getCode());
        assertEquals("应收计划已被他人修改或删除，请刷新后重试", staleVersion.getMessage());

        ServiceException ownerChanged = assertThrows(ServiceException.class,
                () -> service.updatePlan(100L, planRequest(10L, 21L, 1, "第一期", null, null, "CNY",
                        new BigDecimal("1200"), planDate, null, 2), 99L));
        assertEquals("不能修改应收计划所属合同或客户", ownerChanged.getMessage());
        verify(planMapper, never()).updateById(any(CrmReceivablePlan.class));
    }

    @Test
    void updatePlanPersistsAndChecksAffectedRows()
    {
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.countByContractInstallment(20L, 1, 100L)).thenReturn(0);
        CrmReceivablePlan draft = plan(100L, 10L, 20L, "DRAFT");
        draft.setVersion(2);
        when(planMapper.selectById(100L)).thenReturn(draft);

        CrmReceivablePlanVO vo = service.updatePlan(100L, planRequest(10L, 20L, 1, " 首期款 ", " 预付 ",
                new BigDecimal("0.500000"), " CNY ", new BigDecimal("1500.000000"),
                LocalDate.of(2027, 2, 1), " 修改备注 ", 2), 99L);
        assertEquals("首期款", draft.getInstallmentName());
        assertEquals(new BigDecimal("1500.000000"), draft.getPlanAmount());
        assertEquals(LocalDate.of(2027, 2, 1), draft.getPlanDate());
        assertEquals("DRAFT", draft.getPlanStatus());
        assertEquals(99L, draft.getUpdateBy());
        assertEquals(2, draft.getVersion());
        verify(planMapper).updateById(draft);
        assertEquals("首期款", vo.installmentName());

        when(planMapper.updateById(draft)).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.updatePlan(100L, planRequest(10L, 20L, 1, "首期款", null, null, "CNY",
                        new BigDecimal("1500"), planDate, null, 2), 99L));
        assertEquals(HttpStatus.CONFLICT, conflict.getCode());
        assertEquals("应收计划已被他人修改或删除，请刷新后重试", conflict.getMessage());
    }

    // ==================== 应收计划调整 ====================

    @Test
    void createAdjustmentLocksPlanAndSnapshotsBeforeAfterValues()
    {
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "ACTIVE");
        when(planMapper.selectForUpdate(10L, 1L)).thenReturn(plan);
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(planMapper.selectById(10L)).thenReturn(plan);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        CrmReceivableAdjustmentVO vo = service.createAdjustment(10L,
                new CrmReceivableDtos.AdjustmentCreateRequest(new BigDecimal("1200.000000"),
                        LocalDate.of(2027, 1, 31), " 合同变更调整 ", 88L), 99L);

        ArgumentCaptor<CrmReceivablePlanAdjustment> captor = ArgumentCaptor
                .forClass(CrmReceivablePlanAdjustment.class);
        verify(adjustmentMapper).insert(captor.capture());
        CrmReceivablePlanAdjustment saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getReceivablePlanId());
        assertEquals(20L, saved.getContractId());
        assertEquals(88L, saved.getContractChangeId());
        assertEquals(new BigDecimal("1000.000000"), saved.getBeforeAmount());
        assertEquals(new BigDecimal("1200.000000"), saved.getAfterAmount());
        assertEquals(planDate, saved.getBeforeDate());
        assertEquals(LocalDate.of(2027, 1, 31), saved.getAfterDate());
        assertEquals("合同变更调整", saved.getAdjustReason());
        assertEquals("PENDING_APPROVAL", saved.getAdjustStatus());
        assertEquals("CRM-RA-202612-000001", saved.getAdjustmentNo());
        assertNull(saved.getApprovedBy());
        assertNull(saved.getAppliedBy());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        verify(planMapper).selectForUpdate(10L, 1L);
        verify(dataScopeSupport).assertAccessible(1L, 300L, 400L, "crm:receivable:adjust");
        verify(numberService).next("CRM_RECEIVABLE_ADJUSTMENT", saved.getId());
        assertEquals("CRM-RA-202612-000001", vo.adjustmentNo());
        assertEquals("CRM-RP-10", vo.planNo());
        assertEquals("客户10", vo.customerName());
        assertEquals("HT-20", vo.contractNo());
    }

    @Test
    void createAdjustmentRejectsSyncedPlanUnchangedValuesAndBadInput()
    {
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));

        CrmReceivablePlan synced = plan(10L, 10L, 20L, "ACTIVE");
        synced.setErpReceivableId("ERP-AR-9");
        when(planMapper.selectForUpdate(10L, 1L)).thenReturn(synced);
        ServiceException syncedError = assertThrows(ServiceException.class,
                () -> service.createAdjustment(10L,
                        new CrmReceivableDtos.AdjustmentCreateRequest(new BigDecimal("1200"),
                                LocalDate.of(2027, 1, 31), "调整", null), 99L));
        assertEquals("应收计划已同步 ERP，不允许创建调整申请", syncedError.getMessage());

        CrmReceivablePlan plan = plan(11L, 10L, 20L, "DRAFT");
        when(planMapper.selectForUpdate(11L, 1L)).thenReturn(plan);
        ServiceException unchanged = assertThrows(ServiceException.class,
                () -> service.createAdjustment(11L,
                        new CrmReceivableDtos.AdjustmentCreateRequest(new BigDecimal("1000.000000"),
                                planDate, "调整", null), 99L));
        assertEquals("调整后金额与计划日期均未变化，无需调整", unchanged.getMessage());

        ServiceException zeroAmount = assertThrows(ServiceException.class,
                () -> service.createAdjustment(11L,
                        new CrmReceivableDtos.AdjustmentCreateRequest(BigDecimal.ZERO,
                                LocalDate.of(2027, 1, 31), "调整", null), 99L));
        assertEquals("调整后计划金额必须大于0", zeroAmount.getMessage());

        ServiceException noReason = assertThrows(ServiceException.class,
                () -> service.createAdjustment(11L,
                        new CrmReceivableDtos.AdjustmentCreateRequest(new BigDecimal("1200"),
                                LocalDate.of(2027, 1, 31), "  ", null), 99L));
        assertEquals("调整原因不能为空", noReason.getMessage());
        verify(adjustmentMapper, never()).insert(any(CrmReceivablePlanAdjustment.class));
        verify(numberService, never()).next(eq("CRM_RECEIVABLE_ADJUSTMENT"), anyLong());
    }

    @Test
    void approveAdjustmentTransitionsAndRejectsInvalidStates()
    {
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "DRAFT");
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(planMapper.selectForUpdate(10L, 1L)).thenReturn(plan);
        when(planMapper.selectById(10L)).thenReturn(plan);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        CrmReceivablePlanAdjustment pending = adjustment(50L, 10L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(50L)).thenReturn(pending);
        when(adjustmentMapper.selectForUpdate(50L, 1L)).thenReturn(pending);

        CrmReceivableAdjustmentVO approvedVo = service.approveAdjustment(50L,
                new CrmReceivableDtos.AdjustmentApproveRequest(true, 1), 99L);
        assertEquals("APPROVED", pending.getAdjustStatus());
        assertEquals(99L, pending.getApprovedBy());
        assertNotNull(pending.getApprovedAt());
        assertEquals(99L, pending.getUpdateBy());
        assertEquals("APPROVED", approvedVo.adjustStatus());
        verify(adjustmentMapper).updateById(pending);

        CrmReceivablePlanAdjustment rejected = adjustment(51L, 10L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(51L)).thenReturn(rejected);
        when(adjustmentMapper.selectForUpdate(51L, 1L)).thenReturn(rejected);
        service.approveAdjustment(51L, new CrmReceivableDtos.AdjustmentApproveRequest(false, null), 99L);
        assertEquals("REJECTED", rejected.getAdjustStatus());
        assertEquals(99L, rejected.getApprovedBy());

        CrmReceivablePlanAdjustment done = adjustment(52L, 10L, 20L, "APPROVED");
        when(adjustmentMapper.selectById(52L)).thenReturn(done);
        when(adjustmentMapper.selectForUpdate(52L, 1L)).thenReturn(done);
        assertEquals("调整单已审批，不允许重复审批", assertThrows(ServiceException.class,
                () -> service.approveAdjustment(52L, null, 99L)).getMessage());

        CrmReceivablePlanAdjustment applied = adjustment(53L, 10L, 20L, "APPLIED");
        when(adjustmentMapper.selectById(53L)).thenReturn(applied);
        when(adjustmentMapper.selectForUpdate(53L, 1L)).thenReturn(applied);
        assertEquals("调整单已应用，不允许再审批", assertThrows(ServiceException.class,
                () -> service.approveAdjustment(53L, null, 99L)).getMessage());

        CrmReceivablePlanAdjustment stale = adjustment(54L, 10L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(54L)).thenReturn(stale);
        when(adjustmentMapper.selectForUpdate(54L, 1L)).thenReturn(stale);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.approveAdjustment(54L, new CrmReceivableDtos.AdjustmentApproveRequest(true, 5), 99L));
        assertEquals(HttpStatus.CONFLICT, conflict.getCode());
        verify(adjustmentMapper, never()).updateById(stale);

        CrmReceivablePlan syncedPlan = plan(12L, 10L, 20L, "ACTIVE");
        syncedPlan.setErpReceivableCode("ERP-AR-12");
        when(planMapper.selectForUpdate(12L, 1L)).thenReturn(syncedPlan);
        CrmReceivablePlanAdjustment pendingOnSynced = adjustment(55L, 12L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(55L)).thenReturn(pendingOnSynced);
        when(adjustmentMapper.selectForUpdate(55L, 1L)).thenReturn(pendingOnSynced);
        assertEquals("应收计划已同步 ERP，不允许审批调整", assertThrows(ServiceException.class,
                () -> service.approveAdjustment(55L, null, 99L)).getMessage());
        verify(adjustmentMapper, never()).updateById(pendingOnSynced);
    }

    @Test
    void applyAdjustmentUpdatesPlanAndMarksApplied()
    {
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "DRAFT");
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(planMapper.selectForUpdate(10L, 1L)).thenReturn(plan);
        when(planMapper.selectById(10L)).thenReturn(plan);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        CrmReceivablePlanAdjustment approved = adjustment(50L, 10L, 20L, "APPROVED");
        when(adjustmentMapper.selectById(50L)).thenReturn(approved);
        when(adjustmentMapper.selectForUpdate(50L, 1L)).thenReturn(approved);

        CrmReceivableAdjustmentVO vo = service.applyAdjustment(50L, 99L);
        assertEquals(new BigDecimal("1200.000000"), plan.getPlanAmount());
        assertEquals(LocalDate.of(2027, 1, 31), plan.getPlanDate());
        assertEquals(99L, plan.getUpdateBy());
        assertNotNull(plan.getUpdateTime());
        assertEquals("APPLIED", approved.getAdjustStatus());
        assertEquals(99L, approved.getAppliedBy());
        assertNotNull(approved.getAppliedAt());
        assertEquals(99L, approved.getUpdateBy());
        verify(planMapper).updateById(plan);
        verify(adjustmentMapper).updateById(approved);
        verify(planMapper).selectForUpdate(10L, 1L);
        verify(adjustmentMapper).selectForUpdate(50L, 1L);
        assertEquals("APPLIED", vo.adjustStatus());
    }

    @Test
    void applyAdjustmentRejectsDuplicateNonApprovedSyncedAndSnapshotConflict()
    {
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "DRAFT");
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(planMapper.selectForUpdate(10L, 1L)).thenReturn(plan);

        CrmReceivablePlanAdjustment applied = adjustment(51L, 10L, 20L, "APPLIED");
        when(adjustmentMapper.selectById(51L)).thenReturn(applied);
        when(adjustmentMapper.selectForUpdate(51L, 1L)).thenReturn(applied);
        assertEquals("调整单已应用，不允许重复应用", assertThrows(ServiceException.class,
                () -> service.applyAdjustment(51L, 99L)).getMessage());

        CrmReceivablePlanAdjustment pending = adjustment(52L, 10L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(52L)).thenReturn(pending);
        when(adjustmentMapper.selectForUpdate(52L, 1L)).thenReturn(pending);
        assertEquals("仅已审批的调整单允许应用", assertThrows(ServiceException.class,
                () -> service.applyAdjustment(52L, 99L)).getMessage());

        CrmReceivablePlan syncedPlan = plan(11L, 10L, 20L, "ACTIVE");
        syncedPlan.setErpReceivableId("ERP-AR-11");
        when(planMapper.selectForUpdate(11L, 1L)).thenReturn(syncedPlan);
        CrmReceivablePlanAdjustment approvedOnSynced = adjustment(53L, 11L, 20L, "APPROVED");
        when(adjustmentMapper.selectById(53L)).thenReturn(approvedOnSynced);
        when(adjustmentMapper.selectForUpdate(53L, 1L)).thenReturn(approvedOnSynced);
        assertEquals("应收计划已同步 ERP，禁止覆盖调整", assertThrows(ServiceException.class,
                () -> service.applyAdjustment(53L, 99L)).getMessage());

        CrmReceivablePlan changedPlan = plan(12L, 10L, 20L, "ACTIVE");
        changedPlan.setPlanAmount(new BigDecimal("1100.000000"));
        when(planMapper.selectForUpdate(12L, 1L)).thenReturn(changedPlan);
        CrmReceivablePlanAdjustment approved = adjustment(54L, 12L, 20L, "APPROVED");
        when(adjustmentMapper.selectById(54L)).thenReturn(approved);
        when(adjustmentMapper.selectForUpdate(54L, 1L)).thenReturn(approved);
        ServiceException snapshotConflict = assertThrows(ServiceException.class,
                () -> service.applyAdjustment(54L, 99L));
        assertEquals(HttpStatus.CONFLICT, snapshotConflict.getCode());
        assertEquals("应收计划已发生变化，调整单不可应用，请重新发起调整", snapshotConflict.getMessage());

        verify(planMapper, never()).updateById(any(CrmReceivablePlan.class));
        verify(adjustmentMapper, never()).updateById(any(CrmReceivablePlanAdjustment.class));

        CrmReceivablePlan planForZeroRows = plan(13L, 10L, 20L, "DRAFT");
        when(planMapper.selectForUpdate(13L, 1L)).thenReturn(planForZeroRows);
        when(planMapper.updateById(planForZeroRows)).thenReturn(0);
        CrmReceivablePlanAdjustment approved13 = adjustment(55L, 13L, 20L, "APPROVED");
        when(adjustmentMapper.selectById(55L)).thenReturn(approved13);
        when(adjustmentMapper.selectForUpdate(55L, 1L)).thenReturn(approved13);
        ServiceException rowConflict = assertThrows(ServiceException.class,
                () -> service.applyAdjustment(55L, 99L));
        assertEquals(HttpStatus.CONFLICT, rowConflict.getCode());
        verify(adjustmentMapper, never()).updateById(approved13);
    }

    // ==================== 客户付款申报 ====================

    @Test
    void createPaymentGeneratesNumberAndDefaults()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "ACTIVE");
        when(planMapper.selectById(10L)).thenReturn(plan);

        CrmPaymentRecordVO vo = service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, 10L,
                LocalDate.of(2026, 12, 22), new BigDecimal("5000.000000"), " CNY ", " 付款方A ", " REF-01 ",
                " BANK_TRANSFER ", " 水单备注 "), 99L);

        ArgumentCaptor<CrmPaymentRecord> captor = ArgumentCaptor.forClass(CrmPaymentRecord.class);
        verify(paymentMapper).insert(captor.capture());
        CrmPaymentRecord saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("CRM-PY-202612-000001", saved.getPaymentNo());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(20L, saved.getContractId());
        assertEquals(10L, saved.getReceivablePlanId());
        assertEquals(LocalDate.of(2026, 12, 22), saved.getPaymentDate());
        assertEquals(new BigDecimal("5000.000000"), saved.getPaymentAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("付款方A", saved.getPayerName());
        assertEquals("REF-01", saved.getPaymentReference());
        assertEquals("BANK_TRANSFER", saved.getPaymentMethod());
        assertEquals("DRAFT", saved.getPaymentStatus());
        assertEquals("水单备注", saved.getRemarks());
        assertNull(saved.getErpReceiptId());
        assertNull(saved.getSubmittedBy());
        assertNull(saved.getSubmittedAt());
        assertNull(saved.getVerifiedBy());
        assertNull(saved.getVerifiedAt());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        verify(numberService).next("CRM_PAYMENT", saved.getId());
        assertEquals("CRM-PY-202612-000001", vo.paymentNo());
        assertEquals("客户10", vo.customerName());
        assertEquals("HT-20", vo.contractNo());
        assertEquals("CRM-RP-10", vo.planNo());
    }

    @Test
    void createPaymentRejectsInvalidAmountMethodAndCrossCompanyPlan()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));

        ServiceException zero = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, null,
                        LocalDate.of(2026, 12, 22), BigDecimal.ZERO, "CNY", null, null, null, null), 99L));
        assertEquals("付款金额必须大于0", zero.getMessage());

        ServiceException noDate = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, null,
                        null, new BigDecimal("100"), "CNY", null, null, null, null), 99L));
        assertEquals("付款日期不能为空", noDate.getMessage());

        ServiceException badMethod = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, null,
                        LocalDate.of(2026, 12, 22), new BigDecimal("100"), "CNY", null, null, "BITCOIN", null),
                        99L));
        assertEquals("付款方式不合法", badMethod.getMessage());

        CrmReceivablePlan otherCompanyPlan = plan(10L, 10L, 20L, "ACTIVE");
        otherCompanyPlan.setCompanyId(2L);
        when(planMapper.selectById(10L)).thenReturn(otherCompanyPlan);
        ServiceException crossCompany = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, 10L,
                        LocalDate.of(2026, 12, 22), new BigDecimal("100"), "CNY", null, null, null, null), 99L));
        assertEquals("应收计划不存在", crossCompany.getMessage());

        CrmReceivablePlan mismatchPlan = plan(11L, 11L, 20L, "ACTIVE");
        when(planMapper.selectById(11L)).thenReturn(mismatchPlan);
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(10L, 20L, 11L,
                        LocalDate.of(2026, 12, 22), new BigDecimal("100"), "CNY", null, null, null, null), 99L));
        assertEquals("应收计划与合同或客户不一致", mismatch.getMessage());

        CrmCustomer otherCompanyCustomer = customer(13L);
        otherCompanyCustomer.setCompanyId(2L);
        when(customerMapper.selectById(13L)).thenReturn(otherCompanyCustomer);
        ServiceException customerError = assertThrows(ServiceException.class,
                () -> service.createPayment(new CrmReceivableDtos.PaymentRecordRequest(13L, 20L, null,
                        LocalDate.of(2026, 12, 22), new BigDecimal("100"), "CNY", null, null, null, null), 99L));
        assertEquals("客户不存在或不属于当前公司", customerError.getMessage());
        verify(paymentMapper, never()).insert(any(CrmPaymentRecord.class));
        verify(numberService, never()).next(eq("CRM_PAYMENT"), anyLong());
    }

    // ==================== 应收催收跟进 ====================

    @Test
    void createCollectionFollowupGeneratesNumberAndCopiesErpReceivable()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        CrmReceivablePlan plan = plan(10L, 10L, 20L, "ACTIVE");
        plan.setErpReceivableId("ERP-AR-10");
        when(planMapper.selectById(10L)).thenReturn(plan);

        CrmCollectionFollowupVO vo = service.createCollectionFollowup(
                new CrmReceivableDtos.CollectionFollowupCreateRequest(10L, 20L, 10L, 500L, " PHONE ",
                        followupAt, " 张三 ", " 客户承诺下周付款 ", followupAt.plusDays(7), " 备注 "),
                99L);

        ArgumentCaptor<CrmCollectionFollowup> captor = ArgumentCaptor.forClass(CrmCollectionFollowup.class);
        verify(followupMapper).insert(captor.capture());
        CrmCollectionFollowup saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("CRM-CF-202612-000001", saved.getFollowupNo());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(20L, saved.getContractId());
        assertEquals(10L, saved.getReceivablePlanId());
        assertEquals("ERP-AR-10", saved.getErpReceivableId());
        assertEquals(500L, saved.getOwnerEmployeeId());
        assertEquals("PHONE", saved.getFollowupType());
        assertEquals(followupAt, saved.getFollowupAt());
        assertEquals("张三", saved.getContactPerson());
        assertEquals("客户承诺下周付款", saved.getFollowupResult());
        assertEquals(followupAt.plusDays(7), saved.getNextFollowupAt());
        assertEquals("COMPLETED", saved.getFollowupStatus());
        assertEquals("备注", saved.getRemarks());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        verify(employeeValidator).requireActiveEmployee(500L, "跟进负责人");
        verify(numberService).next("CRM_COLLECTION_FOLLOWUP", saved.getId());
        assertEquals("CRM-CF-202612-000001", vo.followupNo());
        assertEquals("客户10", vo.customerName());
        assertEquals("CRM-RP-10", vo.planNo());
        assertEquals("HT-20", vo.contractNo());
    }

    @Test
    void createCollectionFollowupValidatesOwnerTypeTimeAndResult()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));

        ServiceException nullOwner = assertThrows(ServiceException.class,
                () -> service.createCollectionFollowup(new CrmReceivableDtos.CollectionFollowupCreateRequest(10L,
                        20L, null, null, "PHONE", followupAt, null, "结果", null, null), 99L));
        assertEquals("跟进负责人不能为空", nullOwner.getMessage());
        verify(employeeValidator, never()).requireActiveEmployee(any(), any());

        ServiceException badType = assertThrows(ServiceException.class,
                () -> service.createCollectionFollowup(new CrmReceivableDtos.CollectionFollowupCreateRequest(10L,
                        20L, null, 500L, "FAX", followupAt, null, "结果", null, null), 99L));
        assertEquals("跟进方式不合法", badType.getMessage());

        ServiceException badNext = assertThrows(ServiceException.class,
                () -> service.createCollectionFollowup(new CrmReceivableDtos.CollectionFollowupCreateRequest(10L,
                        20L, null, 500L, "PHONE", followupAt, null, "结果", followupAt.minusHours(1), null), 99L));
        assertEquals("下次跟进时间不能早于本次跟进时间", badNext.getMessage());

        ServiceException blankResult = assertThrows(ServiceException.class,
                () -> service.createCollectionFollowup(new CrmReceivableDtos.CollectionFollowupCreateRequest(10L,
                        20L, null, 500L, "PHONE", followupAt, null, "  ", null, null), 99L));
        assertEquals("跟进结果不能为空", blankResult.getMessage());

        ServiceException noTime = assertThrows(ServiceException.class,
                () -> service.createCollectionFollowup(new CrmReceivableDtos.CollectionFollowupCreateRequest(10L,
                        20L, null, 500L, "PHONE", null, null, "结果", null, null), 99L));
        assertEquals("跟进时间不能为空", noTime.getMessage());
        verify(followupMapper, never()).insert(any(CrmCollectionFollowup.class));
        verify(numberService, never()).next(eq("CRM_COLLECTION_FOLLOWUP"), anyLong());
    }

    // ==================== 列表、逾期与数据范围 ====================

    @Test
    void pagePlansInjectsDataScopeAndBackfillsNames()
    {
        CrmReceivableDtos.PlanQuery query = new CrmReceivableDtos.PlanQuery();
        Page<CrmReceivablePlan> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(plan(10L, 10L, 20L, "ACTIVE")));
        when(planMapper.selectPlanPage(any(), eq(query), eq(1L))).thenReturn(result);
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));
        when(planMapper.selectContractsByIds(any(), eq(1L))).thenReturn(List.of(contract(20L, 10L)));

        var voPage = service.pagePlans(new Page<>(1, 10), query);
        verify(dataScopeSupport).applyListScope(query, "p", "crm:receivable:list");
        assertEquals(1L, voPage.getTotal());
        CrmReceivablePlanVO vo = voPage.getRecords().get(0);
        assertEquals("客户10", vo.customerName());
        assertEquals("HT-20", vo.contractNo());
        assertEquals("合同20", vo.contractName());
        assertFalse(vo.erpSynced());
    }

    @Test
    void pageAdjustmentsPaymentsAndFollowupsInjectDataScopeAndBackfillNames()
    {
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));
        when(planMapper.selectContractsByIds(any(), eq(1L))).thenReturn(List.of(contract(20L, 10L)));
        when(planMapper.selectBatchIds(any())).thenReturn(List.of(plan(10L, 10L, 20L, "DRAFT")));

        CrmReceivableDtos.AdjustmentQuery adjustmentQuery = new CrmReceivableDtos.AdjustmentQuery();
        Page<CrmReceivablePlanAdjustment> adjustmentPage = new Page<>(1, 10, 1);
        adjustmentPage.setRecords(List.of(adjustment(50L, 10L, 20L, "PENDING_APPROVAL")));
        when(adjustmentMapper.selectAdjustmentPage(any(), eq(adjustmentQuery), eq(1L))).thenReturn(adjustmentPage);
        var adjustments = service.pageAdjustments(new Page<>(1, 10), adjustmentQuery);
        verify(dataScopeSupport).applyListScope(adjustmentQuery, "a", "crm:receivable:list");
        assertEquals("CRM-RP-10", adjustments.getRecords().get(0).planNo());
        assertEquals("客户10", adjustments.getRecords().get(0).customerName());
        assertEquals("HT-20", adjustments.getRecords().get(0).contractNo());

        CrmReceivableDtos.PaymentQuery paymentQuery = new CrmReceivableDtos.PaymentQuery();
        Page<CrmPaymentRecord> paymentPage = new Page<>(1, 10, 1);
        paymentPage.setRecords(List.of(payment(60L, 10L, 20L, 10L)));
        when(paymentMapper.selectPaymentPage(any(), eq(paymentQuery), eq(1L))).thenReturn(paymentPage);
        var payments = service.pagePayments(new Page<>(1, 10), paymentQuery);
        verify(dataScopeSupport).applyListScope(paymentQuery, "pay", "crm:receivable:list");
        CrmPaymentRecordVO paymentVO = payments.getRecords().get(0);
        assertEquals("客户10", paymentVO.customerName());
        assertEquals("HT-20", paymentVO.contractNo());
        assertEquals("CRM-RP-10", paymentVO.planNo());

        CrmReceivableDtos.CollectionFollowupQuery followupQuery = new CrmReceivableDtos.CollectionFollowupQuery();
        Page<CrmCollectionFollowup> followupPage = new Page<>(1, 10, 1);
        followupPage.setRecords(List.of(followup(70L, 10L, 20L, 10L)));
        when(followupMapper.selectFollowupPage(any(), eq(followupQuery), eq(1L))).thenReturn(followupPage);
        var followups = service.pageCollectionFollowups(new Page<>(1, 10), followupQuery);
        verify(dataScopeSupport).applyListScope(followupQuery, "f", "crm:receivable:list");
        CrmCollectionFollowupVO followupVO = followups.getRecords().get(0);
        assertEquals("客户10", followupVO.customerName());
        assertEquals("HT-20", followupVO.contractNo());
        assertEquals("CRM-RP-10", followupVO.planNo());
    }

    @Test
    void pageOverduePassesTodayAndInjectsDataScope()
    {
        CrmReceivableDtos.OverdueQuery query = new CrmReceivableDtos.OverdueQuery();
        LocalDate today = LocalDate.of(2026, 12, 25);
        CrmReceivablePlan overduePlan = plan(10L, 10L, 20L, "ACTIVE");
        overduePlan.setPlanDate(LocalDate.of(2026, 12, 20));
        Page<CrmReceivablePlan> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(overduePlan));
        when(planMapper.selectOverduePage(any(), eq(query), eq(1L), eq(today))).thenReturn(result);
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));
        when(planMapper.selectContractsByIds(any(), eq(1L))).thenReturn(List.of(contract(20L, 10L)));

        var voPage = service.pageOverdue(new Page<>(1, 10), query, today);
        verify(dataScopeSupport).applyListScope(query, "p", "crm:receivable:list");
        verify(planMapper).selectOverduePage(any(), eq(query), eq(1L), eq(today));
        CrmOverdueReceivableVO vo = voPage.getRecords().get(0);
        assertEquals(5L, vo.overdueDays());
        assertEquals("客户10", vo.customerName());
        assertEquals("HT-20", vo.contractNo());
    }

    @Test
    void syncPagesAreDataScopedAndBackfilled()
    {
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));
        when(planMapper.selectContractsByIds(any(), eq(1L))).thenReturn(List.of(contract(20L, 10L)));

        CrmReceivableDtos.ReceivableSyncQuery receivableQuery = new CrmReceivableDtos.ReceivableSyncQuery();
        Page<CrmReceivableSync> receivablePage = new Page<>(1, 10, 1);
        receivablePage.setRecords(List.of(receivableSync(80L, 10L, 20L)));
        when(receivableSyncMapper.selectSyncPage(any(), eq(receivableQuery), eq(1L))).thenReturn(receivablePage);
        var receivables = service.pageReceivables(new Page<>(1, 10), receivableQuery);
        verify(dataScopeSupport).applyListScope(receivableQuery, "s", "crm:receivable:list");
        CrmReceivableSyncVO receivableVO = receivables.getRecords().get(0);
        assertEquals("客户10", receivableVO.customerName());
        assertEquals("HT-20", receivableVO.contractNo());
        assertEquals("ERP-AR-80", receivableVO.erpDocumentCode());

        CrmReceivableDtos.ReceiptSyncQuery receiptQuery = new CrmReceivableDtos.ReceiptSyncQuery();
        Page<CrmReceiptSync> receiptPage = new Page<>(1, 10, 1);
        receiptPage.setRecords(List.of(receiptSync(81L, 10L, 20L)));
        when(receiptSyncMapper.selectReceiptPage(any(), eq(receiptQuery), eq(1L))).thenReturn(receiptPage);
        var receipts = service.pageReceipts(new Page<>(1, 10), receiptQuery);
        verify(dataScopeSupport).applyListScope(receiptQuery, "s", "crm:receivable:list");
        CrmReceiptSyncVO receiptVO = receipts.getRecords().get(0);
        assertEquals("客户10", receiptVO.customerName());
        assertEquals("HT-20", receiptVO.contractNo());
        assertEquals("ERP-RC-81", receiptVO.erpDocumentCode());

        CrmReceivableDtos.ReceiptAllocationSyncQuery allocationQuery = new CrmReceivableDtos.ReceiptAllocationSyncQuery();
        Page<CrmReceiptAllocationSync> allocationPage = new Page<>(1, 10, 1);
        allocationPage.setRecords(List.of(allocationSync(82L, 10L)));
        when(allocationSyncMapper.selectAllocationPage(any(), eq(allocationQuery), eq(1L)))
                .thenReturn(allocationPage);
        var allocations = service.pageAllocations(new Page<>(1, 10), allocationQuery);
        verify(dataScopeSupport).applyListScope(allocationQuery, "s", "crm:receivable:list");
        CrmReceiptAllocationSyncVO allocationVO = allocations.getRecords().get(0);
        assertEquals("客户10", allocationVO.customerName());
        assertEquals("ERP-RC-82", allocationVO.erpReceiptId());
        assertEquals("ERP-AR-82", allocationVO.erpReceivableId());
    }

    // ==================== 单条访问越权/公司隔离 ====================

    @Test
    void singleRecordAccessChecksCompanyIsolationAndDataScope()
    {
        CrmReceivablePlan plan = plan(100L, 10L, 20L, "ACTIVE");
        when(planMapper.selectById(100L)).thenReturn(plan);
        when(planMapper.selectContract(20L, 1L)).thenReturn(contract(20L, 10L));
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        CrmReceivablePlanVO planVO = service.getPlan(100L);
        assertEquals("CRM-RP-100", planVO.planNo());
        verify(dataScopeSupport).assertAccessible(1L, 300L, 400L, "crm:receivable:list");

        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN)).when(dataScopeSupport)
                .assertAccessible(eq(1L), any(), any(), eq("crm:receivable:list"));
        ServiceException forbidden = assertThrows(ServiceException.class, () -> service.getPlan(100L));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getCode());

        CrmReceivablePlan otherCompanyPlan = plan(101L, 10L, 20L, "ACTIVE");
        otherCompanyPlan.setCompanyId(2L);
        when(planMapper.selectById(101L)).thenReturn(otherCompanyPlan);
        assertEquals("应收计划不存在", assertThrows(ServiceException.class, () -> service.getPlan(101L)).getMessage());

        CrmReceivablePlanAdjustment adjustment = adjustment(50L, 10L, 20L, "PENDING_APPROVAL");
        when(adjustmentMapper.selectById(50L)).thenReturn(adjustment);
        ServiceException adjustmentForbidden = assertThrows(ServiceException.class,
                () -> service.getAdjustment(50L));
        assertEquals(HttpStatus.FORBIDDEN, adjustmentForbidden.getCode());

        CrmReceivablePlanAdjustment otherCompanyAdjustment = adjustment(51L, 10L, 20L, "PENDING_APPROVAL");
        otherCompanyAdjustment.setCompanyId(2L);
        when(adjustmentMapper.selectById(51L)).thenReturn(otherCompanyAdjustment);
        assertEquals("应收计划调整单不存在",
                assertThrows(ServiceException.class, () -> service.getAdjustment(51L)).getMessage());
    }

    // ==================== 测试数据构造 ====================

    private static CrmCustomer customer(Long id)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(1L);
        customer.setCustomerName("客户" + id);
        customer.setDeptId(100L);
        customer.setOwnerEmployeeId(200L);
        return customer;
    }

    private static CrmReceivableContractRefVO contract(Long id, Long customerId)
    {
        CrmReceivableContractRefVO contract = new CrmReceivableContractRefVO();
        contract.setId(id);
        contract.setCompanyId(1L);
        contract.setContractNo("HT-" + id);
        contract.setContractName("合同" + id);
        contract.setCustomerId(customerId);
        contract.setDeptId(300L);
        contract.setOwnerEmployeeId(400L);
        contract.setCurrencyCode("CNY");
        contract.setContractStatus("ACTIVE");
        contract.setCurrentAmount(new BigDecimal("10000.000000"));
        return contract;
    }

    private static CrmReceivablePlan plan(Long id, Long customerId, Long contractId, String status)
    {
        CrmReceivablePlan plan = new CrmReceivablePlan();
        plan.setId(id);
        plan.setCompanyId(1L);
        plan.setPlanNo("CRM-RP-" + id);
        plan.setCustomerId(customerId);
        plan.setContractId(contractId);
        plan.setInstallmentNo(1);
        plan.setInstallmentName("第一期");
        plan.setPaymentCondition("预付款");
        plan.setPlanRatio(new BigDecimal("0.300000"));
        plan.setCurrencyCode("CNY");
        plan.setPlanAmount(new BigDecimal("1000.000000"));
        plan.setPlanDate(LocalDate.of(2026, 12, 31));
        plan.setPlanStatus(status);
        plan.setVersion(1);
        plan.setDelFlag("0");
        return plan;
    }

    private static CrmReceivablePlanAdjustment adjustment(Long id, Long planId, Long contractId, String status)
    {
        CrmReceivablePlanAdjustment adjustment = new CrmReceivablePlanAdjustment();
        adjustment.setId(id);
        adjustment.setCompanyId(1L);
        adjustment.setAdjustmentNo("CRM-RA-" + id);
        adjustment.setReceivablePlanId(planId);
        adjustment.setContractId(contractId);
        adjustment.setBeforeAmount(new BigDecimal("1000.000000"));
        adjustment.setAfterAmount(new BigDecimal("1200.000000"));
        adjustment.setBeforeDate(LocalDate.of(2026, 12, 31));
        adjustment.setAfterDate(LocalDate.of(2027, 1, 31));
        adjustment.setAdjustReason("合同变更调整");
        adjustment.setAdjustStatus(status);
        adjustment.setVersion(1);
        adjustment.setDelFlag("0");
        return adjustment;
    }

    private static CrmPaymentRecord payment(Long id, Long customerId, Long contractId, Long planId)
    {
        CrmPaymentRecord record = new CrmPaymentRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setPaymentNo("CRM-PY-" + id);
        record.setCustomerId(customerId);
        record.setContractId(contractId);
        record.setReceivablePlanId(planId);
        record.setPaymentDate(LocalDate.of(2026, 12, 22));
        record.setPaymentAmount(new BigDecimal("5000.000000"));
        record.setCurrencyCode("CNY");
        record.setPaymentStatus("DRAFT");
        record.setVersion(1);
        record.setDelFlag("0");
        return record;
    }

    private static CrmCollectionFollowup followup(Long id, Long customerId, Long contractId, Long planId)
    {
        CrmCollectionFollowup followup = new CrmCollectionFollowup();
        followup.setId(id);
        followup.setCompanyId(1L);
        followup.setFollowupNo("CRM-CF-" + id);
        followup.setCustomerId(customerId);
        followup.setContractId(contractId);
        followup.setReceivablePlanId(planId);
        followup.setOwnerEmployeeId(500L);
        followup.setFollowupType("PHONE");
        followup.setFollowupAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        followup.setFollowupResult("客户承诺付款");
        followup.setFollowupStatus("COMPLETED");
        followup.setVersion(1);
        followup.setDelFlag("0");
        return followup;
    }

    private static CrmReceivableSync receivableSync(Long id, Long customerId, Long contractId)
    {
        CrmReceivableSync sync = new CrmReceivableSync();
        sync.setId(id);
        sync.setCompanyId(1L);
        sync.setSourceSystem("ERP");
        sync.setSourceCompanyId(11L);
        sync.setErpDocumentId("ERP-AR-ID-" + id);
        sync.setErpDocumentCode("ERP-AR-" + id);
        sync.setCustomerId(customerId);
        sync.setContractId(contractId);
        sync.setCurrencyCode("CNY");
        sync.setReceivableAmount(new BigDecimal("1000.000000"));
        sync.setWrittenOffAmount(new BigDecimal("200.000000"));
        sync.setOutstandingAmount(new BigDecimal("800.000000"));
        sync.setSyncStatus("SUCCESS");
        sync.setVersion(1);
        sync.setDelFlag("0");
        return sync;
    }

    private static CrmReceiptSync receiptSync(Long id, Long customerId, Long contractId)
    {
        CrmReceiptSync sync = new CrmReceiptSync();
        sync.setId(id);
        sync.setCompanyId(1L);
        sync.setSourceSystem("ERP");
        sync.setSourceCompanyId(11L);
        sync.setErpDocumentId("ERP-RC-ID-" + id);
        sync.setErpDocumentCode("ERP-RC-" + id);
        sync.setCustomerId(customerId);
        sync.setContractId(contractId);
        sync.setCurrencyCode("CNY");
        sync.setReceiptDate(LocalDate.of(2026, 12, 22));
        sync.setReceiptAmount(new BigDecimal("800.000000"));
        sync.setAllocatedAmount(new BigDecimal("800.000000"));
        sync.setUnallocatedAmount(BigDecimal.ZERO);
        sync.setSyncStatus("SUCCESS");
        sync.setVersion(1);
        sync.setDelFlag("0");
        return sync;
    }

    private static CrmReceiptAllocationSync allocationSync(Long id, Long customerId)
    {
        CrmReceiptAllocationSync sync = new CrmReceiptAllocationSync();
        sync.setId(id);
        sync.setCompanyId(1L);
        sync.setSourceSystem("ERP");
        sync.setSourceCompanyId(11L);
        sync.setErpDocumentId("ERP-AL-ID-" + id);
        sync.setErpReceiptId("ERP-RC-" + id);
        sync.setErpReceivableId("ERP-AR-" + id);
        sync.setCustomerId(customerId);
        sync.setCurrencyCode("CNY");
        sync.setAllocatedAmount(new BigDecimal("800.000000"));
        sync.setAllocationDate(LocalDate.of(2026, 12, 23));
        sync.setSyncStatus("SUCCESS");
        sync.setVersion(1);
        sync.setDelFlag("0");
        return sync;
    }

    private static CrmReceivableDtos.PlanSaveRequest planRequest(Long customerId, Long contractId,
            Integer installmentNo, String installmentName, String paymentCondition, BigDecimal planRatio,
            String currencyCode, BigDecimal planAmount, LocalDate planDate, String remarks, Integer version)
    {
        return new CrmReceivableDtos.PlanSaveRequest(customerId, contractId, null, installmentNo, installmentName,
                paymentCondition, planRatio, currencyCode, planAmount, planDate, remarks, version);
    }
}
