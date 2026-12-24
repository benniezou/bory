package com.bory.crm.quote.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.quote.CrmQuoteConstants;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.domain.CrmQuoteApproval;
import com.bory.crm.quote.domain.CrmQuoteItem;
import com.bory.crm.quote.domain.CrmQuoteVersion;
import com.bory.crm.quote.dto.CrmQuoteDtos;
import com.bory.crm.quote.mapper.CrmQuoteApprovalMapper;
import com.bory.crm.quote.mapper.CrmQuoteItemMapper;
import com.bory.crm.quote.mapper.CrmQuoteMapper;
import com.bory.crm.quote.mapper.CrmQuoteVersionMapper;
import com.bory.crm.quote.vo.CrmQuoteConvertibleVO;
import com.bory.crm.quote.vo.CrmQuoteDetailVO;
import com.bory.crm.quote.vo.CrmQuoteSourceContractVO;
import com.bory.crm.quote.vo.CrmQuoteVO;
import com.bory.crm.quote.vo.CrmQuoteVersionVO;

class CrmQuoteServiceImplTest
{
    private CrmQuoteMapper quoteMapper;
    private CrmQuoteVersionMapper versionMapper;
    private CrmQuoteItemMapper itemMapper;
    private CrmQuoteApprovalMapper approvalMapper;
    private CrmCustomerMapper customerMapper;
    private CrmCustomerContactMapper contactMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmQuoteServiceImpl service;

