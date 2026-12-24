package com.bory.crm.contract.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.domain.CrmContractApproval;
import com.bory.crm.contract.domain.CrmContractChange;
import com.bory.crm.contract.domain.CrmContractChangeItem;
import com.bory.crm.contract.domain.CrmContractItem;
import com.bory.crm.contract.dto.CrmContractDtos;
import com.bory.crm.contract.dto.CrmQuoteItemRow;
import com.bory.crm.contract.dto.CrmQuoteVersionRow;
import com.bory.crm.contract.mapper.CrmContractApprovalMapper;
import com.bory.crm.contract.mapper.CrmContractChangeItemMapper;
import com.bory.crm.contract.mapper.CrmContractChangeMapper;
import com.bory.crm.contract.mapper.CrmContractItemMapper;
import com.bory.crm.contract.mapper.CrmContractMapper;
import com.bory.crm.contract.mapper.CrmContractQuoteMapper;
import com.bory.crm.contract.vo.CrmContractChangeVO;
import com.bory.crm.contract.vo.CrmContractDetailVO;
import com.bory.crm.contract.vo.CrmContractLineOptionVO;
import com.bory.crm.contract.vo.CrmContractQuoteVersionVO;
import com.bory.crm.contract.vo.CrmContractVO;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;

class CrmContractServiceImplTest
{
    private CrmContractMapper contractMapper;
    private CrmContractItemMapper contractItemMapper;
    private CrmContractChangeMapper changeMapper;
    private CrmContractChangeItemMapper changeItemMapper;
    private CrmContractApprovalMapper approvalMapper;
    private CrmContractQuoteMapper quoteMapper;
    private CrmCustomerMapper customerMapper;
    private CrmCustomerContactMapper customerContactMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmContractServiceImpl service;

