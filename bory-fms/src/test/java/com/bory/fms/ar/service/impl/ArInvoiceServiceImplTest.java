package com.bory.fms.ar.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArInvoiceLine;
import com.bory.fms.ar.domain.dto.ArInvoiceSaveRequest;
import com.bory.fms.ar.mapper.ArInvoiceLineMapper;
import com.bory.fms.ar.mapper.ArInvoiceMapper;
import com.bory.fms.ar.service.IArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.ar.support.ArVoucherSupport;
import com.bory.fms.support.MybatisPlusTestSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 应收发票：行汇总派生、状态机 CAS、过账走凭证通道、零核销才可红冲 */
class ArInvoiceServiceImplTest
{
    @Mock
    private ArInvoiceMapper invoiceMapper;
    @Mock
    private ArInvoiceLineMapper lineMapper;
    @Mock
    private IArWriteoffService writeoffService;
    @Mock
    private ArVoucherSupport arVoucherSupport;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private ArInvoiceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
    }

    @Test
    void saveComputesHeaderFromLines()
    {
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_AR_INVOICE), anyMap()))
                .thenReturn("AR-202612-00001");
        when(invoiceMapper.insert(any(ArInvoice.class))).thenAnswer(invocation -> {
            invocation.<ArInvoice>getArgument(0).setId(100L);
            return 1;
        });

        ArInvoiceSaveRequest request = request();
        ArInvoiceSaveRequest.Line manual = new ArInvoiceSaveRequest.Line();
        manual.setItemName("服务B");
        manual.setQty(new BigDecimal("1"));
        manual.setPriceExclTax(new BigDecimal("50"));
        manual.setTaxRate(new BigDecimal("0.13"));
        manual.setTaxAmount(new BigDecimal("6.51"));
        request.setLines(List.of(request.getLines().get(0), manual));

        Long id = service.save(request);

        assertEquals(100L, id);
        ArgumentCaptor<ArInvoice> invoiceCaptor = ArgumentCaptor.forClass(ArInvoice.class);
        verify(invoiceMapper).insert(invoiceCaptor.capture());
        ArInvoice saved = invoiceCaptor.getValue();
        assertEquals(FinanceConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals(FinanceConstants.CURRENCY_CNY, saved.getCurrencyCode());
        assertEquals(0, saved.getExchangeRate().compareTo(BigDecimal.ONE));
        assertTrue(AmountUtils.equals(new BigDecimal("250"), saved.getAmountExclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("32.51"), saved.getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("282.51"), saved.getAmountInclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("282.51"), saved.getOutstandingAmount()));
        assertTrue(AmountUtils.isZero(saved.getReceivedAmount()));

        ArgumentCaptor<ArInvoiceLine> lineCaptor = ArgumentCaptor.forClass(ArInvoiceLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        List<ArInvoiceLine> lines = lineCaptor.getAllValues();
        assertEquals(1, lines.get(0).getLineNo());
        assertTrue(AmountUtils.equals(new BigDecimal("200"), lines.get(0).getAmountExclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("26"), lines.get(0).getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("226"), lines.get(0).getAmountInclTax()));
        assertEquals(2, lines.get(1).getLineNo());
        assertTrue(AmountUtils.equals(new BigDecimal("6.51"), lines.get(1).getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("56.51"), lines.get(1).getAmountInclTax()));
    }

    @Test
    void saveRejectsNonCny()
    {
        ArInvoiceSaveRequest request = request();
        request.setCurrencyCode("USD");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("本位币"));
        verify(invoiceMapper, never()).insert(any(ArInvoice.class));
    }

    @Test
    void saveRejectsZeroTotal()
    {
        ArInvoiceSaveRequest request = request();
        request.getLines().get(0).setPriceExclTax(BigDecimal.ZERO);
        request.getLines().get(0).setTaxRate(BigDecimal.ZERO);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("不能为零"));
    }

    @Test
    void reviewReportsConcurrentChange()
    {
        when(invoiceMapper.selectById(5L)).thenReturn(draftInvoice());
        when(invoiceMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.review(5L));

        assertTrue(exception.getMessage().contains("已被他人变更"));
    }

    @Test
    void postGeneratesAndPostsVoucher()
    {
        ArInvoice invoice = reviewedInvoice();
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(invoice);
        when(arVoucherSupport.postBusinessVoucher(eq(FinanceConstants.SOURCE_TYPE_AR_INVOICE), eq(6L),
                eq("AR-202612-00006"), eq(LocalDate.of(2026, 12, 5)), anyString(), anyMap(),
                eq(new BigDecimal("226.000000"))))
                .thenReturn(900L);
        when(invoiceMapper.update(any(), any())).thenReturn(1);

        service.post(6L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, BigDecimal>> variablesCaptor = ArgumentCaptor.forClass(Map.class);
        verify(arVoucherSupport).postBusinessVoucher(eq(FinanceConstants.SOURCE_TYPE_AR_INVOICE), eq(6L),
                eq("AR-202612-00006"), eq(LocalDate.of(2026, 12, 5)),
                org.mockito.ArgumentMatchers.contains("应收发票"), variablesCaptor.capture(),
                eq(new BigDecimal("226.000000")));
        Map<String, BigDecimal> variables = variablesCaptor.getValue();
        assertTrue(AmountUtils.equals(new BigDecimal("200"), variables.get("exclTax")));
        assertTrue(AmountUtils.equals(new BigDecimal("26"), variables.get("taxAmount")));
        assertTrue(AmountUtils.equals(new BigDecimal("226"), variables.get("inclTax")));
        verify(invoiceMapper).update(any(), any());
    }

    @Test
    void postReportsConcurrentChange()
    {
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(reviewedInvoice());
        when(arVoucherSupport.postBusinessVoucher(eq(FinanceConstants.SOURCE_TYPE_AR_INVOICE), eq(6L),
                eq("AR-202612-00006"), eq(LocalDate.of(2026, 12, 5)), anyString(), anyMap(), any()))
                .thenReturn(900L);
        when(invoiceMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(6L));

        assertTrue(exception.getMessage().contains("已被他人变更"));
    }

    @Test
    void postRejectsUnreviewedInvoice()
    {
        ArInvoice invoice = reviewedInvoice();
        invoice.setStatus(FinanceConstants.VOUCHER_POSTED);
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(6L));

        assertTrue(exception.getMessage().contains("只有已审核发票可以过账"));
        verify(arVoucherSupport, never()).postBusinessVoucher(anyString(), any(), anyString(), any(),
                anyString(), anyMap(), any());
    }

    @Test
    void reverseRejectsWhenWriteoffExists()
    {
        ArInvoice invoice = reviewedInvoice();
        invoice.setStatus(FinanceConstants.VOUCHER_POSTED);
        invoice.setVoucherId(555L);
        invoice.setReceivedAmount(new BigDecimal("10.000000"));
        when(invoiceMapper.selectForUpdate(7L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(7L, "红冲"));

        assertTrue(exception.getMessage().contains("反核销"));
        verify(arVoucherSupport, never()).reverseVoucher(any(), any());
    }

    @Test
    void reverseDelegatesVoucherReversal()
    {
        ArInvoice invoice = reviewedInvoice();
        invoice.setId(7L);
        invoice.setStatus(FinanceConstants.VOUCHER_POSTED);
        invoice.setVoucherId(555L);
        when(invoiceMapper.selectForUpdate(7L)).thenReturn(invoice);
        when(arVoucherSupport.reverseVoucher(555L, "录错客户")).thenReturn(901L);
        when(invoiceMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(7L, "录错客户");

        assertEquals(901L, reversalId);
        verify(arVoucherSupport).reverseVoucher(555L, "录错客户");
    }

    @Test
    void deleteRejectsNonDraft()
    {
        ArInvoice invoice = draftInvoice();
        invoice.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        when(invoiceMapper.selectById(8L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.delete(8L));

        assertTrue(exception.getMessage().contains("只有草稿发票可以删除"));
        verify(lineMapper, never()).delete(any());
    }

    private ArInvoiceSaveRequest request()
    {
        ArInvoiceSaveRequest request = new ArInvoiceSaveRequest();
        request.setInvoiceDate(LocalDate.of(2026, 12, 5));
        request.setCustomerName("客户A");
        ArInvoiceSaveRequest.Line line = new ArInvoiceSaveRequest.Line();
        line.setItemName("商品A");
        line.setQty(new BigDecimal("2"));
        line.setPriceExclTax(new BigDecimal("100"));
        line.setTaxRate(new BigDecimal("0.13"));
        request.setLines(new java.util.ArrayList<>(List.of(line)));
        return request;
    }

    private ArInvoice draftInvoice()
    {
        ArInvoice invoice = new ArInvoice();
        invoice.setId(5L);
        invoice.setInvoiceNo("AR-202612-00005");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 5));
        invoice.setCustomerName("客户A");
        invoice.setStatus(FinanceConstants.VOUCHER_DRAFT);
        invoice.setIsDeleted(0);
        return invoice;
    }

    private ArInvoice reviewedInvoice()
    {
        ArInvoice invoice = draftInvoice();
        invoice.setId(6L);
        invoice.setInvoiceNo("AR-202612-00006");
        invoice.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        invoice.setAmountExclTax(new BigDecimal("200.000000"));
        invoice.setTaxAmount(new BigDecimal("26.000000"));
        invoice.setAmountInclTax(new BigDecimal("226.000000"));
        invoice.setReceivedAmount(BigDecimal.ZERO);
        invoice.setOutstandingAmount(new BigDecimal("226.000000"));
        return invoice;
    }
}