    @BeforeEach
    void setUp()
    {
        quoteMapper = mock(CrmQuoteMapper.class);
        versionMapper = mock(CrmQuoteVersionMapper.class);
        itemMapper = mock(CrmQuoteItemMapper.class);
        approvalMapper = mock(CrmQuoteApprovalMapper.class);
        customerMapper = mock(CrmCustomerMapper.class);
        contactMapper = mock(CrmCustomerContactMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq(CrmQuoteConstants.RULE_QUOTE_NO), anyLong()))
                .thenReturn("CRM-QT-202612-000001");
        when(numberService.next(eq(CrmQuoteConstants.RULE_QUOTE_VERSION), anyLong()))
                .thenReturn("CRM-QV-202612-000001");
        when(quoteMapper.insert(any(CrmQuote.class))).thenReturn(1);
        when(versionMapper.insert(any(CrmQuoteVersion.class))).thenReturn(1);
        when(itemMapper.insert(any(CrmQuoteItem.class))).thenReturn(1);
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenReturn(1);
        when(quoteMapper.updateById(any(CrmQuote.class))).thenReturn(1);
        when(versionMapper.updateById(any(CrmQuoteVersion.class))).thenReturn(1);
        when(itemMapper.deleteByVersionId(anyLong(), anyLong())).thenReturn(1);
        service = new CrmQuoteServiceImpl(quoteMapper, versionMapper, itemMapper, approvalMapper,
                customerMapper, contactMapper, companyContext, dataScopeSupport, employeeValidator, numberService);
    }

    // ==================== 新建报价 ====================

    @Test
    void createQuoteRecalculatesAmountsGeneratesNumbersAndAuditDefaults()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(contactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        AtomicReference<CrmQuote> insertedQuote = new AtomicReference<>();
        when(quoteMapper.insert(any(CrmQuote.class))).thenAnswer(inv -> {
            insertedQuote.set(inv.getArgument(0));
            return 1;
        });
        AtomicReference<CrmQuoteVersion> insertedVersion = new AtomicReference<>();
        when(versionMapper.insert(any(CrmQuoteVersion.class))).thenAnswer(inv -> {
            insertedVersion.set(inv.getArgument(0));
            return 1;
        });
        ArgumentCaptor<CrmQuoteItem> itemCaptor = ArgumentCaptor.forClass(CrmQuoteItem.class);

        CrmQuoteDtos.CreateRequest request = createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(
                        itemInput(1, "P001", "100", "10", "0.9", "0.13"),
                        itemInput(2, "P002", "2", "50", null, "0.1")));

        CrmQuoteDetailVO detail = service.create(request, 99L);

        CrmQuote quote = insertedQuote.get();
        assertNotNull(quote.getId());
        assertEquals(1L, quote.getCompanyId());
        assertEquals("CRM-QT-202612-000001", quote.getQuoteNo());
        assertEquals(100L, quote.getDeptId());
        assertEquals(500L, quote.getOwnerEmployeeId());
        assertEquals(10L, quote.getCustomerId());
        assertEquals(70L, quote.getContactId());
        assertEquals(1, quote.getCurrentVersionNo());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_DRAFT, quote.getQuoteStatus());
        assertNull(quote.getSourceActivityId());
        assertNull(quote.getConvertContractTime());
        assertEquals("报价备注", quote.getRemarks());
        assertEquals(1, quote.getVersion());
        assertEquals(99L, quote.getCreateBy());
        assertEquals(99L, quote.getUpdateBy());
        assertNotNull(quote.getCreateTime());
        assertNotNull(quote.getUpdateTime());
        assertEquals("0", quote.getDelFlag());

        CrmQuoteVersion version = insertedVersion.get();
        assertNotNull(version.getId());
        assertEquals(1L, version.getCompanyId());
        assertEquals(quote.getId(), version.getQuoteId());
        assertEquals(1, version.getVersionNo());
        assertEquals("CRM-QV-202612-000001", version.getVersionCode());
        assertEquals("CNY", version.getCurrencyCode());
        assertEquals(new BigDecimal("7.2000000000"), version.getExchangeRate());
        assertEquals(0, version.getTaxIncluded());
        assertEquals(new BigDecimal("1100.000000"), version.getSubtotalAmount());
        assertEquals(new BigDecimal("100.000000"), version.getDiscountAmount());
        assertEquals(new BigDecimal("1000.000000"), version.getUntaxedAmount());
        assertEquals(new BigDecimal("127.000000"), version.getTaxAmount());
        assertEquals(new BigDecimal("1127.000000"), version.getTotalAmount());
        assertEquals(LocalDate.of(2026, 12, 1), version.getValidFrom());
        assertEquals(LocalDate.of(2027, 6, 30), version.getValidUntil());
        assertEquals("客户10", version.getCustomerNameSnapshot());
        assertEquals("联系人70", version.getContactNameSnapshot());
        assertEquals("13800000000", version.getContactPhoneSnapshot());
        assertEquals("contact70@example.com", version.getContactEmailSnapshot());
        assertEquals("上海市浦东新区", version.getShippingAddressSnapshot());
        assertEquals("月结30天", version.getPaymentTerms());
        assertEquals("送货上门", version.getDeliveryTerms());
        assertEquals(LocalDate.of(2027, 1, 15), version.getDeliveryDate());
        assertEquals("一年质保", version.getWarrantyTerms());
        assertEquals("其他条款", version.getOtherTerms());
        assertEquals(3001L, version.getQuoteFileId());
        assertEquals("EMAIL", version.getSendMethod());
        assertEquals("邮件发送", version.getSendRemark());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_NOT_SENT, version.getCustomerFeedback());
        assertEquals(CrmQuoteConstants.APPROVAL_STATUS_NOT_REQUIRED, version.getApprovalStatus());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, version.getVersionStatus());
        assertNull(version.getSubmittedAt());
        assertNull(version.getApprovedAt());
        assertNull(version.getSentAt());
        assertNull(version.getConfirmedAt());
        assertEquals("首次报价", version.getRevisionReason());
        assertNull(version.getCustomerFeedbackRemark());
        assertEquals(1, version.getVersion());
        assertEquals(99L, version.getCreateBy());
        assertEquals(99L, version.getUpdateBy());
        assertEquals("0", version.getDelFlag());

        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        List<CrmQuoteItem> items = itemCaptor.getAllValues();
        CrmQuoteItem first = items.get(0);
        assertEquals(1, first.getLineNo());
        assertEquals(1, first.getSortOrder());
        assertEquals(1L, first.getCompanyId());
        assertEquals(quote.getId(), first.getQuoteId());
        assertEquals(version.getId(), first.getQuoteVersionId());
        assertEquals("P001", first.getProductCode());
        assertEquals("产品1", first.getProductName());
        assertEquals("规格1", first.getSpecification());
        assertEquals("台", first.getUnitCode());
        assertEquals(new BigDecimal("100.000000"), first.getQuantity());
        assertEquals(new BigDecimal("10.000000"), first.getUnitPrice());
        assertEquals(new BigDecimal("0.900000"), first.getDiscountRate());
        assertEquals(new BigDecimal("100.000000"), first.getDiscountAmount());
        assertEquals(new BigDecimal("0.130000"), first.getTaxRate());
        assertEquals(new BigDecimal("900.000000"), first.getUntaxedAmount());
        assertEquals(new BigDecimal("117.000000"), first.getTaxAmount());
        assertEquals(new BigDecimal("1017.000000"), first.getTotalAmount());
        assertEquals("明细备注", first.getRemarks());
        assertEquals(99L, first.getCreateBy());
        assertEquals(99L, first.getUpdateBy());
        assertEquals("0", first.getDelFlag());
        CrmQuoteItem second = items.get(1);
        assertEquals(2, second.getLineNo());
        assertEquals(2, second.getSortOrder());
        assertEquals(new BigDecimal("1.000000"), second.getDiscountRate());
        assertEquals(new BigDecimal("0.000000"), second.getDiscountAmount());
        assertEquals(new BigDecimal("100.000000"), second.getUntaxedAmount());
        assertEquals(new BigDecimal("10.000000"), second.getTaxAmount());
        assertEquals(new BigDecimal("110.000000"), second.getTotalAmount());

        assertEquals("CRM-QT-202612-000001", detail.quote().quoteNo());
        assertEquals("客户10", detail.quote().customerName());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, detail.currentVersion().versionStatus());
        assertEquals(2, detail.currentVersion().items().size());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, detail.selectedVersion().versionStatus());
        assertTrue(detail.approvals().isEmpty());
        verify(employeeValidator).requireActiveEmployee(500L, "报价负责人");
        verify(numberService).next(eq(CrmQuoteConstants.RULE_QUOTE_NO), eq(quote.getId()));
        verify(numberService).next(eq(CrmQuoteConstants.RULE_QUOTE_VERSION), eq(version.getId()));
    }

    @Test
    void createQuoteTaxIncludedCalculatesUntaxedFromGross()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        AtomicReference<CrmQuoteVersion> insertedVersion = new AtomicReference<>();
        when(versionMapper.insert(any(CrmQuoteVersion.class))).thenAnswer(inv -> {
            insertedVersion.set(inv.getArgument(0));
            return 1;
        });
        ArgumentCaptor<CrmQuoteItem> itemCaptor = ArgumentCaptor.forClass(CrmQuoteItem.class);

        CrmQuoteDtos.CreateRequest request = createRequest(10L, null, 500L, 1, " usd ",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(
                        itemInput(1, "P001", "1", "100", null, "0.13"),
                        itemInput(2, "P002", "2", "113", "0.9", "0.13")));

        service.create(request, 99L);

        CrmQuoteVersion version = insertedVersion.get();
        assertEquals("USD", version.getCurrencyCode());
        assertEquals(1, version.getTaxIncluded());
        assertEquals(new BigDecimal("326.000000"), version.getSubtotalAmount());
        assertEquals(new BigDecimal("22.600000"), version.getDiscountAmount());
        assertEquals(new BigDecimal("268.495575"), version.getUntaxedAmount());
        assertEquals(new BigDecimal("34.904425"), version.getTaxAmount());
        assertEquals(new BigDecimal("303.400000"), version.getTotalAmount());
        assertNull(version.getContactNameSnapshot());
        assertNull(version.getContactPhoneSnapshot());
        assertNull(version.getContactEmailSnapshot());

        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        CrmQuoteItem first = itemCaptor.getAllValues().get(0);
        assertEquals(new BigDecimal("100.000000"), first.getTotalAmount());
        assertEquals(new BigDecimal("88.495575"), first.getUntaxedAmount());
        assertEquals(new BigDecimal("11.504425"), first.getTaxAmount());
        CrmQuoteItem second = itemCaptor.getAllValues().get(1);
        assertEquals(new BigDecimal("2.000000"), second.getQuantity());
        assertEquals(new BigDecimal("113.000000"), second.getUnitPrice());
        assertEquals(new BigDecimal("0.900000"), second.getDiscountRate());
        assertEquals(new BigDecimal("22.600000"), second.getDiscountAmount());
        assertEquals(new BigDecimal("180.000000"), second.getUntaxedAmount());
        assertEquals(new BigDecimal("23.400000"), second.getTaxAmount());
        assertEquals(new BigDecimal("203.400000"), second.getTotalAmount());
    }

    @Test
    void createQuoteRejectsInvalidItemsAndFields()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(contactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));

        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30), List.of()), 99L), "报价明细不能为空");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "0", "10", null, "0.13"))), 99L), "报价数量必须大于0");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "-1", null, "0.13"))), 99L), "报价单价不能为负数");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", "1.2", "0.13"))), 99L), "折扣系数必须在0到1之间");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "-0.1"))), 99L), "税率必须在0到1之间");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"),
                        itemInput(3, "P002", "1", "10", null, "0.13"))), 99L), "明细行号必须从1开始连续");
        CrmQuoteDtos.ItemInput blankCode = new CrmQuoteDtos.ItemInput(1, null, null, "  ", "产品", null,
                "台", BigDecimal.ONE, BigDecimal.TEN, null, null, null);
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30), List.of(blankCode)), 99L), "产品编码不能为空");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 2, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "含税标识仅支持0或1");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2027, 1, 1), LocalDate.of(2026, 12, 1),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "报价有效截止日期不能早于生效日期");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "  ",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "币种不能为空");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30), "SMS",
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "发送方式不合法");
        CrmQuoteDtos.CreateRequest negativeRate = new CrmQuoteDtos.CreateRequest(10L, 70L, 500L, 100L, null,
                "CNY", new BigDecimal("-1"), 0, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                null, null, null, null, null, null, null, null, null, null, null,
                List.of(itemInput(1, "P001", "1", "10", null, "0.13")));
        assertServiceMessage(() -> service.create(negativeRate, 99L), "汇率不能为负数");

        verify(quoteMapper, never()).insert(any(CrmQuote.class));
        verify(versionMapper, never()).insert(any(CrmQuoteVersion.class));
        verify(itemMapper, never()).insert(any(CrmQuoteItem.class));
    }

    @Test
    void createQuoteRejectsMissingOwnerForeignCustomerAndInvalidContact()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, null, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "报价负责人不能为空");

        doThrow(new ServiceException("报价负责人不存在或已离职"))
                .when(employeeValidator).requireActiveEmployee(501L, "报价负责人");
        assertServiceMessage(() -> service.create(createRequest(10L, 70L, 501L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "报价负责人不存在或已离职");

        when(customerMapper.selectById(11L)).thenReturn(customer(11L, 2L));
        assertServiceMessage(() -> service.create(createRequest(11L, null, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "客户不存在");
        when(customerMapper.selectById(12L)).thenReturn(null);
        assertServiceMessage(() -> service.create(createRequest(12L, null, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "客户不存在");

        when(contactMapper.selectById(71L)).thenReturn(contact(71L, 11L, 1L));
        assertServiceMessage(() -> service.create(createRequest(10L, 71L, 500L, 0, "CNY",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30),
                List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L), "联系人不存在或不属于该客户");

        verify(quoteMapper, never()).insert(any(CrmQuote.class));
    }

    // ==================== 新建版本 ====================

    @Test
    void createVersionLocksQuoteIncrementsVersionNoAndCopiesItems()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion source = version(20L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        source.setContactNameSnapshot("联系人A");
        source.setContactPhoneSnapshot("13900000000");
        source.setContactEmailSnapshot("a@example.com");
        when(quoteMapper.selectForUpdate(11L, 1L)).thenReturn(quote);
        when(versionMapper.selectByQuoteAndNo(11L, 2, 1L)).thenReturn(source);
        when(itemMapper.selectList(any())).thenReturn(List.of(sourceItem(30L, 11L, 20L)));
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        AtomicReference<CrmQuoteVersion> insertedVersion = new AtomicReference<>();
        when(versionMapper.insert(any(CrmQuoteVersion.class))).thenAnswer(inv -> {
            insertedVersion.set(inv.getArgument(0));
            return 1;
        });
        ArgumentCaptor<CrmQuoteItem> itemCaptor = ArgumentCaptor.forClass(CrmQuoteItem.class);

        CrmQuoteVersionVO vo = service.createVersion(11L,
                versionCreateRequest(" 调价 ", null), 99L);

        verify(quoteMapper).selectForUpdate(11L, 1L);
        CrmQuoteVersion saved = insertedVersion.get();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(11L, saved.getQuoteId());
        assertEquals(3, saved.getVersionNo());
        assertEquals("CRM-QV-202612-000001", saved.getVersionCode());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(new BigDecimal("7.2000000000"), saved.getExchangeRate());
        assertEquals(0, saved.getTaxIncluded());
        assertEquals(new BigDecimal("1000.000000"), saved.getSubtotalAmount());
        assertEquals(new BigDecimal("0.000000"), saved.getDiscountAmount());
        assertEquals(new BigDecimal("1000.000000"), saved.getUntaxedAmount());
        assertEquals(new BigDecimal("130.000000"), saved.getTaxAmount());
        assertEquals(new BigDecimal("1130.000000"), saved.getTotalAmount());
        assertEquals(source.getValidFrom(), saved.getValidFrom());
        assertEquals(source.getValidUntil(), saved.getValidUntil());
        assertEquals("客户10", saved.getCustomerNameSnapshot());
        assertEquals("联系人A", saved.getContactNameSnapshot());
        assertEquals("13900000000", saved.getContactPhoneSnapshot());
        assertEquals("a@example.com", saved.getContactEmailSnapshot());
        assertEquals("调价", saved.getRevisionReason());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, saved.getVersionStatus());
        assertEquals(CrmQuoteConstants.APPROVAL_STATUS_NOT_REQUIRED, saved.getApprovalStatus());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_NOT_SENT, saved.getCustomerFeedback());
        assertNull(saved.getSubmittedAt());
        assertNull(saved.getApprovedAt());
        assertNull(saved.getSentAt());
        assertNull(saved.getConfirmedAt());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());

        assertEquals(3, quote.getCurrentVersionNo());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_ACTIVE, quote.getQuoteStatus());
        assertEquals(99L, quote.getUpdateBy());
        assertEquals(new BigDecimal("1130.000000"), vo.totalAmount());
        assertEquals(1, vo.items().size());
        assertEquals(3, vo.versionNo());

        verify(quoteMapper).updateById(quote);
        verify(itemMapper, times(1)).insert(itemCaptor.capture());
        CrmQuoteItem savedItem = itemCaptor.getValue();
        assertEquals(11L, savedItem.getQuoteId());
        assertEquals(saved.getId(), savedItem.getQuoteVersionId());
        assertEquals(1L, savedItem.getCompanyId());
        assertEquals(1, savedItem.getLineNo());
        assertEquals("P001", savedItem.getProductCode());
        assertEquals(99L, savedItem.getCreateBy());
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:quote:list");
    }

    @Test
    void createVersionWithOverrideItemsReopensClosedQuote()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_CLOSED, 1);
        CrmQuoteVersion source = version(20L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_REJECTED);
        when(quoteMapper.selectForUpdate(11L, 1L)).thenReturn(quote);
        when(versionMapper.selectByQuoteAndNo(11L, 1, 1L)).thenReturn(source);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        AtomicReference<CrmQuoteVersion> insertedVersion = new AtomicReference<>();
        when(versionMapper.insert(any(CrmQuoteVersion.class))).thenAnswer(inv -> {
            insertedVersion.set(inv.getArgument(0));
            return 1;
        });

        service.createVersion(11L, versionCreateRequest(" 重新报价 ",
                List.of(itemInput(1, "P009", "5", "20", null, "0.13"))), 99L);

        CrmQuoteVersion saved = insertedVersion.get();
        assertEquals(2, saved.getVersionNo());
        assertEquals(new BigDecimal("100.000000"), saved.getSubtotalAmount());
        assertEquals(new BigDecimal("0.000000"), saved.getDiscountAmount());
        assertEquals(new BigDecimal("100.000000"), saved.getUntaxedAmount());
        assertEquals(new BigDecimal("13.000000"), saved.getTaxAmount());
        assertEquals(new BigDecimal("113.000000"), saved.getTotalAmount());
        assertEquals("重新报价", saved.getRevisionReason());
        assertEquals(2, quote.getCurrentVersionNo());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_DRAFT, quote.getQuoteStatus());
    }

    @Test
    void createVersionRejectsMissingQuoteVersionAndUpdateConflict()
    {
        when(quoteMapper.selectForUpdate(11L, 1L)).thenReturn(null);
        assertServiceMessage(() -> service.createVersion(11L, null, 99L), "报价单不存在");

        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        when(quoteMapper.selectForUpdate(11L, 1L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(versionMapper.selectByQuoteAndNo(11L, 1, 1L)).thenReturn(null);
        assertServiceMessage(() -> service.createVersion(11L, versionCreateRequest("x", null), 99L),
                "当前报价版本不存在");

        CrmQuoteVersion source = version(20L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        when(versionMapper.selectByQuoteAndNo(11L, 1, 1L)).thenReturn(source);
        when(quoteMapper.updateById(any(CrmQuote.class))).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.createVersion(11L,
                versionCreateRequest("x", List.of(itemInput(1, "P001", "1", "10", null, "0.13"))), 99L));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
    }

    // ==================== 修改草稿版本 ====================

    @Test
    void updateDraftVersionRequiresOptimisticVersion()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion draft = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        draft.setVersion(2);
        when(versionMapper.selectById(21L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        List<CrmQuoteDtos.ItemInput> items = List.of(itemInput(1, "P001", "1", "10", null, "0.13"));

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.updateVersion(21L, versionUpdateRequest(null, items), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.updateVersion(21L, versionUpdateRequest(1, items), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());

        when(versionMapper.updateById(any(CrmQuoteVersion.class))).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.updateVersion(21L, versionUpdateRequest(2, items), 99L));
        assertEquals(HttpStatus.CONFLICT, conflict.getCode());
        verify(versionMapper, times(1)).updateById(draft);
        verify(itemMapper, never()).deleteByVersionId(anyLong(), anyLong());
        verify(itemMapper, never()).insert(any(CrmQuoteItem.class));
    }

    @Test
    void updateDraftVersionRejectsNonDraftAndHistoryVersion()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion draft = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        draft.setVersion(2);
        when(versionMapper.selectById(21L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        List<CrmQuoteDtos.ItemInput> items = List.of(itemInput(1, "P001", "1", "10", null, "0.13"));

        for (String status : List.of(CrmQuoteConstants.VERSION_STATUS_SUBMITTED,
                CrmQuoteConstants.VERSION_STATUS_CONFIRMED,
                CrmQuoteConstants.VERSION_STATUS_REJECTED,
                CrmQuoteConstants.VERSION_STATUS_EXPIRED))
        {
            draft.setVersionStatus(status);
            assertServiceMessage(() -> service.updateVersion(21L, versionUpdateRequest(2, items), 99L),
                    "仅草稿状态的报价版本允许修改");
        }

        draft.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        quote.setCurrentVersionNo(3);
        assertServiceMessage(() -> service.updateVersion(21L, versionUpdateRequest(2, items), 99L),
                "历史版本不允许修改");

        quote.setCurrentVersionNo(2);
        assertServiceMessage(() -> service.updateVersion(21L, versionUpdateRequest(2, List.of()), 99L),
                "报价明细不能为空");

        draft.setCompanyId(2L);
        assertServiceMessage(() -> service.updateVersion(21L, versionUpdateRequest(2, items), 99L),
                "报价版本不存在");

        verify(versionMapper, never()).updateById(any(CrmQuoteVersion.class));
        verify(itemMapper, never()).deleteByVersionId(anyLong(), anyLong());
    }

    @Test
    void updateDraftVersionRecalculatesAmountsAndRebuildsItems()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion draft = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        draft.setVersion(2);
        draft.setVersionCode("CRM-QV-202612-000002");
        draft.setCustomerNameSnapshot("客户10");
        when(versionMapper.selectById(21L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        ArgumentCaptor<CrmQuoteItem> itemCaptor = ArgumentCaptor.forClass(CrmQuoteItem.class);

        CrmQuoteDtos.VersionUpdateRequest request = versionUpdateRequest(2,
                List.of(itemInput(1, "P001", "100", "10", "0.9", "0.13"),
                        itemInput(2, "P002", "2", "50", null, "0.1")));

        CrmQuoteVersionVO vo = service.updateVersion(21L, request, 99L);

        assertEquals(1L, draft.getCompanyId());
        assertEquals(11L, draft.getQuoteId());
        assertEquals(2, draft.getVersionNo());
        assertEquals("CRM-QV-202612-000002", draft.getVersionCode());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, draft.getVersionStatus());
        assertEquals("CNY", draft.getCurrencyCode());
        assertEquals(new BigDecimal("7.2000000000"), draft.getExchangeRate());
        assertEquals(0, draft.getTaxIncluded());
        assertEquals(new BigDecimal("1100.000000"), draft.getSubtotalAmount());
        assertEquals(new BigDecimal("100.000000"), draft.getDiscountAmount());
        assertEquals(new BigDecimal("1000.000000"), draft.getUntaxedAmount());
        assertEquals(new BigDecimal("127.000000"), draft.getTaxAmount());
        assertEquals(new BigDecimal("1127.000000"), draft.getTotalAmount());
        assertEquals("新收货地址", draft.getShippingAddressSnapshot());
        assertEquals("新付款条款", draft.getPaymentTerms());
        assertEquals("新交付条款", draft.getDeliveryTerms());
        assertEquals(LocalDate.of(2027, 1, 20), draft.getDeliveryDate());
        assertEquals("新保固条款", draft.getWarrantyTerms());
        assertEquals("调整价格", draft.getRevisionReason());
        assertEquals(3002L, draft.getQuoteFileId());
        assertEquals("EMAIL", draft.getSendMethod());
        assertEquals("重新发送", draft.getSendRemark());
        assertEquals("客户10", draft.getCustomerNameSnapshot());
        assertEquals(99L, draft.getUpdateBy());
        assertNotNull(draft.getUpdateTime());

        verify(versionMapper).updateById(draft);
        verify(itemMapper).deleteByVersionId(21L, 1L);
        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        List<CrmQuoteItem> savedItems = itemCaptor.getAllValues();
        assertEquals(11L, savedItems.get(0).getQuoteId());
        assertEquals(21L, savedItems.get(0).getQuoteVersionId());
        assertEquals(1L, savedItems.get(0).getCompanyId());
        assertEquals(1, savedItems.get(0).getLineNo());
        assertEquals(new BigDecimal("1017.000000"), savedItems.get(0).getTotalAmount());
        assertEquals(99L, savedItems.get(0).getCreateBy());
        assertEquals("0", savedItems.get(0).getDelFlag());
        assertEquals(2, savedItems.get(1).getLineNo());
        assertEquals(new BigDecimal("110.000000"), savedItems.get(1).getTotalAmount());
        assertEquals(new BigDecimal("1127.000000"), vo.totalAmount());
        assertEquals(2, vo.items().size());
        verify(employeeValidator).requireActiveEmployee(500L, "报价负责人");
    }

    // ==================== 提交 ====================

    @Test
    void submitTransitionsDraftAndWritesApprovalRecord()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_DRAFT, 1);
        CrmQuoteVersion draft = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(30L, 11L, 21L, 1)));
        AtomicReference<CrmQuoteApproval> insertedApproval = new AtomicReference<>();
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenAnswer(inv -> {
            insertedApproval.set(inv.getArgument(0));
            return 1;
        });

        CrmQuoteVersionVO vo = service.submit(21L, new CrmQuoteDtos.SubmitRequest(" 请审批 "), 99L);

        assertEquals(CrmQuoteConstants.VERSION_STATUS_SUBMITTED, draft.getVersionStatus());
        assertEquals(CrmQuoteConstants.APPROVAL_STATUS_PENDING, draft.getApprovalStatus());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_PENDING, draft.getCustomerFeedback());
        assertNotNull(draft.getSubmittedAt());
        assertNotNull(draft.getSentAt());
        assertNull(draft.getConfirmedAt());
        assertEquals(99L, draft.getUpdateBy());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_ACTIVE, quote.getQuoteStatus());
        assertEquals(99L, quote.getUpdateBy());

        CrmQuoteApproval approval = insertedApproval.get();
        assertNotNull(approval.getId());
        assertEquals(1L, approval.getCompanyId());
        assertEquals(11L, approval.getQuoteId());
        assertEquals(21L, approval.getQuoteVersionId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(CrmQuoteConstants.APPROVAL_ACTION_SUBMIT, approval.getApprovalAction());
        assertEquals(1, approval.getApprovalLevel());
        assertNull(approval.getApproverEmployeeId());
        assertNotNull(approval.getApprovalAt());
        assertEquals("请审批", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
        assertEquals(99L, approval.getUpdateBy());
        assertEquals("0", approval.getDelFlag());

        verify(versionMapper).updateById(draft);
        verify(quoteMapper).updateById(quote);
        verify(approvalMapper).selectMaxRound(21L, 1L);
        assertEquals(CrmQuoteConstants.VERSION_STATUS_SUBMITTED, vo.versionStatus());
        assertEquals(1, vo.items().size());
        verify(employeeValidator).requireActiveEmployee(500L, "报价负责人");
    }

    @Test
    void submitUsesNextApprovalRound()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion draft = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(30L, 11L, 21L, 1)));
        when(approvalMapper.selectMaxRound(21L, 1L)).thenReturn(1);
        AtomicReference<CrmQuoteApproval> insertedApproval = new AtomicReference<>();
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenAnswer(inv -> {
            insertedApproval.set(inv.getArgument(0));
            return 1;
        });

        service.submit(21L, null, 99L);

        assertEquals(2, insertedApproval.get().getApprovalRound());
        assertNull(insertedApproval.get().getApprovalComment());
    }

    @Test
    void submitRejectsNonDraftStatuses()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_DRAFT, 1);
        CrmQuoteVersion draft = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));

        draft.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        assertServiceMessage(() -> service.submit(21L, null, 99L), "报价版本已提交，请勿重复提交");
        draft.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        assertServiceMessage(() -> service.submit(21L, null, 99L), "已确认的报价版本不允许提交");
        draft.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_REJECTED);
        assertServiceMessage(() -> service.submit(21L, null, 99L), "已拒绝的报价版本不允许提交");
        draft.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_EXPIRED);
        assertServiceMessage(() -> service.submit(21L, null, 99L), "已过期的报价版本不允许提交");

        verify(versionMapper, never()).updateById(any(CrmQuoteVersion.class));
        verify(quoteMapper, never()).updateById(any(CrmQuote.class));
        verify(approvalMapper, never()).insert(any(CrmQuoteApproval.class));
    }

    @Test
    void submitRejectsNonCurrentExpiredAndEmptyItems()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_DRAFT, 2);
        CrmQuoteVersion draft = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(draft);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));

        assertServiceMessage(() -> service.submit(21L, null, 99L), "该报价版本已被新版本取代，不能提交");

        quote.setCurrentVersionNo(1);
        draft.setValidUntil(LocalDate.now().minusDays(1));
        assertServiceMessage(() -> service.submit(21L, null, 99L), "报价版本已过有效期，不能提交");

        draft.setValidUntil(LocalDate.now().plusDays(30));
        when(itemMapper.selectList(any())).thenReturn(List.of());
        assertServiceMessage(() -> service.submit(21L, null, 99L), "报价明细不能为空，不能提交");

        verify(versionMapper, never()).updateById(any(CrmQuoteVersion.class));
        verify(approvalMapper, never()).insert(any(CrmQuoteApproval.class));
    }

    // ==================== 客户确认 ====================

    @Test
    void confirmSubmittedVersionWritesConfirmedFieldsAndApproval()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion submitted = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        LocalDateTime sentAt = LocalDateTime.now().minusHours(1);
        submitted.setSentAt(sentAt);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(versionMapper.countConfirmed(11L, 21L, 1L)).thenReturn(0);
        when(approvalMapper.selectMaxRound(21L, 1L)).thenReturn(1);
        when(itemMapper.selectList(any())).thenReturn(List.of(item(30L, 11L, 21L, 1)));
        AtomicReference<CrmQuoteApproval> insertedApproval = new AtomicReference<>();
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenAnswer(inv -> {
            insertedApproval.set(inv.getArgument(0));
            return 1;
        });

        CrmQuoteVersionVO vo = service.confirm(21L, new CrmQuoteDtos.ConfirmRequest(" 客户已签收 "), 99L);

        assertEquals(CrmQuoteConstants.VERSION_STATUS_CONFIRMED, submitted.getVersionStatus());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_ACCEPTED, submitted.getCustomerFeedback());
        assertEquals(CrmQuoteConstants.APPROVAL_STATUS_APPROVED, submitted.getApprovalStatus());
        assertNotNull(submitted.getConfirmedAt());
        assertNotNull(submitted.getApprovedAt());
        assertEquals(sentAt, submitted.getSentAt());
        assertEquals("客户已签收", submitted.getCustomerFeedbackRemark());
        assertEquals(99L, submitted.getUpdateBy());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_ACTIVE, quote.getQuoteStatus());
        assertNull(quote.getConvertContractTime());
        assertEquals(99L, quote.getUpdateBy());

        CrmQuoteApproval approval = insertedApproval.get();
        assertEquals(11L, approval.getQuoteId());
        assertEquals(21L, approval.getQuoteVersionId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(CrmQuoteConstants.APPROVAL_ACTION_APPROVE, approval.getApprovalAction());
        assertEquals(1, approval.getApprovalLevel());
        assertNull(approval.getApproverEmployeeId());
        assertEquals("客户已签收", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
        assertEquals("0", approval.getDelFlag());

        verify(versionMapper).countConfirmed(11L, 21L, 1L);
        verify(versionMapper).updateById(submitted);
        verify(quoteMapper).updateById(quote);
        assertEquals(CrmQuoteConstants.VERSION_STATUS_CONFIRMED, vo.versionStatus());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_ACCEPTED, vo.customerFeedback());
        assertEquals(1, vo.items().size());
    }

    @Test
    void confirmWithoutRemarkUsesDefaultApprovalComment()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion submitted = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        submitted.setSentAt(null);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        AtomicReference<CrmQuoteApproval> insertedApproval = new AtomicReference<>();
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenAnswer(inv -> {
            insertedApproval.set(inv.getArgument(0));
            return 1;
        });

        service.confirm(21L, null, 99L);

        assertEquals("客户确认报价", insertedApproval.get().getApprovalComment());
        assertNull(submitted.getCustomerFeedbackRemark());
        assertNotNull(submitted.getSentAt());
        assertEquals(99L, submitted.getUpdateBy());
    }

    @Test
    void confirmRejectsInvalidStatesAndConflicts()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion submitted = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));

        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本尚未提交，不能确认");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本已确认，不能重复确认");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_REJECTED);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本已拒绝，不能确认");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_EXPIRED);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本已过期，不能确认");

        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_REJECTED);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本审批已驳回，不能确认");

        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_CLOSED);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价单已关闭，不能确认");

        quote.setQuoteStatus(CrmQuoteConstants.QUOTE_STATUS_ACTIVE);
        quote.setCurrentVersionNo(2);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "该报价版本已被新版本取代，不能确认");

        quote.setCurrentVersionNo(1);
        submitted.setValidUntil(LocalDate.now().minusDays(1));
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "报价版本已过有效期，不能确认");

        submitted.setValidUntil(LocalDate.now().plusDays(30));
        when(versionMapper.countConfirmed(11L, 21L, 1L)).thenReturn(1);
        assertServiceMessage(() -> service.confirm(21L, null, 99L), "同一报价已存在客户确认版本，不能重复确认");

        verify(versionMapper, never()).updateById(any(CrmQuoteVersion.class));
        verify(quoteMapper, never()).updateById(any(CrmQuote.class));
        verify(approvalMapper, never()).insert(any(CrmQuoteApproval.class));
    }

    // ==================== 拒绝 ====================

    @Test
    void rejectRequiresReasonBeforeAnyOperation()
    {
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("   "), 99L),
                "拒绝原因不能为空");
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest(null), 99L),
                "拒绝原因不能为空");
        assertServiceMessage(() -> service.reject(21L, null, 99L), "拒绝原因不能为空");
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("a".repeat(1001)), 99L),
                "拒绝原因不能超过1000个字符");
        verify(versionMapper, never()).selectForUpdate(anyLong(), anyLong());
    }

    @Test
    void rejectSubmittedVersionUpdatesFieldsClosesQuoteAndWritesApproval()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion submitted = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        submitted.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_PENDING);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(versionMapper.countConfirmed(11L, 21L, 1L)).thenReturn(0);
        when(approvalMapper.selectMaxRound(21L, 1L)).thenReturn(1);
        when(itemMapper.selectList(any())).thenReturn(List.of(item(30L, 11L, 21L, 1)));
        AtomicReference<CrmQuoteApproval> insertedApproval = new AtomicReference<>();
        when(approvalMapper.insert(any(CrmQuoteApproval.class))).thenAnswer(inv -> {
            insertedApproval.set(inv.getArgument(0));
            return 1;
        });

        CrmQuoteVersionVO vo = service.reject(21L, new CrmQuoteDtos.RejectRequest(" 价格过高 "), 99L);

        assertEquals(CrmQuoteConstants.VERSION_STATUS_REJECTED, submitted.getVersionStatus());
        assertEquals(CrmQuoteConstants.APPROVAL_STATUS_REJECTED, submitted.getApprovalStatus());
        assertEquals(CrmQuoteConstants.CUSTOMER_FEEDBACK_REJECTED, submitted.getCustomerFeedback());
        assertEquals("价格过高", submitted.getCustomerFeedbackRemark());
        assertEquals(99L, submitted.getUpdateBy());
        assertEquals(CrmQuoteConstants.QUOTE_STATUS_CLOSED, quote.getQuoteStatus());
        assertEquals(99L, quote.getUpdateBy());

        CrmQuoteApproval approval = insertedApproval.get();
        assertEquals(11L, approval.getQuoteId());
        assertEquals(21L, approval.getQuoteVersionId());
        assertEquals(1, approval.getApprovalRound());
        assertEquals(CrmQuoteConstants.APPROVAL_ACTION_REJECT, approval.getApprovalAction());
        assertEquals("价格过高", approval.getApprovalComment());
        assertEquals(99L, approval.getCreateBy());
        assertEquals("0", approval.getDelFlag());

        verify(versionMapper).updateById(submitted);
        verify(quoteMapper).updateById(quote);
        assertEquals(CrmQuoteConstants.VERSION_STATUS_REJECTED, vo.versionStatus());
        assertEquals(1, vo.items().size());
    }

    @Test
    void rejectKeepsQuoteActiveWhenOtherConfirmedVersionExists()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion submitted = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(versionMapper.countConfirmed(11L, 21L, 1L)).thenReturn(1);

        service.reject(21L, new CrmQuoteDtos.RejectRequest("客户选择其他方案"), 99L);

        assertEquals(CrmQuoteConstants.QUOTE_STATUS_ACTIVE, quote.getQuoteStatus());
        assertEquals(99L, quote.getUpdateBy());
        verify(versionMapper).updateById(submitted);
        verify(approvalMapper).insert(any(CrmQuoteApproval.class));
    }

    @Test
    void rejectRejectsIllegalStatesAndNonCurrentVersion()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion submitted = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        when(versionMapper.selectForUpdate(21L, 1L)).thenReturn(submitted);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));

        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("拒绝"), 99L),
                "已确认的报价版本不允许拒绝");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_REJECTED);
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("拒绝"), 99L),
                "报价版本已拒绝，请勿重复操作");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_EXPIRED);
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("拒绝"), 99L),
                "已过期的报价版本不允许拒绝");
        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("拒绝"), 99L),
                "仅已提交的报价版本可以拒绝");

        submitted.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        quote.setCurrentVersionNo(2);
        assertServiceMessage(() -> service.reject(21L, new CrmQuoteDtos.RejectRequest("拒绝"), 99L),
                "该报价版本已被新版本取代，不能拒绝");

        verify(versionMapper, never()).updateById(any(CrmQuoteVersion.class));
        verify(quoteMapper, never()).updateById(any(CrmQuote.class));
        verify(approvalMapper, never()).insert(any(CrmQuoteApproval.class));
    }

    // ==================== 可转金额与来源合同 ====================

    @Test
    void convertibleComputesRemainingAndClampsNegative()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion confirmed = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        when(versionMapper.selectById(21L)).thenReturn(confirmed);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(quoteMapper.sumOccupiedAmount(21L, 1L)).thenReturn(new BigDecimal("500.000000"));

        CrmQuoteConvertibleVO vo = service.convertible(21L);
        assertEquals(21L, vo.versionId());
        assertEquals(11L, vo.quoteId());
        assertEquals(1L, vo.companyId());
        assertEquals("CNY", vo.currencyCode());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_CONFIRMED, vo.versionStatus());
        assertEquals(new BigDecimal("1017.000000"), vo.confirmedAmount());
        assertEquals(new BigDecimal("500.000000"), vo.occupiedAmount());
        assertEquals(new BigDecimal("517.000000"), vo.remainingAmount());

        when(quoteMapper.sumOccupiedAmount(21L, 1L)).thenReturn(new BigDecimal("2000.000000"));
        CrmQuoteConvertibleVO exceeded = service.convertible(21L);
        assertEquals(new BigDecimal("2000.000000"), exceeded.occupiedAmount());
        assertEquals(new BigDecimal("0.000000"), exceeded.remainingAmount());

        when(quoteMapper.sumOccupiedAmount(21L, 1L)).thenReturn(null);
        CrmQuoteConvertibleVO empty = service.convertible(21L);
        assertEquals(new BigDecimal("0.000000"), empty.occupiedAmount());
        assertEquals(new BigDecimal("1017.000000"), empty.remainingAmount());
        verify(dataScopeSupport, times(3)).assertAccessible(1L, 100L, 500L, "crm:quote:list");
    }

    @Test
    void convertibleRejectsNonConfirmedAndForeignRecords()
    {
        CrmQuoteVersion confirmed = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        when(versionMapper.selectById(21L)).thenReturn(confirmed);
        when(quoteMapper.selectById(11L)).thenReturn(quote);

        confirmed.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_DRAFT);
        assertServiceMessage(() -> service.convertible(21L), "仅客户已确认的报价版本可以转合同");
        confirmed.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        assertServiceMessage(() -> service.convertible(21L), "仅客户已确认的报价版本可以转合同");
        verify(quoteMapper, never()).sumOccupiedAmount(anyLong(), anyLong());

        confirmed.setVersionStatus(CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        confirmed.setCompanyId(2L);
        assertServiceMessage(() -> service.convertible(21L), "报价版本不存在");

        confirmed.setCompanyId(1L);
        quote.setCompanyId(2L);
        assertServiceMessage(() -> service.convertible(21L), "报价单不存在");

        when(versionMapper.selectById(21L)).thenReturn(null);
        assertServiceMessage(() -> service.convertible(21L), "报价版本不存在");
    }

    @Test
    void contractsReturnsSourceContractSummaryAndChecksAccess()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion confirmed = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        when(versionMapper.selectById(21L)).thenReturn(confirmed);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(quoteMapper.selectSourceContracts(21L, 1L))
                .thenReturn(List.of(contractVO(1L), contractVO(2L)));

        List<CrmQuoteSourceContractVO> rows = service.contracts(21L);
        assertEquals(2, rows.size());
        assertEquals(1L, rows.get(0).id());
        assertEquals("CRM-CT-202612-000001", rows.get(0).contractNo());
        assertEquals(new BigDecimal("500.000000"), rows.get(0).currentAmount());
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:quote:list");
        verify(quoteMapper).selectSourceContracts(21L, 1L);

        when(quoteMapper.selectSourceContracts(21L, 1L)).thenReturn(null);
        assertTrue(service.contracts(21L).isEmpty());

        when(versionMapper.selectById(21L)).thenReturn(null);
        assertServiceMessage(() -> service.contracts(21L), "报价版本不存在");
    }

    @Test
    void contractsRejectsInaccessibleDataScope()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        CrmQuoteVersion confirmed = version(21L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_CONFIRMED);
        when(versionMapper.selectById(21L)).thenReturn(confirmed);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN))
                .when(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:quote:list");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.contracts(21L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verify(quoteMapper, never()).selectSourceContracts(anyLong(), anyLong());
    }

    // ==================== 详情 ====================

    @Test
    void getQuoteDetailAssemblesVersionsItemsAndApprovals()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuoteVersion v2 = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        v2.setVersionCode("CRM-QV-202612-000002");
        CrmQuoteVersion v1 = version(20L, 11L, 1, CrmQuoteConstants.VERSION_STATUS_REJECTED);
        v1.setVersionCode("CRM-QV-202612-000001");
        CrmQuoteItem item1 = item(30L, 11L, 20L, 1);
        CrmQuoteItem item2 = item(31L, 11L, 21L, 1);
        CrmQuoteApproval approval = approval(40L, 11L, 20L);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        when(versionMapper.selectList(any())).thenReturn(List.of(v2, v1));
        when(itemMapper.selectList(any())).thenReturn(List.of(item2, item1));
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 1L));
        when(approvalMapper.selectByQuoteId(11L, 1L)).thenReturn(List.of(approval));

        CrmQuoteDetailVO detail = service.get(11L, null);
        assertEquals(11L, detail.quote().id());
        assertEquals("CRM-QT-202612-000001", detail.quote().quoteNo());
        assertEquals("客户10", detail.quote().customerName());
        assertEquals(2, detail.quote().currentVersionNo());
        assertEquals(21L, detail.quote().currentVersionId());
        assertEquals("CRM-QV-202612-000002", detail.quote().currentVersionCode());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_SUBMITTED, detail.quote().currentVersionStatus());
        assertEquals("CNY", detail.quote().currentCurrencyCode());
        assertEquals(new BigDecimal("1017.000000"), detail.quote().currentTotalAmount());
        assertEquals(2, detail.versions().size());
        assertEquals(2, detail.versions().get(0).versionNo());
        assertEquals("CRM-QV-202612-000002", detail.versions().get(0).versionCode());
        assertEquals(1, detail.versions().get(0).items().size());
        assertEquals(31L, detail.versions().get(0).items().get(0).id());
        assertEquals(1, detail.versions().get(1).versionNo());
        assertEquals(1, detail.versions().get(1).items().size());
        assertEquals(30L, detail.versions().get(1).items().get(0).id());
        assertEquals(21L, detail.currentVersion().id());
        assertEquals(21L, detail.selectedVersion().id());
        assertEquals(1, detail.approvals().size());
        assertEquals(CrmQuoteConstants.APPROVAL_ACTION_SUBMIT, detail.approvals().get(0).approvalAction());
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:quote:list");

        CrmQuoteDetailVO selectedOld = service.get(11L, 20L);
        assertEquals(21L, selectedOld.currentVersion().id());
        assertEquals(20L, selectedOld.selectedVersion().id());
        assertEquals(1, selectedOld.selectedVersion().versionNo());
        assertEquals(30L, selectedOld.selectedVersion().items().get(0).id());

        assertServiceMessage(() -> service.get(11L, 999L), "报价版本不存在");

        quote.setCompanyId(2L);
        assertServiceMessage(() -> service.get(11L, null), "报价单不存在");
    }

    @Test
    void getQuoteRejectsInaccessibleDataScope()
    {
        CrmQuote quote = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 1);
        when(quoteMapper.selectById(11L)).thenReturn(quote);
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN))
                .when(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:quote:list");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.get(11L, null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verify(versionMapper, never()).selectList(any());
    }

    // ==================== 分页 ====================

    @Test
    void pageAppliesDataScopeAndEnrichesCustomerAndCurrentVersion()
    {
        CrmQuoteDtos.Query query = new CrmQuoteDtos.Query();
        query.setKeyword("CRM");
        CrmQuote q1 = quote(11L, CrmQuoteConstants.QUOTE_STATUS_ACTIVE, 2);
        CrmQuote q2 = quote(12L, CrmQuoteConstants.QUOTE_STATUS_DRAFT, 1);
        q2.setCustomerId(12L);
        Page<CrmQuote> mapperResult = new Page<>(2, 20, 2);
        mapperResult.setRecords(List.of(q1, q2));
        when(quoteMapper.selectQuotePage(any(), eq(query), eq(1L))).thenReturn(mapperResult);
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L, 1L), customer(12L, 1L)));
        CrmQuoteVersion v2 = version(21L, 11L, 2, CrmQuoteConstants.VERSION_STATUS_SUBMITTED);
        v2.setVersionCode("CRM-QV-202612-000002");
        CrmQuoteVersion v1 = version(20L, 12L, 1, CrmQuoteConstants.VERSION_STATUS_DRAFT);
        when(versionMapper.selectList(any())).thenReturn(List.of(v2, v1));

        Page<CrmQuote> pageParam = new Page<>(1, 10);
        IPage<CrmQuoteVO> page = service.page(pageParam, query);

        verify(dataScopeSupport).applyListScope(query, "q", "crm:quote:list");
        verify(quoteMapper).selectQuotePage(pageParam, query, 1L);
        assertEquals(2L, page.getCurrent());
        assertEquals(20L, page.getSize());
        assertEquals(2L, page.getTotal());
        assertEquals(2, page.getRecords().size());
        CrmQuoteVO first = page.getRecords().get(0);
        assertEquals(11L, first.id());
        assertEquals("客户10", first.customerName());
        assertEquals(2, first.currentVersionNo());
        assertEquals(21L, first.currentVersionId());
        assertEquals("CRM-QV-202612-000002", first.currentVersionCode());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_SUBMITTED, first.currentVersionStatus());
        assertEquals("CNY", first.currentCurrencyCode());
        assertEquals(new BigDecimal("1017.000000"), first.currentTotalAmount());
        CrmQuoteVO second = page.getRecords().get(1);
        assertEquals(12L, second.id());
        assertEquals("客户12", second.customerName());
        assertEquals(20L, second.currentVersionId());
        assertEquals(CrmQuoteConstants.VERSION_STATUS_DRAFT, second.currentVersionStatus());
    }

    @Test
    void pageWithNullQueryStillAppliesDataScope()
    {
        Page<CrmQuote> mapperResult = new Page<>(1, 10, 0);
        mapperResult.setRecords(List.of());
        when(quoteMapper.selectQuotePage(any(), any(CrmQuoteDtos.Query.class), eq(1L))).thenReturn(mapperResult);

        IPage<CrmQuoteVO> page = service.page(new Page<>(1, 10), null);

        verify(dataScopeSupport).applyListScope(any(CrmQuoteDtos.Query.class), eq("q"), eq("crm:quote:list"));
        assertEquals(0, page.getRecords().size());
        assertEquals(0L, page.getTotal());
    }

    // ==================== 辅助方法 ====================

    private static void assertServiceMessage(Executable executable, String expectedMessage)
    {
        ServiceException ex = assertThrows(ServiceException.class, executable::execute);
        assertEquals(expectedMessage, ex.getMessage());
    }

    @FunctionalInterface
    private interface Executable
    {
        void execute() throws Exception;
    }

    private static CrmQuoteDtos.ItemInput itemInput(int lineNo, String code, String quantity, String unitPrice,
            String discountRate, String taxRate)
    {
        return new CrmQuoteDtos.ItemInput(lineNo, null, 900L + lineNo, " " + code + " ", " 产品" + lineNo + " ",
                " 规格" + lineNo + " ", " 台 ", new BigDecimal(quantity), new BigDecimal(unitPrice),
                discountRate == null ? null : new BigDecimal(discountRate),
                taxRate == null ? null : new BigDecimal(taxRate), " 明细备注 ");
    }

    private static CrmQuoteDtos.CreateRequest createRequest(Long customerId, Long contactId, Long ownerId,
            Integer taxIncluded, String currencyCode, LocalDate validFrom, LocalDate validUntil,
            List<CrmQuoteDtos.ItemInput> items)
    {
        return createRequest(customerId, contactId, ownerId, taxIncluded, currencyCode, validFrom, validUntil,
                "EMAIL", items);
    }

    private static CrmQuoteDtos.CreateRequest createRequest(Long customerId, Long contactId, Long ownerId,
            Integer taxIncluded, String currencyCode, LocalDate validFrom, LocalDate validUntil,
            String sendMethod, List<CrmQuoteDtos.ItemInput> items)
    {
        return new CrmQuoteDtos.CreateRequest(customerId, contactId, ownerId, 100L, null, currencyCode,
                new BigDecimal("7.2"), taxIncluded, validFrom, validUntil, " 上海市浦东新区 ", " 月结30天 ",
                " 送货上门 ", LocalDate.of(2027, 1, 15), " 一年质保 ", " 其他条款 ", " 首次报价 ",
                " 报价备注 ", 3001L, sendMethod, " 邮件发送 ", items);
    }

    private static CrmQuoteDtos.VersionCreateRequest versionCreateRequest(String revisionReason,
            List<CrmQuoteDtos.ItemInput> items)
    {
        return new CrmQuoteDtos.VersionCreateRequest(null, null, null, null, null, null, null, null, null, null,
                null, revisionReason, null, null, null, items);
    }

    private static CrmQuoteDtos.VersionUpdateRequest versionUpdateRequest(Integer version,
            List<CrmQuoteDtos.ItemInput> items)
    {
        return new CrmQuoteDtos.VersionUpdateRequest("CNY", new BigDecimal("7.2"), 0,
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30), " 新收货地址 ", " 新付款条款 ",
                " 新交付条款 ", LocalDate.of(2027, 1, 20), " 新保固条款 ", " 新其他条款 ", " 调整价格 ",
                3002L, "EMAIL", " 重新发送 ", items, version);
    }

    private static CrmCustomer customer(Long id, Long companyId)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(companyId);
        customer.setCustomerName("客户" + id);
        return customer;
    }

    private static CrmCustomerContact contact(Long id, Long customerId, Long companyId)
    {
        CrmCustomerContact contact = new CrmCustomerContact();
        contact.setId(id);
        contact.setCompanyId(companyId);
        contact.setCustomerId(customerId);
        contact.setContactName("联系人" + id);
        contact.setMobile("13800000000");
        contact.setEmail("contact" + id + "@example.com");
        return contact;
    }

    private static CrmQuote quote(Long id, String quoteStatus, int currentVersionNo)
    {
        CrmQuote quote = new CrmQuote();
        quote.setId(id);
        quote.setCompanyId(1L);
        quote.setQuoteNo("CRM-QT-202612-000001");
        quote.setDeptId(100L);
        quote.setOwnerEmployeeId(500L);
        quote.setCustomerId(10L);
        quote.setContactId(70L);
        quote.setCurrentVersionNo(currentVersionNo);
        quote.setQuoteStatus(quoteStatus);
        quote.setVersion(1);
        quote.setDelFlag("0");
        return quote;
    }

    private static CrmQuoteVersion version(Long id, Long quoteId, int versionNo, String versionStatus)
    {
        CrmQuoteVersion version = new CrmQuoteVersion();
        version.setId(id);
        version.setCompanyId(1L);
        version.setQuoteId(quoteId);
        version.setVersionNo(versionNo);
        version.setVersionCode("CRM-QV-202612-00000" + versionNo);
        version.setCurrencyCode("CNY");
        version.setExchangeRate(new BigDecimal("7.2000000000"));
        version.setTaxIncluded(0);
        version.setSubtotalAmount(new BigDecimal("1000.000000"));
        version.setDiscountAmount(new BigDecimal("100.000000"));
        version.setUntaxedAmount(new BigDecimal("900.000000"));
        version.setTaxAmount(new BigDecimal("117.000000"));
        version.setTotalAmount(new BigDecimal("1017.000000"));
        version.setValidFrom(LocalDate.now());
        version.setValidUntil(LocalDate.now().plusDays(30));
        version.setCustomerNameSnapshot("客户10");
        version.setCustomerFeedback(CrmQuoteConstants.CUSTOMER_FEEDBACK_NOT_SENT);
        version.setApprovalStatus(CrmQuoteConstants.APPROVAL_STATUS_NOT_REQUIRED);
        version.setVersionStatus(versionStatus);
        version.setVersion(1);
        version.setDelFlag("0");
        return version;
    }

    private static CrmQuoteItem item(Long id, Long quoteId, Long versionId, int lineNo)
    {
        CrmQuoteItem item = new CrmQuoteItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setQuoteId(quoteId);
        item.setQuoteVersionId(versionId);
        item.setLineNo(lineNo);
        item.setSortOrder(lineNo);
        item.setProductCode("P00" + lineNo);
        item.setProductName("产品" + lineNo);
        item.setUnitCode("PCS");
        item.setQuantity(new BigDecimal("10.000000"));
        item.setUnitPrice(new BigDecimal("100.000000"));
        item.setDiscountRate(new BigDecimal("1.000000"));
        item.setDiscountAmount(new BigDecimal("0.000000"));
        item.setTaxRate(new BigDecimal("0.130000"));
        item.setUntaxedAmount(new BigDecimal("1000.000000"));
        item.setTaxAmount(new BigDecimal("130.000000"));
        item.setTotalAmount(new BigDecimal("1130.000000"));
        item.setDelFlag("0");
        return item;
    }

    private static CrmQuoteItem sourceItem(Long id, Long quoteId, Long versionId)
    {
        return item(id, quoteId, versionId, 1);
    }

    private static CrmQuoteApproval approval(Long id, Long quoteId, Long versionId)
    {
        CrmQuoteApproval approval = new CrmQuoteApproval();
        approval.setId(id);
        approval.setCompanyId(1L);
        approval.setQuoteId(quoteId);
        approval.setQuoteVersionId(versionId);
        approval.setApprovalRound(1);
        approval.setApprovalAction(CrmQuoteConstants.APPROVAL_ACTION_SUBMIT);
        approval.setApprovalLevel(1);
        approval.setApprovalAt(LocalDateTime.of(2026, 12, 22, 10, 0));
        approval.setApprovalComment("提交");
        approval.setCreateBy(99L);
        approval.setDelFlag("0");
        return approval;
    }

    private static CrmQuoteSourceContractVO contractVO(Long id)
    {
        return new CrmQuoteSourceContractVO(id, "CRM-CT-202612-000001", "服务器合同", "ACTIVE", "CNY", 0,
                new BigDecimal("1017.000000"), new BigDecimal("500.000000"),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20), LocalDate.of(2027, 12, 20),
                LocalDateTime.of(2026, 12, 20, 10, 0));
    }
}
