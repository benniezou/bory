package com.bory.crm.invoice.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.domain.CrmInvoiceApplicationItem;
import com.bory.crm.invoice.domain.CrmInvoiceApproval;
import com.bory.crm.invoice.domain.CrmInvoiceRelationSync;
import com.bory.crm.invoice.domain.CrmInvoiceSync;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;
import com.bory.crm.invoice.mapper.CrmInvoiceApplicationItemMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceApplicationMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceApprovalMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceRelationSyncMapper;
import com.bory.crm.invoice.mapper.CrmInvoiceSyncMapper;
import com.bory.crm.invoice.support.CrmInvoiceAccessScope;
import com.bory.crm.invoice.support.CrmInvoiceContractRef;
import com.bory.crm.invoice.support.CrmInvoiceCustomerRef;
import com.bory.crm.invoice.vo.CrmInvoiceApplicationItemVO;
import com.bory.crm.invoice.vo.CrmInvoiceApplicationVO;
import com.bory.crm.invoice.vo.CrmInvoiceRelationSyncVO;
import com.bory.crm.invoice.vo.CrmInvoiceSyncVO;

class CrmInvoiceServiceImplTest
{
    private CrmInvoiceApplicationMapper applicationMapper;
    private CrmInvoiceApplicationItemMapper itemMapper;
    private CrmInvoiceApprovalMapper approvalMapper;
    private CrmInvoiceSyncMapper syncMapper;
    private CrmInvoiceRelationSyncMapper relationSyncMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmInvoiceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        applicationMapper = mock(CrmInvoiceApplicationMapper.class);
        itemMapper = mock(CrmInvoiceApplicationItemMapper.class);
        approvalMapper = mock(CrmInvoiceApprovalMapper.class);
        syncMapper = mock(CrmInvoiceSyncMapper.class);
        relationSyncMapper = mock(CrmInvoiceRelationSyncMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq("CRM_INVOICE_APPLICATION"), anyLong())).thenReturn("CRM-IA-202612-000001");
        when(applicationMapper.insert(any(CrmInvoiceApplication.class))).thenReturn(1);
        when(applicationMapper.updateById(any(CrmInvoiceApplication.class))).thenReturn(1);
        when(itemMapper.insert(any(CrmInvoiceApplicationItem.class))).thenReturn(1);
        when(approvalMapper.insert(any(CrmInvoiceApproval.class))).thenReturn(1);
        when(itemMapper.selectList(any())).thenReturn(List.of());
        when(approvalMapper.selectList(any())).thenReturn(List.of());
        service = new CrmInvoiceServiceImpl(applicationMapper, itemMapper, approvalMapper, syncMapper,
                relationSyncMapper, companyContext, dataScopeSupport, employeeValidator, numberService);
    }

    @Test
    void createApplicationRecalculatesAmountsGeneratesNumberAndDefaults()
    {
        when(applicationMapper.selectCustomerRef(10L, 1L)).thenReturn(customerRef(10L, 1L));
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(contractRef(20L, 1L, 10L, 500L));
        AtomicReference<CrmInvoiceApplication> inserted = new AtomicReference<>();
        when(applicationMapper.insert(any(CrmInvoiceApplication.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        List<CrmInvoiceDtos.ItemInput> itemInputs = List.of(
                new CrmInvoiceDtos.ItemInput(11L, " P001 ", " 商品A ", " 规格A ", " PCS ", new BigDecimal("2"),
                        new BigDecimal("113"), new BigDecimal("0.13"), " CAT01 ", " 明细备注 "),
                new CrmInvoiceDtos.ItemInput(null, null, "商品B", null, null, new BigDecimal("1"),
                        new BigDecimal("50"), new BigDecimal("0"), null, null));
        CrmInvoiceDtos.SaveRequest request = new CrmInvoiceDtos.SaveRequest(10L, 20L, null, null, null, null,
                null, null, null, null, " VAT_SPECIAL ", " COMPANY ", " CNY ", null, " 开票原因 ", " 备注 ",
                itemInputs, null);

        CrmInvoiceApplicationVO vo = service.createApplication(request, 99L);

        CrmInvoiceApplication saved = inserted.get();
        assertNotNull(saved.getId());
        assertEquals("CRM-IA-202612-000001", saved.getApplicationNo());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(20L, saved.getContractId());
        assertEquals("NORMAL", saved.getApplicationType());
        assertNull(saved.getOriginalInvoiceId());
        assertEquals("客户10", saved.getCustomerNameSnapshot());
        assertEquals("91310000", saved.getTaxpayerNoSnapshot());
        assertNull(saved.getInvoiceAddressSnapshot());
        assertNull(saved.getInvoicePhoneSnapshot());
        assertNull(saved.getBankNameSnapshot());
        assertNull(saved.getBankAccountSnapshot());
        assertEquals("VAT_SPECIAL", saved.getInvoiceType());
        assertEquals("COMPANY", saved.getInvoiceTitleType());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(1, saved.getTaxIncluded());
        assertEquals(new BigDecimal("250.000000"), saved.getUntaxedAmount());
        assertEquals(new BigDecimal("26.000000"), saved.getTaxAmount());
        assertEquals(new BigDecimal("276.000000"), saved.getTotalAmount());
        assertEquals("开票原因", saved.getApplicationReason());
        assertEquals("DRAFT", saved.getApplicationStatus());
        assertNull(saved.getSubmittedAt());
        assertNull(saved.getErpSubmittedAt());
        assertEquals("备注", saved.getRemarks());
        assertEquals("0", saved.getDelFlag());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals(99L, saved.getUpdateBy());
        assertNotNull(saved.getCreateTime());
        assertNotNull(saved.getUpdateTime());
        verify(numberService).next("CRM_INVOICE_APPLICATION", saved.getId());
        verify(employeeValidator).requireActiveEmployee(500L, "合同负责人");
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:list");

        ArgumentCaptor<CrmInvoiceApplicationItem> itemCaptor =
                ArgumentCaptor.forClass(CrmInvoiceApplicationItem.class);
        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        List<CrmInvoiceApplicationItem> savedItems = itemCaptor.getAllValues();
        CrmInvoiceApplicationItem first = savedItems.get(0);
        assertNotNull(first.getId());
        assertEquals(1L, first.getCompanyId());
        assertEquals(saved.getId(), first.getApplicationId());
        assertEquals(1, first.getLineNo());
        assertEquals(11L, first.getProductId());
        assertEquals("P001", first.getProductCode());
        assertEquals("商品A", first.getProductName());
        assertEquals("规格A", first.getSpecification());
        assertEquals("PCS", first.getUnitCode());
        assertEquals(new BigDecimal("2.000000"), first.getQuantity());
        assertEquals(new BigDecimal("113.000000"), first.getUnitPrice());
        assertEquals(new BigDecimal("0.130000"), first.getTaxRate());
        assertEquals(new BigDecimal("200.000000"), first.getUntaxedAmount());
        assertEquals(new BigDecimal("26.000000"), first.getTaxAmount());
        assertEquals(new BigDecimal("226.000000"), first.getTotalAmount());
        assertEquals("CAT01", first.getInvoiceItemCategory());
        assertEquals("明细备注", first.getRemarks());
        assertEquals("0", first.getDelFlag());
        assertEquals(99L, first.getCreateBy());
        assertEquals(99L, first.getUpdateBy());
        CrmInvoiceApplicationItem second = savedItems.get(1);
        assertEquals(2, second.getLineNo());
        assertEquals(new BigDecimal("50.000000"), second.getUntaxedAmount());
        assertEquals(new BigDecimal("0.000000"), second.getTaxAmount());
        assertEquals(new BigDecimal("50.000000"), second.getTotalAmount());

        assertEquals("CRM-IA-202612-000001", vo.applicationNo());
        assertEquals("DRAFT", vo.applicationStatus());
        assertEquals(new BigDecimal("276.000000"), vo.totalAmount());
        assertEquals(2, vo.items().size());
    }

    @Test
    void createApplicationRejectsCrossCompanyContractAndMissingOwner()
    {
        when(applicationMapper.selectCustomerRef(10L, 1L)).thenReturn(customerRef(10L, 1L));
        CrmInvoiceDtos.SaveRequest request = saveRequest(10L, 20L, null,
                List.of(itemInput("商品A", "1", "100", "0.13")), null);

        ServiceException missingContract = assertThrows(ServiceException.class,
                () -> service.createApplication(request, 99L));
        assertEquals("合同不存在或不属于当前公司", missingContract.getMessage());

        CrmInvoiceContractRef foreignContract = contractRef(20L, 2L, 10L, 500L);
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(foreignContract);
        ServiceException foreignError = assertThrows(ServiceException.class,
                () -> service.createApplication(request, 99L));
        assertEquals("合同不存在或不属于当前公司", foreignError.getMessage());

        CrmInvoiceContractRef mismatchContract = contractRef(20L, 1L, 11L, 500L);
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(mismatchContract);
        ServiceException mismatchError = assertThrows(ServiceException.class,
                () -> service.createApplication(request, 99L));
        assertEquals("合同与客户不一致", mismatchError.getMessage());

        CrmInvoiceContractRef noOwnerContract = contractRef(20L, 1L, 10L, null);
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(noOwnerContract);
        ServiceException ownerError = assertThrows(ServiceException.class,
                () -> service.createApplication(request, 99L));
        assertEquals("合同负责人不能为空", ownerError.getMessage());

        verify(numberService, never()).next(eq("CRM_INVOICE_APPLICATION"), anyLong());
        verify(applicationMapper, never()).insert(any(CrmInvoiceApplication.class));
        verify(itemMapper, never()).insert(any(CrmInvoiceApplicationItem.class));
    }

    @Test
    void updateApplicationRejectsMissingVersionStaleVersionAndNonDraft()
    {
        CrmInvoiceApplication draft = application(100L, "DRAFT", 1);
        when(applicationMapper.selectById(100L)).thenReturn(draft);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.updateApplication(100L, saveRequest(10L, 20L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertEquals("请求缺少开票申请的版本号，请刷新页面后重试", missing.getMessage());

        CrmInvoiceApplication submitted = application(101L, "SUBMITTED", 1);
        when(applicationMapper.selectById(101L)).thenReturn(submitted);
        ServiceException nonDraft = assertThrows(ServiceException.class,
                () -> service.updateApplication(101L, saveRequest(10L, 20L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), 1), 99L));
        assertEquals("仅草稿状态的开票申请可以修改", nonDraft.getMessage());

        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
        verify(itemMapper, never()).deleteByApplication(anyLong(), anyLong());
    }

    @Test
    void updateApplicationRejectsVersionMismatchAndZeroUpdatedRowsWithConflict()
    {
        CrmInvoiceApplication draft = application(102L, "DRAFT", 2);
        when(applicationMapper.selectById(102L)).thenReturn(draft);
        when(applicationMapper.selectCustomerRef(10L, 1L)).thenReturn(customerRef(10L, 1L));
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(contractRef(20L, 1L, 10L, 500L));

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.updateApplication(102L, saveRequest(10L, 20L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());
        assertEquals("开票申请已被他人修改或删除，请刷新后重试", stale.getMessage());

        when(applicationMapper.updateById(any(CrmInvoiceApplication.class))).thenReturn(0);
        ServiceException zeroRows = assertThrows(ServiceException.class,
                () -> service.updateApplication(102L, saveRequest(10L, 20L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), 2), 99L));
        assertEquals(HttpStatus.CONFLICT, zeroRows.getCode());
        assertEquals("开票申请已被他人修改或删除，请刷新后重试", zeroRows.getMessage());

        verify(applicationMapper, times(1)).updateById(draft);
        verify(itemMapper, never()).deleteByApplication(anyLong(), anyLong());
    }

    @Test
    void updateApplicationRejectsCustomerOrContractChange()
    {
        CrmInvoiceApplication draft = application(103L, "DRAFT", 1);
        when(applicationMapper.selectById(103L)).thenReturn(draft);

        ServiceException customerChanged = assertThrows(ServiceException.class,
                () -> service.updateApplication(103L, saveRequest(11L, 20L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), 1), 99L));
        assertEquals("不允许修改开票申请所属客户", customerChanged.getMessage());

        ServiceException contractChanged = assertThrows(ServiceException.class,
                () -> service.updateApplication(103L, saveRequest(10L, 21L, null,
                        List.of(itemInput("商品A", "1", "100", "0.13")), 1), 99L));
        assertEquals("不允许修改开票申请所属合同", contractChanged.getMessage());
        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
    }

    @Test
    void updateApplicationRecalculatesAmountsAndReplacesItems()
    {
        CrmInvoiceApplication draft = application(104L, "DRAFT", 1);
        when(applicationMapper.selectById(104L)).thenReturn(draft);
        when(applicationMapper.selectAccessScope(104L, 1L)).thenReturn(scope(100L, 500L));
        when(applicationMapper.selectCustomerRef(10L, 1L)).thenReturn(customerRef(10L, 1L));
        when(applicationMapper.selectContractRef(20L, 1L)).thenReturn(contractRef(20L, 1L, 10L, 500L));
        CrmInvoiceDtos.SaveRequest request = new CrmInvoiceDtos.SaveRequest(10L, 20L, " OTHER ", null,
                " 新客户快照 ", " 新税号 ", " 地址 ", " 电话 ", " 银行 ", " 账号 ", " VAT_NORMAL ", " PERSON ",
                " USD ", 0, " 更新原因 ", " 更新备注 ",
                List.of(itemInput("商品A", "3", "100", "0.13"), itemInput("商品B", "1", "50", "0")), 1);

        CrmInvoiceApplicationVO vo = service.updateApplication(104L, request, 99L);

        assertEquals(10L, draft.getCustomerId());
        assertEquals(20L, draft.getContractId());
        assertEquals("OTHER", draft.getApplicationType());
        assertEquals("新客户快照", draft.getCustomerNameSnapshot());
        assertEquals("新税号", draft.getTaxpayerNoSnapshot());
        assertEquals("地址", draft.getInvoiceAddressSnapshot());
        assertEquals("电话", draft.getInvoicePhoneSnapshot());
        assertEquals("银行", draft.getBankNameSnapshot());
        assertEquals("账号", draft.getBankAccountSnapshot());
        assertEquals("VAT_NORMAL", draft.getInvoiceType());
        assertEquals("PERSON", draft.getInvoiceTitleType());
        assertEquals("USD", draft.getCurrencyCode());
        assertEquals(0, draft.getTaxIncluded());
        assertEquals(new BigDecimal("350.000000"), draft.getUntaxedAmount());
        assertEquals(new BigDecimal("39.000000"), draft.getTaxAmount());
        assertEquals(new BigDecimal("389.000000"), draft.getTotalAmount());
        assertEquals("更新原因", draft.getApplicationReason());
        assertEquals("更新备注", draft.getRemarks());
        assertEquals("DRAFT", draft.getApplicationStatus());
        assertEquals(99L, draft.getUpdateBy());
        assertNotNull(draft.getUpdateTime());
        assertEquals(2, draft.getVersion());

        verify(applicationMapper).updateById(draft);
        verify(itemMapper).deleteByApplication(104L, 1L);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:list");
        verify(employeeValidator).requireActiveEmployee(500L, "合同负责人");
        ArgumentCaptor<CrmInvoiceApplicationItem> itemCaptor =
                ArgumentCaptor.forClass(CrmInvoiceApplicationItem.class);
        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        List<CrmInvoiceApplicationItem> newItems = itemCaptor.getAllValues();
        CrmInvoiceApplicationItem first = newItems.get(0);
        assertEquals(1, first.getLineNo());
        assertEquals(104L, first.getApplicationId());
        assertEquals(1L, first.getCompanyId());
        assertEquals(new BigDecimal("300.000000"), first.getUntaxedAmount());
        assertEquals(new BigDecimal("39.000000"), first.getTaxAmount());
        assertEquals(new BigDecimal("339.000000"), first.getTotalAmount());
        assertEquals(99L, first.getCreateBy());
        assertEquals("0", first.getDelFlag());
        CrmInvoiceApplicationItem second = newItems.get(1);
        assertEquals(2, second.getLineNo());
        assertEquals(new BigDecimal("50.000000"), second.getUntaxedAmount());
        assertEquals(new BigDecimal("0.000000"), second.getTaxAmount());
        assertEquals(new BigDecimal("50.000000"), second.getTotalAmount());

        assertEquals("OTHER", vo.applicationType());
        assertEquals(new BigDecimal("389.000000"), vo.totalAmount());
        assertEquals(2, vo.items().size());
        assertEquals("DRAFT", vo.applicationStatus());
    }

    @Test
    void submitApplicationLocksRowTransitionsStateAndWritesApprovalRecord()
    {
        CrmInvoiceApplication existing = application(200L, "DRAFT", 1);
        when(applicationMapper.selectForUpdate(200L, 1L)).thenReturn(existing);
        when(applicationMapper.selectAccessScope(200L, 1L)).thenReturn(scope(100L, 500L));
        when(approvalMapper.selectMaxApprovalRound(200L, 1L)).thenReturn(0);

        CrmInvoiceApplicationVO vo = service.submitApplication(200L, new CrmInvoiceDtos.SubmitRequest(1), 99L);

        assertEquals("SUBMITTED", existing.getApplicationStatus());
        assertNotNull(existing.getSubmittedAt());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals(2, existing.getVersion());
        verify(applicationMapper).selectForUpdate(200L, 1L);
        verify(applicationMapper).updateById(existing);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:list");

        ArgumentCaptor<CrmInvoiceApproval> approvalCaptor = ArgumentCaptor.forClass(CrmInvoiceApproval.class);
        verify(approvalMapper).insert(approvalCaptor.capture());
        CrmInvoiceApproval approval = approvalCaptor.getValue();
        assertNotNull(approval.getId());
        assertEquals(1L, approval.getCompanyId());
        assertEquals(200L, approval.getApplicationId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(1, approval.getApprovalLevel());
        assertEquals("SUBMIT", approval.getApprovalAction());
        assertNull(approval.getApproverEmployeeId());
        assertNull(approval.getApprovalComment());
        assertNotNull(approval.getApprovalAt());
        assertEquals(99L, approval.getCreateBy());
        assertEquals(99L, approval.getUpdateBy());
        assertEquals("0", approval.getDelFlag());

        assertEquals("SUBMITTED", vo.applicationStatus());
        assertEquals(existing.getSubmittedAt(), vo.submittedAt());
    }

    @Test
    void submitApplicationRejectsDuplicateAndInvalidStates()
    {
        CrmInvoiceApplication submitted = application(201L, "SUBMITTED", 1);
        when(applicationMapper.selectForUpdate(201L, 1L)).thenReturn(submitted);
        assertEquals("开票申请已提交，请勿重复提交", assertThrows(ServiceException.class,
                () -> service.submitApplication(201L, new CrmInvoiceDtos.SubmitRequest(1), 99L)).getMessage());

        CrmInvoiceApplication approved = application(202L, "APPROVED", 1);
        when(applicationMapper.selectForUpdate(202L, 1L)).thenReturn(approved);
        assertEquals("开票申请已审批通过，不能重复提交", assertThrows(ServiceException.class,
                () -> service.submitApplication(202L, new CrmInvoiceDtos.SubmitRequest(1), 99L)).getMessage());

        CrmInvoiceApplication rejected = application(203L, "REJECTED", 1);
        when(applicationMapper.selectForUpdate(203L, 1L)).thenReturn(rejected);
        assertEquals("已驳回的开票申请不允许提交", assertThrows(ServiceException.class,
                () -> service.submitApplication(203L, new CrmInvoiceDtos.SubmitRequest(1), 99L)).getMessage());

        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
        verify(approvalMapper, never()).insert(any(CrmInvoiceApproval.class));
    }

    @Test
    void submitApplicationRejectsStaleVersionWithConflict()
    {
        CrmInvoiceApplication existing = application(204L, "DRAFT", 2);
        when(applicationMapper.selectForUpdate(204L, 1L)).thenReturn(existing);
        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.submitApplication(204L, new CrmInvoiceDtos.SubmitRequest(1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());
        assertEquals("开票申请已被他人修改或删除，请刷新后重试", stale.getMessage());
        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
        verify(approvalMapper, never()).insert(any(CrmInvoiceApproval.class));
    }

    @Test
    void approveApplicationLocksRowTransitionsStateAndWritesApprovalRecord()
    {
        CrmInvoiceApplication existing = application(300L, "SUBMITTED", 2);
        when(applicationMapper.selectForUpdate(300L, 1L)).thenReturn(existing);
        when(applicationMapper.selectAccessScope(300L, 1L)).thenReturn(scope(100L, 500L));
        when(approvalMapper.selectMaxApprovalRound(300L, 1L)).thenReturn(1);

        CrmInvoiceApplicationVO vo = service.approveApplication(300L,
                new CrmInvoiceDtos.ApproveRequest(" 同意开票 ", 700L, 2), 99L);

        assertEquals("APPROVED", existing.getApplicationStatus());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals(3, existing.getVersion());
        verify(applicationMapper).selectForUpdate(300L, 1L);
        verify(applicationMapper).updateById(existing);
        verify(employeeValidator).requireActiveEmployee(700L, "审批人");
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:approve");

        ArgumentCaptor<CrmInvoiceApproval> approvalCaptor = ArgumentCaptor.forClass(CrmInvoiceApproval.class);
        verify(approvalMapper).insert(approvalCaptor.capture());
        CrmInvoiceApproval approval = approvalCaptor.getValue();
        assertNotNull(approval.getId());
        assertEquals(1L, approval.getCompanyId());
        assertEquals(300L, approval.getApplicationId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(1, approval.getApprovalLevel());
        assertEquals("APPROVE", approval.getApprovalAction());
        assertEquals(700L, approval.getApproverEmployeeId());
        assertEquals("同意开票", approval.getApprovalComment());
        assertNotNull(approval.getApprovalAt());
        assertEquals(99L, approval.getCreateBy());
        assertEquals("0", approval.getDelFlag());
        assertEquals("APPROVED", vo.applicationStatus());
    }

    @Test
    void approveApplicationRejectsDuplicateInvalidStatesAndOptimisticConflicts()
    {
        CrmInvoiceApplication approved = application(301L, "APPROVED", 1);
        when(applicationMapper.selectForUpdate(301L, 1L)).thenReturn(approved);
        assertEquals("开票申请已审批通过，请勿重复审批", assertThrows(ServiceException.class,
                () -> service.approveApplication(301L, new CrmInvoiceDtos.ApproveRequest(null, null, 1), 99L))
                .getMessage());

        CrmInvoiceApplication rejected = application(302L, "REJECTED", 1);
        when(applicationMapper.selectForUpdate(302L, 1L)).thenReturn(rejected);
        assertEquals("开票申请已驳回，不能再次审批", assertThrows(ServiceException.class,
                () -> service.approveApplication(302L, new CrmInvoiceDtos.ApproveRequest(null, null, 1), 99L))
                .getMessage());

        CrmInvoiceApplication draft = application(303L, "DRAFT", 1);
        when(applicationMapper.selectForUpdate(303L, 1L)).thenReturn(draft);
        assertEquals("草稿状态的开票申请不能审批，请先提交", assertThrows(ServiceException.class,
                () -> service.approveApplication(303L, new CrmInvoiceDtos.ApproveRequest(null, null, 1), 99L))
                .getMessage());

        CrmInvoiceApplication submitted = application(304L, "SUBMITTED", 2);
        when(applicationMapper.selectForUpdate(304L, 1L)).thenReturn(submitted);
        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.approveApplication(304L, new CrmInvoiceDtos.ApproveRequest(null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());
        assertEquals("开票申请已被他人修改或删除，请刷新后重试", stale.getMessage());

        when(applicationMapper.updateById(any(CrmInvoiceApplication.class))).thenReturn(0);
        ServiceException zeroRows = assertThrows(ServiceException.class,
                () -> service.approveApplication(304L, new CrmInvoiceDtos.ApproveRequest(null, null, 2), 99L));
        assertEquals(HttpStatus.CONFLICT, zeroRows.getCode());
        verify(applicationMapper, times(1)).updateById(submitted);
        verify(approvalMapper, never()).insert(any(CrmInvoiceApproval.class));
    }

    @Test
    void rejectApplicationLocksRowTransitionsStateAndRequiresReason()
    {
        CrmInvoiceApplication existing = application(400L, "SUBMITTED", 3);
        when(applicationMapper.selectForUpdate(400L, 1L)).thenReturn(existing);
        when(applicationMapper.selectAccessScope(400L, 1L)).thenReturn(scope(100L, 500L));
        when(approvalMapper.selectMaxApprovalRound(400L, 1L)).thenReturn(1);

        CrmInvoiceApplicationVO vo = service.rejectApplication(400L,
                new CrmInvoiceDtos.RejectRequest(" 金额有误 ", 701L, 3), 99L);

        assertEquals("REJECTED", existing.getApplicationStatus());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals(4, existing.getVersion());
        verify(applicationMapper).selectForUpdate(400L, 1L);
        verify(applicationMapper).updateById(existing);
        verify(employeeValidator).requireActiveEmployee(701L, "审批人");
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:approve");

        ArgumentCaptor<CrmInvoiceApproval> approvalCaptor = ArgumentCaptor.forClass(CrmInvoiceApproval.class);
        verify(approvalMapper).insert(approvalCaptor.capture());
        CrmInvoiceApproval approval = approvalCaptor.getValue();
        assertEquals(1L, approval.getCompanyId());
        assertEquals(400L, approval.getApplicationId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(1, approval.getApprovalLevel());
        assertEquals("REJECT", approval.getApprovalAction());
        assertEquals(701L, approval.getApproverEmployeeId());
        assertEquals("金额有误", approval.getApprovalComment());
        assertNotNull(approval.getApprovalAt());
        assertEquals(99L, approval.getCreateBy());
        assertEquals("0", approval.getDelFlag());
        assertEquals("REJECTED", vo.applicationStatus());
    }

    @Test
    void rejectApplicationLocksFirstAndRejectsMissingReason()
    {
        CrmInvoiceApplication existing = application(401L, "SUBMITTED", 1);
        when(applicationMapper.selectForUpdate(401L, 1L)).thenReturn(existing);

        ServiceException reasonMissing = assertThrows(ServiceException.class,
                () -> service.rejectApplication(401L, new CrmInvoiceDtos.RejectRequest("   ", null, 1), 99L));
        assertEquals("驳回原因不能为空", reasonMissing.getMessage());
        verify(applicationMapper).selectForUpdate(401L, 1L);
        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
        verify(approvalMapper, never()).insert(any(CrmInvoiceApproval.class));
    }

    @Test
    void rejectApplicationRejectsDuplicateAndInvalidStates()
    {
        CrmInvoiceApplication rejected = application(402L, "REJECTED", 1);
        when(applicationMapper.selectForUpdate(402L, 1L)).thenReturn(rejected);
        assertEquals("开票申请已驳回，请勿重复驳回", assertThrows(ServiceException.class,
                () -> service.rejectApplication(402L, new CrmInvoiceDtos.RejectRequest("原因", null, 1), 99L))
                .getMessage());

        CrmInvoiceApplication approved = application(403L, "APPROVED", 1);
        when(applicationMapper.selectForUpdate(403L, 1L)).thenReturn(approved);
        assertEquals("开票申请已审批通过，不能驳回", assertThrows(ServiceException.class,
                () -> service.rejectApplication(403L, new CrmInvoiceDtos.RejectRequest("原因", null, 1), 99L))
                .getMessage());

        CrmInvoiceApplication draft = application(404L, "DRAFT", 1);
        when(applicationMapper.selectForUpdate(404L, 1L)).thenReturn(draft);
        assertEquals("草稿状态的开票申请不能驳回", assertThrows(ServiceException.class,
                () -> service.rejectApplication(404L, new CrmInvoiceDtos.RejectRequest("原因", null, 1), 99L))
                .getMessage());

        verify(applicationMapper, never()).updateById(any(CrmInvoiceApplication.class));
        verify(approvalMapper, never()).insert(any(CrmInvoiceApproval.class));
    }

    @Test
    void pageSyncInjectsDataScopeCompanyIsolationAndKeepsReadOnlyQuery()
    {
        CrmInvoiceDtos.SyncQuery query = new CrmInvoiceDtos.SyncQuery();
        query.setKeyword("123");
        query.setApplicationId(100L);
        query.setContractId(20L);
        query.setCustomerId(10L);
        query.setInvoiceNumber("123456");
        query.setInvoiceCode("031");
        query.setInvoiceStatus("RED_ISSUED");
        query.setInvoiceDirection("RED");
        query.setSyncStatus("SUCCESS");
        CrmInvoiceSync sync = syncRecord(900L);
        Page<CrmInvoiceSync> syncPage = new Page<>(1, 10, 1);
        syncPage.setRecords(List.of(sync));
        when(syncMapper.selectSyncPage(any(), eq(query), eq(1L))).thenReturn(syncPage);

        IPage<CrmInvoiceSyncVO> result = service.pageSync(new Page<>(1, 10), query);

        verify(dataScopeSupport).applyListScope(query, "s", "crm:invoice:list");
        verify(syncMapper).selectSyncPage(any(), eq(query), eq(1L));
        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        CrmInvoiceSyncVO vo = result.getRecords().get(0);
        assertEquals(900L, vo.id());
        assertEquals(1L, vo.companyId());
        assertEquals("123456", vo.invoiceNumber());
        assertEquals("RED_ISSUED", vo.invoiceStatus());
        assertEquals("RED", vo.invoiceDirection());
        assertEquals("ORIG-ERP-1", vo.originalErpInvoiceId());
        assertEquals("RED-ERP-1", vo.redErpInvoiceId());
        assertEquals("SUCCESS", vo.syncStatus());
        assertEquals(LocalDate.of(2026, 12, 20), vo.invoiceDate());
        assertEquals(100L, query.getApplicationId());
        assertEquals(20L, query.getContractId());
        assertEquals(10L, query.getCustomerId());
        assertEquals("123456", query.getInvoiceNumber());
        verify(syncMapper, never()).insert(any(CrmInvoiceSync.class));
        verify(syncMapper, never()).updateById(any(CrmInvoiceSync.class));
    }

    @Test
    void pageRelationsInjectsDataScopeCompanyIsolationAndKeepsReadOnlyQuery()
    {
        when(companyContext.currentCompanyId()).thenReturn(6L);
        CrmInvoiceDtos.RelationQuery query = new CrmInvoiceDtos.RelationQuery();
        query.setKeyword("ERP");
        query.setInvoiceSyncId(900L);
        query.setErpInvoiceId("ERP-INV-1");
        query.setErpReceivableId("ERP-AR-1");
        query.setContractId(20L);
        query.setReceivablePlanId(30L);
        query.setCustomerId(10L);
        query.setBizType("CONTRACT");
        query.setSyncStatus("SUCCESS");
        query.setErpDocumentId("ERP-REL-1");
        CrmInvoiceRelationSync relation = relationRecord(901L);
        Page<CrmInvoiceRelationSync> relationPage = new Page<>(1, 10, 1);
        relationPage.setRecords(List.of(relation));
        when(relationSyncMapper.selectRelationPage(any(), eq(query), eq(6L))).thenReturn(relationPage);

        IPage<CrmInvoiceRelationSyncVO> result = service.pageRelations(new Page<>(1, 10), query);

        verify(dataScopeSupport).applyListScope(query, "r", "crm:invoice:list");
        verify(relationSyncMapper).selectRelationPage(any(), eq(query), eq(6L));
        assertEquals(1L, result.getTotal());
        CrmInvoiceRelationSyncVO vo = result.getRecords().get(0);
        assertEquals(901L, vo.id());
        assertEquals(6L, vo.companyId());
        assertEquals(900L, vo.invoiceSyncId());
        assertEquals("ERP-INV-1", vo.erpInvoiceId());
        assertEquals("ERP-AR-1", vo.erpReceivableId());
        assertEquals(20L, vo.contractId());
        assertEquals(30L, vo.receivablePlanId());
        assertEquals(new BigDecimal("88.000000"), vo.relationAmount());
        assertEquals("SUCCESS", vo.syncStatus());
        assertEquals(900L, query.getInvoiceSyncId());
        assertEquals("ERP-INV-1", query.getErpInvoiceId());
        assertEquals("CONTRACT", query.getBizType());
        assertEquals("ERP-REL-1", query.getErpDocumentId());
        verify(relationSyncMapper, never()).insert(any(CrmInvoiceRelationSync.class));
        verify(relationSyncMapper, never()).updateById(any(CrmInvoiceRelationSync.class));
    }

    @Test
    void getApplicationRejectsCrossCompanyRecordAndUnauthorizedDataScope()
    {
        CrmInvoiceApplication foreign = application(110L, "DRAFT", 1);
        foreign.setCompanyId(2L);
        when(applicationMapper.selectById(110L)).thenReturn(foreign);
        ServiceException notFound = assertThrows(ServiceException.class, () -> service.getApplication(110L));
        assertEquals("开票申请不存在", notFound.getMessage());
        verifyNoInteractions(dataScopeSupport);

        CrmInvoiceApplication existing = application(111L, "DRAFT", 1);
        when(applicationMapper.selectById(111L)).thenReturn(existing);
        when(applicationMapper.selectAccessScope(111L, 1L)).thenReturn(scope(100L, 500L));
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN)).when(dataScopeSupport)
                .assertAccessible(1L, 100L, 500L, "crm:invoice:list");
        ServiceException forbidden = assertThrows(ServiceException.class, () -> service.getApplication(111L));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getCode());
        assertEquals("无权访问该数据", forbidden.getMessage());
        verify(itemMapper, never()).selectList(any());
        verify(approvalMapper, never()).selectList(any());
    }

    @Test
    void getApplicationChecksSingleRecordDataScopeAndReturnsDetail()
    {
        CrmInvoiceApplication existing = application(112L, "SUBMITTED", 2);
        when(applicationMapper.selectById(112L)).thenReturn(existing);
        when(applicationMapper.selectAccessScope(112L, 1L)).thenReturn(scope(100L, 500L));
        CrmInvoiceApplicationItem item = new CrmInvoiceApplicationItem();
        item.setId(50L);
        item.setCompanyId(1L);
        item.setApplicationId(112L);
        item.setLineNo(1);
        item.setProductName("商品A");
        item.setQuantity(new BigDecimal("1.000000"));
        item.setUnitPrice(new BigDecimal("100.000000"));
        item.setUntaxedAmount(new BigDecimal("100.000000"));
        item.setTaxRate(new BigDecimal("0.130000"));
        item.setTaxAmount(new BigDecimal("13.000000"));
        item.setTotalAmount(new BigDecimal("113.000000"));
        CrmInvoiceApproval approval = new CrmInvoiceApproval();
        approval.setId(60L);
        approval.setCompanyId(1L);
        approval.setApplicationId(112L);
        approval.setApprovalRound(1);
        approval.setApprovalLevel(1);
        approval.setApprovalAction("SUBMIT");
        approval.setApprovalAt(LocalDateTime.of(2026, 12, 22, 10, 0));
        when(itemMapper.selectList(any())).thenReturn(List.of(item));
        when(approvalMapper.selectList(any())).thenReturn(List.of(approval));

        CrmInvoiceApplicationVO vo = service.getApplication(112L);

        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:invoice:list");
        assertEquals(112L, vo.id());
        assertEquals("SUBMITTED", vo.applicationStatus());
        assertEquals(1, vo.items().size());
        CrmInvoiceApplicationItemVO itemVO = vo.items().get(0);
        assertEquals("商品A", itemVO.productName());
        assertEquals(new BigDecimal("113.000000"), itemVO.totalAmount());
        assertEquals(1, vo.approvals().size());
        assertEquals("SUBMIT", vo.approvals().get(0).approvalAction());
    }

    private static CrmInvoiceCustomerRef customerRef(Long id, Long companyId)
    {
        CrmInvoiceCustomerRef customer = new CrmInvoiceCustomerRef();
        customer.setId(id);
        customer.setCompanyId(companyId);
        customer.setCustomerName("客户" + id);
        customer.setTaxpayerNo("91310000");
        customer.setDeptId(100L);
        customer.setOwnerEmployeeId(200L);
        return customer;
    }

    private static CrmInvoiceContractRef contractRef(Long id, Long companyId, Long customerId, Long ownerEmployeeId)
    {
        CrmInvoiceContractRef contract = new CrmInvoiceContractRef();
        contract.setId(id);
        contract.setCompanyId(companyId);
        contract.setCustomerId(customerId);
        contract.setDeptId(100L);
        contract.setOwnerEmployeeId(ownerEmployeeId);
        return contract;
    }

    private static CrmInvoiceAccessScope scope(Long deptId, Long ownerEmployeeId)
    {
        CrmInvoiceAccessScope scope = new CrmInvoiceAccessScope();
        scope.setDeptId(deptId);
        scope.setOwnerEmployeeId(ownerEmployeeId);
        return scope;
    }

    private static CrmInvoiceApplication application(Long id, String status, int version)
    {
        CrmInvoiceApplication application = new CrmInvoiceApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setApplicationNo("CRM-IA-202612-000001");
        application.setCustomerId(10L);
        application.setContractId(20L);
        application.setApplicationType("NORMAL");
        application.setCustomerNameSnapshot("客户10");
        application.setTaxpayerNoSnapshot("91310000");
        application.setInvoiceType("VAT_SPECIAL");
        application.setCurrencyCode("CNY");
        application.setTaxIncluded(1);
        application.setUntaxedAmount(new BigDecimal("1.000000"));
        application.setTaxAmount(new BigDecimal("0.130000"));
        application.setTotalAmount(new BigDecimal("1.130000"));
        application.setApplicationStatus(status);
        application.setDelFlag("0");
        application.setVersion(version);
        return application;
    }

    private static CrmInvoiceDtos.ItemInput itemInput(String productName, String quantity, String unitPrice,
            String taxRate)
    {
        return new CrmInvoiceDtos.ItemInput(null, "P001", productName, null, null, new BigDecimal(quantity),
                new BigDecimal(unitPrice), new BigDecimal(taxRate), null, null);
    }

    private static CrmInvoiceDtos.SaveRequest saveRequest(Long customerId, Long contractId, Integer taxIncluded,
            List<CrmInvoiceDtos.ItemInput> items, Integer version)
    {
        return new CrmInvoiceDtos.SaveRequest(customerId, contractId, null, null, null, null, null, null, null,
                null, "VAT_SPECIAL", null, "CNY", taxIncluded, null, null, items, version);
    }

    private static CrmInvoiceSync syncRecord(Long id)
    {
        CrmInvoiceSync sync = new CrmInvoiceSync();
        sync.setId(id);
        sync.setCompanyId(1L);
        sync.setSourceSystem("ERP");
        sync.setSourceCompanyId(1L);
        sync.setErpDocumentId("ERP-DOC-1");
        sync.setErpDocumentCode("ERP-CODE-1");
        sync.setInvoiceNumber("123456");
        sync.setInvoiceCode("031");
        sync.setCustomerId(10L);
        sync.setContractId(20L);
        sync.setApplicationId(100L);
        sync.setOriginalErpInvoiceId("ORIG-ERP-1");
        sync.setRedErpInvoiceId("RED-ERP-1");
        sync.setInvoiceType("VAT_SPECIAL");
        sync.setInvoiceDirection("RED");
        sync.setCustomerNameSnapshot("客户10");
        sync.setCurrencyCode("CNY");
        sync.setUntaxedAmount(new BigDecimal("100.000000"));
        sync.setTaxAmount(new BigDecimal("13.000000"));
        sync.setTotalAmount(new BigDecimal("113.000000"));
        sync.setInvoiceDate(LocalDate.of(2026, 12, 20));
        sync.setInvoiceStatus("RED_ISSUED");
        sync.setSyncStatus("SUCCESS");
        sync.setVersion(1);
        return sync;
    }

    private static CrmInvoiceRelationSync relationRecord(Long id)
    {
        CrmInvoiceRelationSync relation = new CrmInvoiceRelationSync();
        relation.setId(id);
        relation.setCompanyId(6L);
        relation.setSourceSystem("ERP");
        relation.setSourceCompanyId(1L);
        relation.setErpDocumentId("ERP-REL-1");
        relation.setInvoiceSyncId(900L);
        relation.setErpInvoiceId("ERP-INV-1");
        relation.setErpReceivableId("ERP-AR-1");
        relation.setContractId(20L);
        relation.setReceivablePlanId(30L);
        relation.setCustomerId(10L);
        relation.setCurrencyCode("CNY");
        relation.setRelationAmount(new BigDecimal("88.000000"));
        relation.setSyncStatus("SUCCESS");
        relation.setVersion(1);
        return relation;
    }
}