    @BeforeEach
    void setUp()
    {
        contractMapper = mock(CrmContractMapper.class);
        contractItemMapper = mock(CrmContractItemMapper.class);
        changeMapper = mock(CrmContractChangeMapper.class);
        changeItemMapper = mock(CrmContractChangeItemMapper.class);
        approvalMapper = mock(CrmContractApprovalMapper.class);
        quoteMapper = mock(CrmContractQuoteMapper.class);
        customerMapper = mock(CrmCustomerMapper.class);
        customerContactMapper = mock(CrmCustomerContactMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq("CRM_CONTRACT"), anyLong())).thenReturn("CRM-CT-202612-000001");
        when(numberService.next(eq("CRM_CONTRACT_CHANGE"), anyLong())).thenReturn("CRM-CC-202612-000001");
        when(contractMapper.insert(any(CrmContract.class))).thenReturn(1);
        when(contractMapper.updateById(any(CrmContract.class))).thenReturn(1);
        when(contractItemMapper.insert(any(CrmContractItem.class))).thenReturn(1);
        when(contractItemMapper.updateById(any(CrmContractItem.class))).thenReturn(1);
        when(contractItemMapper.deleteItem(anyLong(), anyLong(), anyLong())).thenReturn(1);
        when(changeMapper.insert(any(CrmContractChange.class))).thenReturn(1);
        when(changeMapper.updateById(any(CrmContractChange.class))).thenReturn(1);
        when(changeMapper.countOpenChanges(anyLong(), anyLong())).thenReturn(0);
        when(changeMapper.selectMaxChangeSeq(anyLong(), anyLong())).thenReturn(0);
        when(changeItemMapper.insert(any(CrmContractChangeItem.class))).thenReturn(1);
        when(approvalMapper.insert(any(CrmContractApproval.class))).thenReturn(1);
        service = new CrmContractServiceImpl(contractMapper, contractItemMapper, changeMapper, changeItemMapper,
                approvalMapper, quoteMapper, customerMapper, customerContactMapper, companyContext, dataScopeSupport,
                employeeValidator, numberService);
    }

    @Test
    void createContractRecalculatesAmountsNumberAndDefaults()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L, "测试客户", "TAX-001"));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L, "张三"));
        ArgumentCaptor<CrmContract> contractCaptor = ArgumentCaptor.forClass(CrmContract.class);
        when(contractMapper.insert(contractCaptor.capture())).thenReturn(1);
        ArgumentCaptor<CrmContractItem> itemCaptor = ArgumentCaptor.forClass(CrmContractItem.class);
        when(contractItemMapper.insert(itemCaptor.capture())).thenReturn(1);

        CrmContractDtos.CreateRequest request = new CrmContractDtos.CreateRequest();
        request.setCustomerId(10L);
        request.setContactId(70L);
        request.setContractName(" 销售合同 ");
        request.setContractType("SALES");
        request.setDeptId(20L);
        request.setOwnerEmployeeId(500L);
        request.setSellerNameSnapshot(" 销售方 ");
        request.setCurrencyCode("CNY");
        request.setTaxIncluded(0);
        request.setPaymentTerms(" 月结30天 ");
        request.setRemarks(" 备注 ");
        request.setItems(new ArrayList<>(List.of(
                itemRequest(1, "P001", "产品A", "PCS", "10", "100", "1", "0.13"),
                itemRequest(2, "P002", "产品B", "PCS", "2", "50", "0.9", "0.13"))));

        CrmContractDetailVO vo = service.create(request, 99L);
        CrmContract saved = contractCaptor.getValue();
        assertNotNull(saved.getId());
        assertEquals("CRM-CT-202612-000001", saved.getContractNo());
        assertEquals("销售合同", saved.getContractName());
        assertEquals("DRAFT", saved.getContractStatus());
        assertEquals(1, saved.getContractVersion());
        assertEquals(0, saved.getLastChangeNo());
        assertEquals(1, saved.getVersion());
        assertEquals("0", saved.getDelFlag());
        assertEquals(99L, saved.getCreateBy());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(70L, saved.getContactId());
        assertEquals("测试客户", saved.getCustomerNameSnapshot());
        assertEquals("张三", saved.getCustomerContactNameSnapshot());
        assertEquals("TAX-001", saved.getCustomerTaxpayerNoSnapshot());
        assertEquals("销售方", saved.getSellerNameSnapshot());
        assertEquals("月结30天", saved.getPaymentTerms());
        assertDecimal("1231.70", saved.getOriginalAmount());
        assertDecimal("1231.70", saved.getCurrentAmount());
        verify(employeeValidator).requireActiveEmployee(500L, "合同负责人");
        verify(dataScopeSupport, never()).assertAccessible(any(), any(), any(), any());

        List<CrmContractItem> items = itemCaptor.getAllValues();
        assertEquals(2, items.size());
        CrmContractItem first = items.get(0);
        assertEquals(1, first.getLineNo());
        assertEquals(saved.getId(), first.getContractId());
        assertEquals("0", first.getDelFlag());
        assertEquals(99L, first.getCreateBy());
        assertDecimal("10", first.getQuantity());
        assertDecimal("1000.00", first.getUntaxedAmount());
        assertDecimal("130.00", first.getTaxAmount());
        assertDecimal("1130.00", first.getTotalAmount());
        CrmContractItem second = items.get(1);
        assertEquals(2, second.getLineNo());
        assertDecimal("90.00", second.getUntaxedAmount());
        assertDecimal("10.00", second.getDiscountAmount());
        assertDecimal("11.70", second.getTaxAmount());
        assertDecimal("101.70", second.getTotalAmount());
        assertEquals("CRM-CT-202612-000001", vo.contractNo());
    }

    @Test
    void createContractRejectsCustomerFromAnotherCompany()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 2L, "他司客户", null));
        CrmContractDtos.CreateRequest request = new CrmContractDtos.CreateRequest();
        request.setCustomerId(10L);
        request.setContractName("合同");
        request.setOwnerEmployeeId(500L);
        request.setCurrencyCode("CNY");
        request.setItems(new ArrayList<>(List.of(itemRequest(1, "P001", "产品", "PCS", "1", "10", "1", "0"))));

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));
        assertEquals("客户不存在", e.getMessage());
        verify(contractMapper, never()).insert(any(CrmContract.class));
        verify(contractItemMapper, never()).insert(any(CrmContractItem.class));
    }

    @Test
    void createContractRejectsDuplicateLineNoAndNegativePrice()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L, "测试客户", null));
        CrmContractDtos.CreateRequest duplicate = new CrmContractDtos.CreateRequest();
        duplicate.setCustomerId(10L);
        duplicate.setContractName("合同");
        duplicate.setOwnerEmployeeId(500L);
        duplicate.setCurrencyCode("CNY");
        duplicate.setItems(new ArrayList<>(List.of(
                itemRequest(1, "P001", "产品A", "PCS", "1", "10", "1", "0"),
                itemRequest(1, "P002", "产品B", "PCS", "1", "10", "1", "0"))));
        ServiceException duplicateEx = assertThrows(ServiceException.class, () -> service.create(duplicate, 99L));
        assertEquals("合同明细行号不能重复", duplicateEx.getMessage());

        CrmContractDtos.CreateRequest negative = new CrmContractDtos.CreateRequest();
        negative.setCustomerId(10L);
        negative.setContractName("合同");
        negative.setOwnerEmployeeId(500L);
        negative.setCurrencyCode("CNY");
        negative.setItems(new ArrayList<>(List.of(itemRequest(1, "P001", "产品A", "PCS", "1", "-1", "1", "0"))));
        ServiceException priceEx = assertThrows(ServiceException.class, () -> service.create(negative, 99L));
        assertEquals("合同单价不能为负数", priceEx.getMessage());
        verify(contractMapper, never()).insert(any(CrmContract.class));
    }

    @Test
    void createFromQuoteVersionSuccessCopiesItemsLocksAndTouchesQuote()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L, "客户当前名称", "TAX-001"));
        CrmQuoteVersionRow version = quoteVersion(900L, 500L, "CONFIRMED", "1500.00");
        CrmQuoteItemRow quoteItem1 = quoteItem(501L, 900L, 1, "P001", "产品A", "10", "100", "1", "0");
        CrmQuoteItemRow quoteItem2 = quoteItem(502L, 900L, 2, "P002", "产品B", "5", "100", "1", "0");
        when(quoteMapper.selectQuoteVersionForUpdate(900L, 1L)).thenReturn(version);
        when(quoteMapper.selectQuoteItems(900L, 1L)).thenReturn(List.of(quoteItem1, quoteItem2));
        when(quoteMapper.sumOccupiedContractAmount(900L, 1L)).thenReturn(BigDecimal.ZERO);
        when(quoteMapper.touchQuoteConvertTime(eq(500L), eq(1L), any(LocalDateTime.class), eq(99L))).thenReturn(1);
        ArgumentCaptor<CrmContract> contractCaptor = ArgumentCaptor.forClass(CrmContract.class);
        when(contractMapper.insert(contractCaptor.capture())).thenReturn(1);
        ArgumentCaptor<CrmContractItem> itemCaptor = ArgumentCaptor.forClass(CrmContractItem.class);
        when(contractItemMapper.insert(itemCaptor.capture())).thenReturn(1);

        CrmContractDtos.FromQuoteVersionRequest request = new CrmContractDtos.FromQuoteVersionRequest();
        request.setSourceQuoteVersionId(900L);
        request.setContractName(" 报价转合同 ");
        request.setOwnerEmployeeId(500L);
        request.setSellerNameSnapshot("销售方");

        service.createFromQuoteVersion(request, 99L);
        CrmContract saved = contractCaptor.getValue();
        assertEquals(500L, saved.getSourceQuoteId());
        assertEquals(900L, saved.getSourceQuoteVersionId());
        assertEquals("DRAFT", saved.getContractStatus());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(0, saved.getTaxIncluded());
        assertEquals("报价客户快照", saved.getCustomerNameSnapshot());
        assertEquals("报价联系人快照", saved.getCustomerContactNameSnapshot());
        assertEquals("月结30天", saved.getPaymentTerms());
        assertEquals(LocalDate.of(2027, 1, 15), saved.getDeliveryDate());
        assertDecimal("1500.00", saved.getOriginalAmount());
        assertDecimal("1500.00", saved.getCurrentAmount());
        assertEquals("CRM-CT-202612-000001", saved.getContractNo());
        assertEquals(1, saved.getVersion());
        assertEquals("0", saved.getDelFlag());

        List<CrmContractItem> items = itemCaptor.getAllValues();
        assertEquals(2, items.size());
        assertEquals(501L, items.get(0).getSourceQuoteItemId());
        assertEquals(1, items.get(0).getLineNo());
        assertDecimal("1000.00", items.get(0).getTotalAmount());
        assertEquals(502L, items.get(1).getSourceQuoteItemId());
        assertEquals(2, items.get(1).getLineNo());
        assertDecimal("500.00", items.get(1).getTotalAmount());

        InOrder order = inOrder(quoteMapper);
        order.verify(quoteMapper).selectQuoteVersionForUpdate(900L, 1L);
        order.verify(quoteMapper).sumOccupiedContractAmount(900L, 1L);
        order.verify(quoteMapper).touchQuoteConvertTime(eq(500L), eq(1L), any(LocalDateTime.class), eq(99L));
    }

    @Test
    void createFromQuoteVersionRejectsUnconfirmedVersion()
    {
        CrmQuoteVersionRow version = quoteVersion(900L, 500L, "DRAFT", "1500.00");
        when(quoteMapper.selectQuoteVersionForUpdate(900L, 1L)).thenReturn(version);
        CrmContractDtos.FromQuoteVersionRequest request = new CrmContractDtos.FromQuoteVersionRequest();
        request.setSourceQuoteVersionId(900L);
        request.setContractName("报价转合同");
        request.setOwnerEmployeeId(500L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.createFromQuoteVersion(request, 99L));
        assertEquals("报价版本未确认，不能转合同", e.getMessage());
        verify(quoteMapper, never()).sumOccupiedContractAmount(anyLong(), anyLong());
        verify(quoteMapper, never()).touchQuoteConvertTime(anyLong(), anyLong(), any(), any());
        verify(contractMapper, never()).insert(any(CrmContract.class));
    }

    @Test
    void createFromQuoteVersionRejectsCustomerMismatch()
    {
        CrmQuoteVersionRow version = quoteVersion(900L, 500L, "CONFIRMED", "1500.00");
        when(quoteMapper.selectQuoteVersionForUpdate(900L, 1L)).thenReturn(version);
        CrmContractDtos.FromQuoteVersionRequest request = new CrmContractDtos.FromQuoteVersionRequest();
        request.setSourceQuoteVersionId(900L);
        request.setCustomerId(11L);
        request.setContractName("报价转合同");
        request.setOwnerEmployeeId(500L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.createFromQuoteVersion(request, 99L));
        assertEquals("合同客户与报价版本客户不一致", e.getMessage());
        verify(contractMapper, never()).insert(any(CrmContract.class));
    }

    @Test
    void createFromQuoteVersionCalculatesRemainingAcrossMultipleContracts()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L, "客户", null));
        CrmQuoteVersionRow version = quoteVersion(900L, 500L, "CONFIRMED", "1500.00");
        CrmQuoteItemRow quoteItem1 = quoteItem(501L, 900L, 1, "P001", "产品A", "10", "100", "1", "0");
        CrmQuoteItemRow quoteItem2 = quoteItem(502L, 900L, 2, "P002", "产品B", "5", "100", "1", "0");
        when(quoteMapper.selectQuoteVersionForUpdate(900L, 1L)).thenReturn(version);
        when(quoteMapper.selectQuoteItems(900L, 1L)).thenReturn(List.of(quoteItem1, quoteItem2));
        when(quoteMapper.sumOccupiedContractAmount(900L, 1L)).thenReturn(BigDecimal.ZERO,
                new BigDecimal("1000.00"), new BigDecimal("1500.00"));
        when(quoteMapper.touchQuoteConvertTime(eq(500L), eq(1L), any(LocalDateTime.class), eq(99L))).thenReturn(1);
        ArgumentCaptor<CrmContract> contractCaptor = ArgumentCaptor.forClass(CrmContract.class);
        when(contractMapper.insert(contractCaptor.capture())).thenReturn(1);

        CrmContractDtos.FromQuoteVersionRequest first = new CrmContractDtos.FromQuoteVersionRequest();
        first.setSourceQuoteVersionId(900L);
        first.setContractName("第一份合同");
        first.setOwnerEmployeeId(500L);
        CrmContractDtos.QuoteItemRequest firstLine = new CrmContractDtos.QuoteItemRequest();
        firstLine.setSourceQuoteItemId(501L);
        firstLine.setQuantity(new BigDecimal("10"));
        first.setItems(List.of(firstLine));
        service.createFromQuoteVersion(first, 99L);
        assertDecimal("1000.00", contractCaptor.getValue().getCurrentAmount());

        // 拆分第二份合同：已占用 1000，剩余 500，本次 500 允许（等于剩余可转金额）
        CrmContractDtos.FromQuoteVersionRequest second = new CrmContractDtos.FromQuoteVersionRequest();
        second.setSourceQuoteVersionId(900L);
        second.setContractName("第二份合同");
        second.setOwnerEmployeeId(500L);
        CrmContractDtos.QuoteItemRequest secondLine = new CrmContractDtos.QuoteItemRequest();
        secondLine.setSourceQuoteItemId(502L);
        secondLine.setQuantity(new BigDecimal("5"));
        second.setItems(List.of(secondLine));
        service.createFromQuoteVersion(second, 99L);
        List<CrmContract> savedContracts = contractCaptor.getAllValues();
        assertEquals(2, savedContracts.size());
        assertDecimal("500.00", savedContracts.get(1).getCurrentAmount());

        // 已占用 1500，剩余 0，再转拒绝
        CrmContractDtos.FromQuoteVersionRequest third = new CrmContractDtos.FromQuoteVersionRequest();
        third.setSourceQuoteVersionId(900L);
        third.setContractName("第三份合同");
        third.setOwnerEmployeeId(500L);
        third.setItems(List.of(secondLine));
        ServiceException e = assertThrows(ServiceException.class, () -> service.createFromQuoteVersion(third, 99L));
        assertEquals("报价版本剩余可转金额不足", e.getMessage());
        assertEquals(2, contractCaptor.getAllValues().size());
        verify(quoteMapper, times(2)).touchQuoteConvertTime(eq(500L), eq(1L), any(LocalDateTime.class), eq(99L));
    }

    @Test
    void createFromQuoteVersionRejectsAmountExceedingRemaining()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L, "客户", null));
        CrmQuoteVersionRow version = quoteVersion(900L, 500L, "CONFIRMED", "1500.00");
        when(quoteMapper.selectQuoteVersionForUpdate(900L, 1L)).thenReturn(version);
        when(quoteMapper.selectQuoteItems(900L, 1L)).thenReturn(List.of(
                quoteItem(501L, 900L, 1, "P001", "产品A", "10", "100", "1", "0"),
                quoteItem(502L, 900L, 2, "P002", "产品B", "5", "100", "1", "0")));
        when(quoteMapper.sumOccupiedContractAmount(900L, 1L)).thenReturn(new BigDecimal("1000.00"));
        CrmContractDtos.FromQuoteVersionRequest request = new CrmContractDtos.FromQuoteVersionRequest();
        request.setSourceQuoteVersionId(900L);
        request.setContractName("超剩余金额合同");
        request.setOwnerEmployeeId(500L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.createFromQuoteVersion(request, 99L));
        assertEquals("本次合同金额超过报价版本剩余可转金额", e.getMessage());
        verify(contractMapper, never()).insert(any(CrmContract.class));
        verify(quoteMapper, never()).touchQuoteConvertTime(anyLong(), anyLong(), any(), any());
    }

    @Test
    void updateDraftRequiresVersionAndRejectsConflicts()
    {
        CrmContract existing = baseContract(1L, "DRAFT");
        existing.setVersion(2);
        existing.setSourceQuoteId(500L);
        existing.setSourceQuoteVersionId(900L);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(1L, updateRequest(null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode().intValue());
        assertTrue(missing.getMessage().contains("版本号"));

        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.update(1L, updateRequest(1), 99L));
        assertEquals(HttpStatus.CONFLICT, mismatch.getCode().intValue());
        assertEquals("合同已被他人修改或删除，请刷新后重试", mismatch.getMessage());

        CrmContractDtos.UpdateRequest customerChange = updateRequest(2);
        customerChange.setCustomerId(11L);
        ServiceException customerEx = assertThrows(ServiceException.class,
                () -> service.update(1L, customerChange, 99L));
        assertEquals("不能修改合同所属客户", customerEx.getMessage());

        CrmContractDtos.UpdateRequest quoteChange = updateRequest(2);
        quoteChange.setSourceQuoteId(501L);
        ServiceException quoteEx = assertThrows(ServiceException.class,
                () -> service.update(1L, quoteChange, 99L));
        assertEquals("不能修改合同来源报价", quoteEx.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
    }

    @Test
    void updateDraftRecalculatesAmountAndReplacesItemsPreservingQuoteItemId()
    {
        CrmContract existing = baseContract(1L, "DRAFT");
        existing.setVersion(2);
        existing.setSourceQuoteId(500L);
        existing.setSourceQuoteVersionId(900L);
        existing.setContactId(70L);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(existing);
        when(contractItemMapper.selectByContractId(1L, 1L)).thenReturn(List.of(
                contractItem(300L, 1L, 1, "P001", "原产品", "10", "100", "1", "0", "1000.00")));
        CrmContractDtos.UpdateRequest request = updateRequest(2);
        request.setContractName(" 修改后合同 ");
        request.setRemarks(" 修改备注 ");
        request.setItems(new ArrayList<>(List.of(
                itemRequest(1, "P001", "修改后产品", "PCS", "2", "100", "1", "0"))));

        CrmContractDetailVO vo = service.update(1L, request, 99L);
        assertEquals("修改后合同", existing.getContractName());
        assertEquals("DRAFT", existing.getContractStatus());
        assertDecimal("200.00", existing.getOriginalAmount());
        assertDecimal("200.00", existing.getCurrentAmount());
        assertEquals("修改备注", existing.getRemarks());
        assertEquals(99L, existing.getUpdateBy());
        verify(dataScopeSupport).assertAccessible(1L, 20L, 500L, "crm:contract:list");
        verify(contractMapper).updateById(existing);
        verify(contractItemMapper).deleteByContract(1L, 1L);
        ArgumentCaptor<CrmContractItem> itemCaptor = ArgumentCaptor.forClass(CrmContractItem.class);
        verify(contractItemMapper).insert(itemCaptor.capture());
        CrmContractItem inserted = itemCaptor.getValue();
        assertEquals(1, inserted.getLineNo());
        assertEquals(501L, inserted.getSourceQuoteItemId());
        assertEquals("修改后产品", inserted.getProductName());
        assertDecimal("200.00", inserted.getTotalAmount());
        assertEquals("CRM-CT-202612-000001", vo.contractNo());
    }

    @Test
    void updateDraftRejectsOptimisticUpdateZeroRows()
    {
        CrmContract existing = baseContract(1L, "DRAFT");
        existing.setVersion(2);
        existing.setSourceQuoteId(500L);
        existing.setSourceQuoteVersionId(900L);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(existing);
        when(contractMapper.updateById(any(CrmContract.class))).thenReturn(0);

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(1L, updateRequest(2), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode().intValue());
        verify(contractItemMapper, never()).deleteByContract(anyLong(), anyLong());
    }

    @Test
    void submitTransitionsDraftToPendingApprovalAndWritesApprovalRecord()
    {
        CrmContract contract = baseContract(1L, "DRAFT");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, null, 1L)).thenReturn(0);
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        service.submit(1L, new CrmContractDtos.SubmitRequest(" 请审批 ", 1), 99L);
        assertEquals("PENDING_APPROVAL", contract.getContractStatus());
        assertEquals(99L, contract.getUpdateBy());
        verify(contractMapper).updateById(contract);
        CrmContractApproval approval = approvalCaptor.getValue();
        assertNotNull(approval.getId());
        assertEquals(1L, approval.getCompanyId());
        assertEquals(1L, approval.getContractId());
        assertNull(approval.getChangeId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("SUBMIT", approval.getApprovalAction());
        assertEquals(1, approval.getApprovalLevel());
        assertEquals("请审批", approval.getApprovalComment());
        assertNull(approval.getApproverEmployeeId());
        assertNotNull(approval.getApprovalAt());
        assertEquals(99L, approval.getCreateBy());
        assertEquals("0", approval.getDelFlag());
    }

    @Test
    void submitRejectsNonDraftStatus()
    {
        CrmContract contract = baseContract(1L, "PENDING_APPROVAL");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.submit(1L, new CrmContractDtos.SubmitRequest("重复提交", 1), 99L));
        assertEquals("仅草稿状态的合同允许提交审批", e.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
        verify(approvalMapper, never()).insert(any(CrmContractApproval.class));
    }

    @Test
    void approveTransitionsPendingApprovalAndWritesRecord()
    {
        CrmContract contract = baseContract(1L, "PENDING_APPROVAL");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, null, 1L)).thenReturn(1);
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        service.approve(1L, new CrmContractDtos.ApproveRequest(600L, " 同意 ", 1), 99L);
        assertEquals("APPROVED", contract.getContractStatus());
        assertEquals(99L, contract.getUpdateBy());
        verify(employeeValidator).requireActiveEmployee(600L, "审批人");
        verify(contractMapper).updateById(contract);
        CrmContractApproval approval = approvalCaptor.getValue();
        assertEquals(1L, approval.getContractId());
        assertNull(approval.getChangeId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("APPROVE", approval.getApprovalAction());
        assertEquals(600L, approval.getApproverEmployeeId());
        assertEquals("同意", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
    }

    @Test
    void approveRejectsNonPendingApprovalStatus()
    {
        CrmContract contract = baseContract(1L, "DRAFT");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.approve(1L, new CrmContractDtos.ApproveRequest(null, "同意", 1), 99L));
        assertEquals("仅待审批状态的合同允许审批", e.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
        verify(approvalMapper, never()).insert(any(CrmContractApproval.class));
    }

    @Test
    void rejectRequiresReasonAndReturnsToDraft()
    {
        ServiceException blank = assertThrows(ServiceException.class,
                () -> service.reject(1L, new CrmContractDtos.RejectRequest("   ", null, 1), 99L));
        assertEquals("驳回原因不能为空", blank.getMessage());
        verify(contractMapper, never()).selectForUpdate(anyLong(), anyLong());

        CrmContract contract = baseContract(1L, "PENDING_APPROVAL");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, null, 1L)).thenReturn(1);
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        service.reject(1L, new CrmContractDtos.RejectRequest(" 价格有误 ", 600L, 1), 99L);
        assertEquals("DRAFT", contract.getContractStatus());
        assertEquals(99L, contract.getUpdateBy());
        verify(employeeValidator).requireActiveEmployee(600L, "审批人");
        verify(contractMapper).updateById(contract);
        CrmContractApproval approval = approvalCaptor.getValue();
        assertEquals("REJECT", approval.getApprovalAction());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("价格有误", approval.getApprovalComment());
        assertEquals(600L, approval.getApproverEmployeeId());
        assertEquals("0", approval.getDelFlag());
    }

    @Test
    void rejectRejectsNonPendingApprovalStatus()
    {
        CrmContract contract = baseContract(1L, "DRAFT");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.reject(1L, new CrmContractDtos.RejectRequest("原因", null, 1), 99L));
        assertEquals("仅待审批状态的合同允许驳回", e.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
    }

    @Test
    void activateValidatesApprovalSignatureAndAttachment()
    {
        CrmContract contract = baseContract(1L, "APPROVED");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectLatestContractApproval(1L, 1L)).thenReturn(null);
        CrmContractDtos.ActivateRequest request = new CrmContractDtos.ActivateRequest(700L,
                LocalDate.of(2026, 12, 20), LocalDateTime.of(2026, 12, 20, 10, 30),
                LocalDate.of(2026, 12, 21), 1);
        ServiceException noApproval = assertThrows(ServiceException.class, () -> service.activate(1L, request, 99L));
        assertEquals("合同审批尚未通过，不能生效", noApproval.getMessage());

        when(approvalMapper.selectLatestContractApproval(1L, 1L))
                .thenReturn(approval(1L, 1L, null, 1, "REJECT", "驳回"));
        ServiceException rejected = assertThrows(ServiceException.class, () -> service.activate(1L, request, 99L));
        assertEquals("合同审批尚未通过，不能生效", rejected.getMessage());

        when(approvalMapper.selectLatestContractApproval(1L, 1L))
                .thenReturn(approval(2L, 1L, null, 1, "APPROVE", "同意"));
        CrmContractDtos.ActivateRequest noFile = new CrmContractDtos.ActivateRequest(null,
                LocalDate.of(2026, 12, 20), null, null, 1);
        ServiceException fileMissing = assertThrows(ServiceException.class, () -> service.activate(1L, noFile, 99L));
        assertEquals("正式合同文件不能为空", fileMissing.getMessage());

        when(contractMapper.countUsableFile(700L, 1L)).thenReturn(0, 1);
        ServiceException fileInvalid = assertThrows(ServiceException.class, () -> service.activate(1L, request, 99L));
        assertEquals("正式合同文件不存在或已删除", fileInvalid.getMessage());

        CrmContractDtos.ActivateRequest noSignedDate = new CrmContractDtos.ActivateRequest(700L, null,
                LocalDateTime.of(2026, 12, 20, 10, 30), LocalDate.of(2026, 12, 21), 1);
        ServiceException dateMissing = assertThrows(ServiceException.class,
                () -> service.activate(1L, noSignedDate, 99L));
        assertEquals("合同签署日期不能为空", dateMissing.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
    }

    @Test
    void activateTransitionsApprovedContractToActive()
    {
        CrmContract contract = baseContract(1L, "APPROVED");
        contract.setExpiryDate(LocalDate.of(2027, 12, 31));
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectLatestContractApproval(1L, 1L))
                .thenReturn(approval(2L, 1L, null, 1, "APPROVE", "同意"));
        when(contractMapper.countUsableFile(700L, 1L)).thenReturn(1);
        CrmContractDtos.ActivateRequest request = new CrmContractDtos.ActivateRequest(700L,
                LocalDate.of(2026, 12, 20), LocalDateTime.of(2026, 12, 20, 10, 30),
                LocalDate.of(2026, 12, 21), 1);

        service.activate(1L, request, 99L);
        assertEquals("ACTIVE", contract.getContractStatus());
        assertEquals(700L, contract.getSignedContractFileId());
        assertEquals(LocalDate.of(2026, 12, 20), contract.getSignedDate());
        assertEquals(LocalDateTime.of(2026, 12, 20, 10, 30), contract.getSignedAt());
        assertEquals(LocalDate.of(2026, 12, 21), contract.getEffectiveDate());
        assertEquals(99L, contract.getUpdateBy());
        verify(contractMapper).updateById(contract);
    }

    @Test
    void activateAllowsPendingSignatureAndRejectsOtherStatus()
    {
        CrmContract pending = baseContract(1L, "PENDING_SIGNATURE");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(pending);
        when(approvalMapper.selectLatestContractApproval(1L, 1L))
                .thenReturn(approval(2L, 1L, null, 1, "APPROVE", "同意"));
        when(contractMapper.countUsableFile(700L, 1L)).thenReturn(1);
        CrmContractDtos.ActivateRequest request = new CrmContractDtos.ActivateRequest(700L,
                LocalDate.of(2026, 12, 20), null, null, 1);
        service.activate(1L, request, 99L);
        assertEquals("ACTIVE", pending.getContractStatus());
        assertEquals(LocalDate.of(2026, 12, 20), pending.getEffectiveDate());

        CrmContract draft = baseContract(2L, "DRAFT");
        when(contractMapper.selectForUpdate(2L, 1L)).thenReturn(draft);
        CrmContractDtos.ActivateRequest draftRequest = new CrmContractDtos.ActivateRequest(700L,
                LocalDate.of(2026, 12, 20), null, null, 1);
        ServiceException e = assertThrows(ServiceException.class, () -> service.activate(2L, draftRequest, 99L));
        assertEquals("仅已审批或待签署状态的合同允许生效", e.getMessage());
    }

    @Test
    void createChangeComputesSnapshotsNewAmountAndNumber()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        contract.setVersion(2);
        contract.setCurrentAmount(new BigDecimal("1100.00"));
        contract.setOriginalAmount(new BigDecimal("1100.00"));
        CrmContractItem item300 = contractItem(300L, 1L, 1, "P001", "产品A", "10", "100", "1", "0", "1000.00");
        CrmContractItem item301 = contractItem(301L, 1L, 2, "P002", "产品B", "1", "100", "1", "0", "100.00");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(contractItemMapper.selectByContractId(1L, 1L)).thenReturn(List.of(item300, item301));
        ArgumentCaptor<CrmContractChange> changeCaptor = ArgumentCaptor.forClass(CrmContractChange.class);
        when(changeMapper.insert(changeCaptor.capture())).thenReturn(1);
        ArgumentCaptor<CrmContractChangeItem> changeItemCaptor = ArgumentCaptor.forClass(CrmContractChangeItem.class);
        when(changeItemMapper.insert(changeItemCaptor.capture())).thenReturn(1);

        CrmContractDtos.ChangeCreateRequest request = new CrmContractDtos.ChangeCreateRequest();
        request.setChangeType("QUANTITY");
        request.setChangeTitle(" 调整数量 ");
        request.setChangeReason(" 客户追加 ");
        request.setNewCurrencyCode(" USD ");
        request.setEffectiveDate(LocalDate.of(2027, 2, 1));
        request.setRemarks(" 变更备注 ");
        CrmContractDtos.ChangeItemRequest update = new CrmContractDtos.ChangeItemRequest();
        update.setChangeAction("UPDATE");
        update.setContractItemId(300L);
        update.setNewQuantity(new BigDecimal("12"));
        update.setRemarks("追加2件");
        CrmContractDtos.ChangeItemRequest remove = new CrmContractDtos.ChangeItemRequest();
        remove.setChangeAction("REMOVE");
        remove.setContractItemId(301L);
        CrmContractDtos.ChangeItemRequest add = new CrmContractDtos.ChangeItemRequest();
        add.setChangeAction("ADD");
        add.setNewProductCode("P003");
        add.setNewProductName("新产品");
        add.setNewUnitCode("PCS");
        add.setNewQuantity(new BigDecimal("2"));
        add.setNewUnitPrice(new BigDecimal("25"));
        add.setNewDiscountRate(new BigDecimal("1"));
        add.setNewTaxRate(BigDecimal.ZERO);
        add.setNewDeliveryDate(LocalDate.of(2027, 1, 20));
        request.setItems(new ArrayList<>(List.of(update, remove, add)));

        CrmContractChangeVO vo = service.createChange(1L, request, 99L);
        CrmContractChange saved = changeCaptor.getValue();
        assertEquals("CRM-CC-202612-000001", saved.getChangeNo());
        assertEquals(1L, saved.getContractId());
        assertEquals(1, saved.getChangeSeq());
        assertEquals("QUANTITY", saved.getChangeType());
        assertEquals("调整数量", saved.getChangeTitle());
        assertEquals("客户追加", saved.getChangeReason());
        assertEquals(1, saved.getContractVersionBefore());
        assertNull(saved.getContractVersionAfter());
        assertDecimal("1100.00", saved.getOldAmount());
        assertDecimal("1250.00", saved.getNewAmount());
        assertEquals("CNY", saved.getOldCurrencyCode());
        assertEquals("USD", saved.getNewCurrencyCode());
        assertEquals(LocalDate.of(2027, 2, 1), saved.getEffectiveDate());
        assertEquals("DRAFT", saved.getChangeStatus());
        assertNull(saved.getSubmittedAt());
        assertNull(saved.getApprovedAt());
        assertNull(saved.getAppliedBy());
        assertNull(saved.getAppliedAt());
        assertEquals("变更备注", saved.getRemarks());
        assertEquals(1, saved.getVersion());
        assertEquals("0", saved.getDelFlag());
        assertEquals(99L, saved.getCreateBy());
        assertDecimal("1250.00", vo.newAmount());

        List<CrmContractChangeItem> items = changeItemCaptor.getAllValues();
        assertEquals(3, items.size());
        CrmContractChangeItem updateItem = items.get(0);
        assertEquals(1, updateItem.getLineNo());
        assertEquals("UPDATE", updateItem.getChangeAction());
        assertEquals(300L, updateItem.getContractItemId());
        assertEquals("P001", updateItem.getOldProductCode());
        assertDecimal("10", updateItem.getOldQuantity());
        assertDecimal("100", updateItem.getOldUnitPrice());
        assertDecimal("1000.00", updateItem.getOldTotalAmount());
        assertDecimal("12", updateItem.getNewQuantity());
        assertDecimal("100", updateItem.getNewUnitPrice());
        assertDecimal("1200.00", updateItem.getNewTotalAmount());
        assertEquals("追加2件", updateItem.getRemarks());
        CrmContractChangeItem removeItem = items.get(1);
        assertEquals("REMOVE", removeItem.getChangeAction());
        assertEquals(301L, removeItem.getContractItemId());
        assertDecimal("100.00", removeItem.getOldTotalAmount());
        assertNull(removeItem.getNewTotalAmount());
        CrmContractChangeItem addItem = items.get(2);
        assertEquals("ADD", addItem.getChangeAction());
        assertNull(addItem.getContractItemId());
        assertEquals("P003", addItem.getNewProductCode());
        assertDecimal("50.00", addItem.getNewTotalAmount());
        assertNull(addItem.getOldProductCode());
        assertEquals(99L, updateItem.getCreateBy());
        assertEquals("0", updateItem.getDelFlag());
    }

    @Test
    void createChangeRejectsNonActiveContractAndOpenChanges()
    {
        CrmContract draft = baseContract(1L, "DRAFT");
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(draft);
        CrmContractDtos.ChangeCreateRequest request = new CrmContractDtos.ChangeCreateRequest();
        request.setChangeType("OTHER");
        request.setChangeTitle("变更");
        request.setChangeReason("原因");
        CrmContractDtos.ChangeItemRequest add = new CrmContractDtos.ChangeItemRequest();
        add.setChangeAction("ADD");
        add.setNewProductCode("P001");
        add.setNewProductName("产品");
        add.setNewUnitCode("PCS");
        add.setNewQuantity(new BigDecimal("1"));
        add.setNewUnitPrice(new BigDecimal("10"));
        request.setItems(List.of(add));
        ServiceException draftEx = assertThrows(ServiceException.class, () -> service.createChange(1L, request, 99L));
        assertEquals("仅已生效合同允许发起变更", draftEx.getMessage());

        CrmContract active = baseContract(2L, "ACTIVE");
        when(contractMapper.selectForUpdate(2L, 1L)).thenReturn(active);
        when(changeMapper.countOpenChanges(2L, 1L)).thenReturn(1);
        ServiceException openEx = assertThrows(ServiceException.class, () -> service.createChange(2L, request, 99L));
        assertEquals("存在未完成的合同变更单，不能重复创建", openEx.getMessage());
        verify(changeMapper, never()).insert(any(CrmContractChange.class));
    }

    @Test
    void submitChangeTransitionsDraftToPendingApprovalAndWritesChangeApproval()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        CrmContractChange change = changeHeader(700L, 1L, 2, "DRAFT", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(change);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, 700L, 1L)).thenReturn(0);
        when(changeItemMapper.selectByChangeId(700L, 1L)).thenReturn(List.of());
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        CrmContractChangeVO vo = service.submitChange(700L, new CrmContractDtos.SubmitRequest(" 请审批 ", 3), 99L);
        assertEquals("PENDING_APPROVAL", change.getChangeStatus());
        assertNotNull(change.getSubmittedAt());
        assertNull(change.getApprovedAt());
        assertEquals(99L, change.getUpdateBy());
        assertEquals("PENDING_APPROVAL", vo.changeStatus());
        verify(changeMapper).updateById(change);
        verify(contractMapper, never()).updateById(any(CrmContract.class));
        CrmContractApproval approval = approvalCaptor.getValue();
        assertEquals(1L, approval.getContractId());
        assertEquals(700L, approval.getChangeId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("SUBMIT", approval.getApprovalAction());
        assertNull(approval.getApproverEmployeeId());
        assertEquals("请审批", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
    }

    @Test
    void approveChangeTransitionsPendingApprovalAndWritesRecord()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        CrmContractChange change = changeHeader(700L, 1L, 2, "PENDING_APPROVAL", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(change);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, 700L, 1L)).thenReturn(1);
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        CrmContractChangeVO vo = service.approveChange(700L,
                new CrmContractDtos.ApproveRequest(600L, " 同意变更 ", 3), 99L);
        assertEquals("APPROVED", change.getChangeStatus());
        assertNotNull(change.getApprovedAt());
        assertEquals(99L, change.getUpdateBy());
        assertEquals("APPROVED", vo.changeStatus());
        verify(employeeValidator).requireActiveEmployee(600L, "审批人");
        verify(changeMapper).updateById(change);
        CrmContractApproval approval = approvalCaptor.getValue();
        assertEquals(1L, approval.getContractId());
        assertEquals(700L, approval.getChangeId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("APPROVE", approval.getApprovalAction());
        assertEquals(600L, approval.getApproverEmployeeId());
        assertEquals("同意变更", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
    }

    @Test
    void rejectChangeRequiresReasonAndTransitionsToRejected()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        CrmContractChange pending = changeHeader(700L, 1L, 2, "PENDING_APPROVAL", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(pending);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(approvalMapper.selectMaxRound(1L, 700L, 1L)).thenReturn(1);
        ArgumentCaptor<CrmContractApproval> approvalCaptor = ArgumentCaptor.forClass(CrmContractApproval.class);
        when(approvalMapper.insert(approvalCaptor.capture())).thenReturn(1);

        ServiceException blank = assertThrows(ServiceException.class,
                () -> service.rejectChange(700L, null, 99L));
        assertEquals("驳回原因不能为空", blank.getMessage());
        verify(changeMapper, never()).updateById(any(CrmContractChange.class));

        CrmContractChangeVO vo = service.rejectChange(700L,
                new CrmContractDtos.RejectRequest(" 金额有误 ", 600L, 3), 99L);
        assertEquals("REJECTED", pending.getChangeStatus());
        assertNull(pending.getApprovedAt());
        assertEquals(99L, pending.getUpdateBy());
        assertEquals("REJECTED", vo.changeStatus());
        verify(employeeValidator).requireActiveEmployee(600L, "审批人");
        verify(changeMapper).updateById(pending);
        CrmContractApproval approval = approvalCaptor.getValue();
        assertEquals(700L, approval.getChangeId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals("REJECT", approval.getApprovalAction());
        assertEquals(600L, approval.getApproverEmployeeId());
        assertEquals("金额有误", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());

        CrmContractChange draft = changeHeader(701L, 1L, 2, "DRAFT", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(701L, 1L)).thenReturn(draft);
        ServiceException notPending = assertThrows(ServiceException.class,
                () -> service.rejectChange(701L, new CrmContractDtos.RejectRequest("驳回", null, 3), 99L));
        assertEquals("仅待审批状态的合同变更单允许驳回", notPending.getMessage());
    }

    @Test
    void changeActionsRejectStaleVersionWrongStatusAndForeignChange()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        CrmContractChange draft = changeHeader(700L, 1L, 2, "DRAFT", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(draft);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.submitChange(700L, new CrmContractDtos.SubmitRequest("提交", 2), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode().intValue());
        assertEquals("合同变更单已被修改，请刷新后重试", stale.getMessage());
        verify(changeMapper, never()).updateById(any(CrmContractChange.class));
        verify(approvalMapper, never()).insert(any(CrmContractApproval.class));

        CrmContractChange approved = changeHeader(702L, 1L, 2, "APPROVED", 1, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(702L, 1L)).thenReturn(approved);
        ServiceException notDraft = assertThrows(ServiceException.class,
                () -> service.submitChange(702L, new CrmContractDtos.SubmitRequest("提交", 3), 99L));
        assertEquals("仅草稿状态的合同变更单允许提交审批", notDraft.getMessage());
        ServiceException notPending = assertThrows(ServiceException.class,
                () -> service.approveChange(702L, new CrmContractDtos.ApproveRequest(null, "同意", 3), 99L));
        assertEquals("仅待审批状态的合同变更单允许审批", notPending.getMessage());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.submitChange(799L, new CrmContractDtos.SubmitRequest("提交", null), 99L));
        assertEquals("合同变更单不存在", missing.getMessage());
    }

    @Test
    void applyChangeUpdatesContractChangeAndItems()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        contract.setVersion(2);
        contract.setContractVersion(2);
        contract.setLastChangeNo(1);
        contract.setOriginalAmount(new BigDecimal("1100.00"));
        contract.setCurrentAmount(new BigDecimal("1100.00"));
        contract.setCurrencyCode("CNY");
        CrmContractItem item300 = contractItem(300L, 1L, 1, "P001", "产品A", "10", "100", "1", "0", "1000.00");
        CrmContractItem item301 = contractItem(301L, 1L, 2, "P002", "产品B", "1", "100", "1", "0", "100.00");
        CrmContractChange change = changeHeader(700L, 1L, 2, "APPROVED", 2, "1100.00", "1250.00");
        change.setVersion(3);
        change.setNewCurrencyCode("USD");
        CrmContractChangeItem updateItem = changeItemUpdate(800L, 700L, 1, item300, "12", "100", "1200.00");
        CrmContractChangeItem removeItem = changeItemRemove(801L, 700L, 2, item301);
        CrmContractChangeItem addItem = changeItemAdd(802L, 700L, 3, "P003", "新产品", "PCS", "2", "25", "50.00",
                LocalDate.of(2027, 1, 20));
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(change);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(contractItemMapper.selectByContractId(1L, 1L)).thenReturn(List.of(item300, item301));
        when(changeItemMapper.selectByChangeId(700L, 1L)).thenReturn(List.of(updateItem, removeItem, addItem));
        when(contractItemMapper.deleteItem(301L, 1L, 1L)).thenReturn(1);
        ArgumentCaptor<CrmContractItem> insertedItemCaptor = ArgumentCaptor.forClass(CrmContractItem.class);
        when(contractItemMapper.insert(insertedItemCaptor.capture())).thenReturn(1);

        CrmContractChangeVO vo = service.applyChange(700L, new CrmContractDtos.ChangeApplyRequest(2, 2, 3), 99L);
        assertDecimal("1250.00", contract.getCurrentAmount());
        assertDecimal("1100.00", contract.getOriginalAmount());
        assertEquals(3, contract.getContractVersion());
        assertEquals(2, contract.getLastChangeNo());
        assertEquals("USD", contract.getCurrencyCode());
        assertEquals(99L, contract.getUpdateBy());
        assertEquals("APPLIED", change.getChangeStatus());
        assertEquals(3, change.getContractVersionAfter());
        assertEquals(99L, change.getAppliedBy());
        assertNotNull(change.getAppliedAt());
        assertEquals(99L, change.getUpdateBy());
        assertEquals("APPLIED", vo.changeStatus());
        verify(contractMapper).updateById(contract);
        verify(changeMapper).updateById(change);
        verify(contractItemMapper).updateById(item300);
        verify(contractItemMapper).deleteItem(301L, 1L, 1L);
        assertDecimal("12", item300.getQuantity());
        assertDecimal("1200.00", item300.getTotalAmount());
        CrmContractItem added = insertedItemCaptor.getValue();
        assertEquals(3, added.getLineNo());
        assertEquals("P003", added.getProductCode());
        assertDecimal("50.00", added.getTotalAmount());
        assertEquals("0", added.getDelFlag());
        assertDecimal("2", added.getQuantity());
    }

    @Test
    void applyChangeRejectsDuplicateApplyAndNonApprovedStatus()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        contract.setContractVersion(2);
        CrmContractChange applied = changeHeader(700L, 1L, 2, "APPLIED", 2, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(applied);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.applyChange(700L, null, 99L));
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode().intValue());
        assertEquals("合同变更单已应用，不能重复应用", duplicate.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
        verify(changeMapper, never()).updateById(any(CrmContractChange.class));

        CrmContractChange draft = changeHeader(701L, 1L, 2, "DRAFT", 2, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(701L, 1L)).thenReturn(draft);
        ServiceException notApproved = assertThrows(ServiceException.class,
                () -> service.applyChange(701L, null, 99L));
        assertEquals("仅已批准的合同变更单允许应用", notApproved.getMessage());
    }

    @Test
    void applyChangeRejectsInvalidContractStatusAndStaleContractVersion()
    {
        CrmContract draft = baseContract(1L, "DRAFT");
        draft.setContractVersion(2);
        CrmContractChange change = changeHeader(700L, 1L, 2, "APPROVED", 2, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(change);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(draft);
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.applyChange(700L, null, 99L));
        assertEquals("当前合同状态不允许应用变更", statusEx.getMessage());

        CrmContract active = baseContract(2L, "ACTIVE");
        active.setContractVersion(3);
        CrmContractChange staleChange = changeHeader(701L, 2L, 3, "APPROVED", 2, "1000.00", "1100.00");
        when(changeMapper.selectForUpdate(701L, 1L)).thenReturn(staleChange);
        when(contractMapper.selectForUpdate(2L, 1L)).thenReturn(active);
        ServiceException versionEx = assertThrows(ServiceException.class,
                () -> service.applyChange(701L, new CrmContractDtos.ChangeApplyRequest(null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, versionEx.getCode().intValue());
        assertEquals("合同版本已发生变化，请刷新后重新提交变更", versionEx.getMessage());
        verify(contractMapper, never()).updateById(any(CrmContract.class));
        verify(changeMapper, never()).updateById(any(CrmContractChange.class));
    }

    @Test
    void applyChangeRejectsOptimisticUpdateZeroRows()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        contract.setVersion(1);
        contract.setContractVersion(1);
        contract.setLastChangeNo(0);
        CrmContractChange change = changeHeader(700L, 1L, 1, "APPROVED", 1, "1000.00", "100.00");
        CrmContractChangeItem addItem = changeItemAdd(800L, 700L, 1, "P003", "新产品", "PCS", "1", "100", "100.00",
                null);
        when(changeMapper.selectForUpdate(700L, 1L)).thenReturn(change);
        when(contractMapper.selectForUpdate(1L, 1L)).thenReturn(contract);
        when(contractItemMapper.selectByContractId(1L, 1L)).thenReturn(List.of());
        when(changeItemMapper.selectByChangeId(700L, 1L)).thenReturn(List.of(addItem));
        when(contractMapper.updateById(any(CrmContract.class))).thenReturn(0);

        ServiceException e = assertThrows(ServiceException.class, () -> service.applyChange(700L, null, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode().intValue());
        assertEquals("合同已被他人修改或删除，请刷新后重试", e.getMessage());
        verify(changeMapper, never()).updateById(any(CrmContractChange.class));
    }

    @Test
    void listChangesReturnsHistoryWithItems()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        when(contractMapper.selectById(1L)).thenReturn(contract);
        CrmContractChange change = changeHeader(700L, 1L, 1, "APPLIED", 1, "1000.00", "1100.00");
        CrmContractChangeItem item = changeItemAdd(800L, 700L, 1, "P003", "新产品", "PCS", "1", "100", "100.00", null);
        when(changeMapper.selectByContractId(1L, 1L)).thenReturn(List.of(change));
        when(changeItemMapper.selectByChangeId(700L, 1L)).thenReturn(List.of(item));

        List<CrmContractChangeVO> changes = service.listChanges(1L);
        assertEquals(1, changes.size());
        assertEquals("CRM-CC-202612-000001", changes.get(0).changeNo());
        assertEquals(1, changes.get(0).items().size());
        assertEquals("ADD", changes.get(0).items().get(0).changeAction());
        verify(dataScopeSupport).assertAccessible(1L, 20L, 500L, "crm:contract:list");
    }

    @Test
    void getDetailIncludesItemsApprovalsChangesAndSourceQuote()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        contract.setSourceQuoteId(500L);
        contract.setSourceQuoteVersionId(900L);
        when(contractMapper.selectById(1L)).thenReturn(contract);
        when(contractItemMapper.selectByContractId(1L, 1L)).thenReturn(List.of(
                contractItem(300L, 1L, 1, "P001", "产品A", "10", "100", "1", "0", "1000.00")));
        when(approvalMapper.selectByContractId(1L, 1L)).thenReturn(List.of(
                approval(1L, 1L, null, 1, "APPROVE", "同意")));
        when(changeMapper.selectByContractId(1L, 1L)).thenReturn(List.of(
                changeHeader(700L, 1L, 1, "APPLIED", 1, "1000.00", "1100.00")));
        when(quoteMapper.selectQuoteVersion(900L, 1L)).thenReturn(quoteVersion(900L, 500L, "CONFIRMED", "1500.00"));
        when(quoteMapper.sumOccupiedContractAmount(900L, 1L)).thenReturn(new BigDecimal("500.00"));

        CrmContractDetailVO detail = service.get(1L);
        assertEquals("CRM-CT-202612-000001", detail.contractNo());
        assertEquals(1, detail.items().size());
        assertEquals("P001", detail.items().get(0).productCode());
        assertEquals(1, detail.approvals().size());
        assertEquals("APPROVE", detail.approvals().get(0).approvalAction());
        assertEquals(1, detail.changes().size());
        assertEquals("CRM-CC-202612-000001", detail.changes().get(0).changeNo());
        assertNotNull(detail.sourceQuoteVersion());
        assertEquals(900L, detail.sourceQuoteVersion().quoteVersionId());
        assertDecimal("1500.00", detail.sourceQuoteVersion().totalAmount());
        assertDecimal("500.00", detail.sourceQuoteVersion().occupiedAmount());
        assertDecimal("1000.00", detail.sourceQuoteVersion().remainingAmount());
        verify(dataScopeSupport).assertAccessible(1L, 20L, 500L, "crm:contract:list");
    }

    @Test
    void getDetailRejectsUnauthorizedSingleRecord()
    {
        CrmContract contract = baseContract(1L, "ACTIVE");
        when(contractMapper.selectById(1L)).thenReturn(contract);
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN)).when(dataScopeSupport)
                .assertAccessible(1L, 20L, 500L, "crm:contract:list");

        ServiceException e = assertThrows(ServiceException.class, () -> service.get(1L));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode().intValue());
        assertEquals("无权访问该数据", e.getMessage());
        verify(dataScopeSupport).assertAccessible(1L, 20L, 500L, "crm:contract:list");
    }

    @Test
    void pageAppliesDataScopeAndMapsRecords()
    {
        CrmContractDtos.Query query = new CrmContractDtos.Query();
        query.setContractStatus("ACTIVE");
        CrmContract contract = baseContract(1L, "ACTIVE");
        Page<CrmContract> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(contract));
        when(contractMapper.selectContractPage(any(), eq(query), eq(1L))).thenReturn(result);

        IPage<CrmContractVO> page = service.page(new Page<>(1, 10), query);
        assertEquals(1, page.getTotal());
        assertEquals(1, page.getRecords().size());
        assertEquals("CRM-CT-202612-000001", page.getRecords().get(0).contractNo());
        assertEquals("ACTIVE", page.getRecords().get(0).contractStatus());
        verify(dataScopeSupport).applyListScope(query, "c", "crm:contract:list");
        verify(contractMapper).selectContractPage(any(), eq(query), eq(1L));
    }

    @Test
    void quoteVersionAvailabilityComputesRemainingAmount()
    {
        when(quoteMapper.selectQuoteVersion(900L, 1L)).thenReturn(quoteVersion(900L, 500L, "CONFIRMED", "1500.00"));
        when(quoteMapper.sumOccupiedContractAmount(900L, 1L)).thenReturn(new BigDecimal("500.00"));

        CrmContractQuoteVersionVO vo = service.getQuoteVersionAvailability(900L);
        assertEquals(900L, vo.quoteVersionId());
        assertEquals(500L, vo.quoteId());
        assertEquals("CRM-QT-202612-000001", vo.quoteNo());
        assertEquals("CONFIRMED", vo.versionStatus());
        assertDecimal("1500.00", vo.totalAmount());
        assertDecimal("500.00", vo.occupiedAmount());
        assertDecimal("1000.00", vo.remainingAmount());
    }

    @Test
    void lineOptionsRejectsMissingCustomerId()
    {
        ServiceException e = assertThrows(ServiceException.class, () -> service.lineOptions(null, null));
        assertEquals("客户ID不能为空", e.getMessage());
        verify(contractMapper, never()).selectLineOptions(any(), any(), any());
    }

    @Test
    void lineOptionsAppliesDataScopeComputesAvailabilityAndFiltersExhausted()
    {
        CrmContractLineOptionVO available = lineOption(9001L, "10", "113", "1", "13");
        CrmContractLineOptionVO exhausted = lineOption(9002L, "5", "50", "0", "13");
        CrmContractLineOptionVO untaxed = lineOption(9003L, "3", "20.5", "0", "13");
        when(contractMapper.selectLineOptions(any(CrmContractDtos.Query.class), eq(5L), eq(1L)))
                .thenReturn(List.of(available, exhausted, untaxed));
        when(contractMapper.sumOrderedQty(9001L)).thenReturn(new BigDecimal("2.5"));
        when(contractMapper.sumOrderedQty(9002L)).thenReturn(new BigDecimal("5"));
        when(contractMapper.sumOrderedQty(9003L)).thenReturn(BigDecimal.ZERO);

        List<CrmContractLineOptionVO> result = service.lineOptions(10L, 5L);

        ArgumentCaptor<CrmContractDtos.Query> captor = ArgumentCaptor.forClass(CrmContractDtos.Query.class);
        verify(dataScopeSupport).applyListScope(captor.capture(), eq("c"), eq("crm:contract:list"));
        assertEquals(10L, captor.getValue().getCustomerId());
        assertEquals(2, result.size());
        assertEquals(9001L, result.get(0).getId());
        assertDecimal("2.5", result.get(0).getOccupiedQty());
        assertDecimal("7.5", result.get(0).getAvailableQty());
        assertDecimal("100", result.get(0).getUnitPriceExclTax());
        assertEquals(9003L, result.get(1).getId());
        assertDecimal("20.5", result.get(1).getUnitPriceExclTax());
    }

    private static CrmContractLineOptionVO lineOption(Long id, String qty, String price, String taxIncluded,
            String taxRate)
    {
        CrmContractLineOptionVO option = new CrmContractLineOptionVO();
        option.setId(id);
        option.setContractQty(new BigDecimal(qty));
        option.setContractPrice(new BigDecimal(price));
        option.setIsTaxIncluded(taxIncluded);
        option.setTaxRate(new BigDecimal(taxRate));
        return option;
    }

    private void assertDecimal(String expected, BigDecimal actual)
    {
        assertNotNull(actual, "decimal value should not be null");
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    private CrmCustomer customer(Long id, Long companyId, String name, String taxpayerNo)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(companyId);
        customer.setCustomerName(name);
        customer.setTaxpayerNo(taxpayerNo);
        customer.setDelFlag("0");
        return customer;
    }

    private CrmCustomerContact contact(Long id, Long customerId, Long companyId, String name)
    {
        CrmCustomerContact contact = new CrmCustomerContact();
        contact.setId(id);
        contact.setCustomerId(customerId);
        contact.setCompanyId(companyId);
        contact.setContactName(name);
        contact.setDelFlag("0");
        return contact;
    }

    private CrmContract baseContract(Long id, String status)
    {
        CrmContract contract = new CrmContract();
        contract.setId(id);
        contract.setContractNo("CRM-CT-202612-000001");
        contract.setContractName("测试合同");
        contract.setContractType("SALES");
        contract.setCompanyId(1L);
        contract.setDeptId(20L);
        contract.setOwnerEmployeeId(500L);
        contract.setCustomerId(10L);
        contract.setCustomerNameSnapshot("测试客户");
        contract.setCurrencyCode("CNY");
        contract.setTaxIncluded(0);
        contract.setOriginalAmount(new BigDecimal("1000.00"));
        contract.setCurrentAmount(new BigDecimal("1000.00"));
        contract.setContractVersion(1);
        contract.setContractStatus(status);
        contract.setLastChangeNo(0);
        contract.setVersion(1);
        contract.setDelFlag("0");
        contract.setCreateBy(99L);
        contract.setUpdateBy(99L);
        return contract;
    }

    private CrmContractItem contractItem(Long id, Long contractId, int lineNo, String code, String name,
            String quantity, String unitPrice, String discountRate, String taxRate, String totalAmount)
    {
        CrmContractItem item = new CrmContractItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setContractId(contractId);
        item.setLineNo(lineNo);
        item.setSourceQuoteItemId(500L + lineNo);
        item.setProductId(100L + lineNo);
        item.setProductCode(code);
        item.setProductName(name);
        item.setUnitCode("PCS");
        item.setQuantity(new BigDecimal(quantity));
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.setDiscountRate(new BigDecimal(discountRate));
        item.setTaxRate(new BigDecimal(taxRate));
        BigDecimal total = new BigDecimal(totalAmount);
        item.setTotalAmount(total);
        item.setUntaxedAmount(total);
        item.setTaxAmount(BigDecimal.ZERO);
        item.setDiscountAmount(BigDecimal.ZERO);
        item.setDeliveryDate(LocalDate.of(2027, 1, 10));
        item.setRemarks("原备注");
        item.setDelFlag("0");
        item.setCreateBy(99L);
        item.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        item.setUpdateBy(99L);
        item.setUpdateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        return item;
    }

    private CrmContractApproval approval(Long id, Long contractId, Long changeId, int round, String action,
            String comment)
    {
        CrmContractApproval approval = new CrmContractApproval();
        approval.setId(id);
        approval.setCompanyId(1L);
        approval.setContractId(contractId);
        approval.setChangeId(changeId);
        approval.setApprovalRound(round);
        approval.setApprovalAction(action);
        approval.setApprovalLevel(1);
        approval.setApprovalComment(comment);
        approval.setApprovalAt(LocalDateTime.of(2026, 12, 23, 10, 0));
        approval.setCreateBy(99L);
        approval.setDelFlag("0");
        return approval;
    }

    private CrmContractChange changeHeader(Long id, Long contractId, int seq, String status, int versionBefore,
            String oldAmount, String newAmount)
    {
        CrmContractChange change = new CrmContractChange();
        change.setId(id);
        change.setCompanyId(1L);
        change.setChangeNo("CRM-CC-202612-000001");
        change.setContractId(contractId);
        change.setChangeSeq(seq);
        change.setChangeType("QUANTITY");
        change.setChangeTitle("变更标题");
        change.setChangeReason("变更原因");
        change.setContractVersionBefore(versionBefore);
        change.setOldAmount(new BigDecimal(oldAmount));
        change.setNewAmount(new BigDecimal(newAmount));
        change.setOldCurrencyCode("CNY");
        change.setNewCurrencyCode("CNY");
        change.setChangeStatus(status);
        change.setVersion(3);
        change.setDelFlag("0");
        change.setCreateBy(99L);
        change.setUpdateBy(99L);
        return change;
    }

    private CrmContractChangeItem changeItemUpdate(Long id, Long changeId, int lineNo, CrmContractItem old,
            String newQuantity, String newUnitPrice, String newTotalAmount)
    {
        CrmContractChangeItem item = new CrmContractChangeItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setChangeId(changeId);
        item.setContractItemId(old.getId());
        item.setChangeAction("UPDATE");
        item.setLineNo(lineNo);
        copyOldSnapshot(item, old);
        item.setNewProductId(old.getProductId());
        item.setNewProductCode(old.getProductCode());
        item.setNewProductName(old.getProductName());
        item.setNewSpecification(old.getSpecification());
        item.setNewUnitCode(old.getUnitCode());
        item.setNewQuantity(new BigDecimal(newQuantity));
        item.setNewUnitPrice(new BigDecimal(newUnitPrice));
        item.setNewDiscountRate(new BigDecimal("1"));
        item.setNewTaxRate(BigDecimal.ZERO);
        item.setNewTotalAmount(new BigDecimal(newTotalAmount));
        item.setNewDeliveryDate(old.getDeliveryDate());
        item.setDelFlag("0");
        item.setCreateBy(99L);
        return item;
    }

    private CrmContractChangeItem changeItemRemove(Long id, Long changeId, int lineNo, CrmContractItem old)
    {
        CrmContractChangeItem item = new CrmContractChangeItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setChangeId(changeId);
        item.setContractItemId(old.getId());
        item.setChangeAction("REMOVE");
        item.setLineNo(lineNo);
        copyOldSnapshot(item, old);
        item.setDelFlag("0");
        item.setCreateBy(99L);
        return item;
    }

    private void copyOldSnapshot(CrmContractChangeItem item, CrmContractItem old)
    {
        item.setOldProductId(old.getProductId());
        item.setOldProductCode(old.getProductCode());
        item.setOldProductName(old.getProductName());
        item.setOldSpecification(old.getSpecification());
        item.setOldUnitCode(old.getUnitCode());
        item.setOldQuantity(old.getQuantity());
        item.setOldUnitPrice(old.getUnitPrice());
        item.setOldDiscountRate(old.getDiscountRate());
        item.setOldDiscountAmount(old.getDiscountAmount());
        item.setOldTaxRate(old.getTaxRate());
        item.setOldUntaxedAmount(old.getUntaxedAmount());
        item.setOldTaxAmount(old.getTaxAmount());
        item.setOldTotalAmount(old.getTotalAmount());
        item.setOldDeliveryDate(old.getDeliveryDate());
    }

    private CrmContractChangeItem changeItemAdd(Long id, Long changeId, int lineNo, String code, String name,
            String unitCode, String quantity, String unitPrice, String totalAmount, LocalDate deliveryDate)
    {
        CrmContractChangeItem item = new CrmContractChangeItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setChangeId(changeId);
        item.setContractItemId(null);
        item.setChangeAction("ADD");
        item.setLineNo(lineNo);
        item.setNewProductCode(code);
        item.setNewProductName(name);
        item.setNewUnitCode(unitCode);
        item.setNewQuantity(new BigDecimal(quantity));
        item.setNewUnitPrice(new BigDecimal(unitPrice));
        item.setNewDiscountRate(new BigDecimal("1"));
        item.setNewTaxRate(BigDecimal.ZERO);
        item.setNewTotalAmount(new BigDecimal(totalAmount));
        item.setNewDeliveryDate(deliveryDate);
        item.setDelFlag("0");
        item.setCreateBy(99L);
        return item;
    }

    private CrmContractDtos.ContractItemRequest itemRequest(int lineNo, String code, String name, String unitCode,
            String quantity, String unitPrice, String discountRate, String taxRate)
    {
        CrmContractDtos.ContractItemRequest item = new CrmContractDtos.ContractItemRequest();
        item.setLineNo(lineNo);
        item.setProductId(100L + lineNo);
        item.setProductCode(code);
        item.setProductName(name);
        item.setUnitCode(unitCode);
        item.setQuantity(new BigDecimal(quantity));
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.setDiscountRate(new BigDecimal(discountRate));
        item.setTaxRate(new BigDecimal(taxRate));
        return item;
    }

    private CrmContractDtos.UpdateRequest updateRequest(Integer version)
    {
        CrmContractDtos.UpdateRequest request = new CrmContractDtos.UpdateRequest();
        request.setVersion(version);
        request.setCustomerId(10L);
        request.setSourceQuoteId(500L);
        request.setSourceQuoteVersionId(900L);
        request.setContractName("修改后合同");
        request.setContractType("SALES");
        request.setDeptId(20L);
        request.setOwnerEmployeeId(500L);
        request.setCurrencyCode("CNY");
        request.setTaxIncluded(0);
        request.setPaymentTerms("月结30天");
        request.setItems(new ArrayList<>(List.of(
                itemRequest(1, "P001", "修改产品", "PCS", "2", "100", "1", "0"))));
        return request;
    }

    private CrmQuoteVersionRow quoteVersion(Long versionId, Long quoteId, String status, String totalAmount)
    {
        CrmQuoteVersionRow row = new CrmQuoteVersionRow();
        row.setId(versionId);
        row.setCompanyId(1L);
        row.setQuoteId(quoteId);
        row.setVersionNo(1);
        row.setVersionCode("QT-V1");
        row.setCurrencyCode("CNY");
        row.setTaxIncluded(0);
        row.setTotalAmount(new BigDecimal(totalAmount));
        row.setDeliveryDate(LocalDate.of(2027, 1, 15));
        row.setCustomerNameSnapshot("报价客户快照");
        row.setContactNameSnapshot("报价联系人快照");
        row.setPaymentTerms("月结30天");
        row.setVersionStatus(status);
        row.setQuoteCustomerId(10L);
        row.setQuoteOwnerEmployeeId(550L);
        row.setQuoteDeptId(20L);
        row.setQuoteNo("CRM-QT-202612-000001");
        row.setQuoteStatus("ACTIVE");
        return row;
    }

    private CrmQuoteItemRow quoteItem(Long id, Long versionId, int lineNo, String code, String name,
            String quantity, String unitPrice, String discountRate, String taxRate)
    {
        CrmQuoteItemRow row = new CrmQuoteItemRow();
        row.setId(id);
        row.setCompanyId(1L);
        row.setQuoteId(500L);
        row.setQuoteVersionId(versionId);
        row.setLineNo(lineNo);
        row.setSortOrder(lineNo);
        row.setProductId(100L + lineNo);
        row.setProductCode(code);
        row.setProductName(name);
        row.setUnitCode("PCS");
        row.setQuantity(new BigDecimal(quantity));
        row.setUnitPrice(new BigDecimal(unitPrice));
        row.setDiscountRate(new BigDecimal(discountRate));
        row.setTaxRate(new BigDecimal(taxRate));
        return row;
    }
}
