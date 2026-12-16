package com.bory.fms.ar.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.ArWriteoff;
import com.bory.fms.ar.domain.dto.ArWriteoffRequest;
import com.bory.fms.ar.mapper.ArInvoiceMapper;
import com.bory.fms.ar.mapper.ArReceiptMapper;
import com.bory.fms.ar.mapper.ArWriteoffMapper;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.MybatisPlusTestSupport;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.fms.gl.support.VoucherPostingSupport;
/** 核销/反核销：余额重算、超额/币种/状态校验、反核销 CAS 防重复 */
class ArWriteoffServiceImplTest
{
    @Mock
    private ArWriteoffMapper writeoffMapper;
    @Mock
    private ArInvoiceMapper invoiceMapper;
    @Mock
    private ArReceiptMapper receiptMapper;

    @Mock
    private VoucherPostingSupport postingSupport;

    @InjectMocks
    private ArWriteoffServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
    }

    @Test
    void writeOffUpdatesBothBalances()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(writeoffMapper.insert(any(ArWriteoff.class))).thenAnswer(invocation -> {
            invocation.<ArWriteoff>getArgument(0).setId(300L);
            return 1;
        });
        ArWriteoffRequest request = request("300");

        Long id = service.writeOff(request);

        assertEquals(300L, id);
        ArgumentCaptor<ArWriteoff> writeoffCaptor = ArgumentCaptor.forClass(ArWriteoff.class);
        verify(writeoffMapper).insert(writeoffCaptor.capture());
        assertEquals(FinanceConstants.WRITEOFF_ACTIVE, writeoffCaptor.getValue().getStatus());
        assertTrue(AmountUtils.equals(new BigDecimal("300"), writeoffCaptor.getValue().getWriteOffAmount()));

        ArgumentCaptor<ArInvoice> invoiceCaptor = ArgumentCaptor.forClass(ArInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getReceivedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<ArReceipt> receiptCaptor = ArgumentCaptor.forClass(ArReceipt.class);
        verify(receiptMapper).updateById(receiptCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("400"), receiptCaptor.getValue().getAppliedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("100"), receiptCaptor.getValue().getUnappliedAmount()));
    }

    @Test
    void writeOffRejectsOverLimit()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("401")));

        assertTrue(exception.getMessage().contains("不超过可核销余额"));
        verify(writeoffMapper, never()).insert(any(ArWriteoff.class));
    }

    @Test
    void writeOffRejectsNonPositiveAmount()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("0")));

        assertTrue(exception.getMessage().contains("必须大于 0"));
    }

    @Test
    void writeOffRejectsNonPostedInvoice()
    {
        ArInvoice invoice = invoice();
        invoice.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("100")));

        assertTrue(exception.getMessage().contains("发票不是已过账状态"));
    }

    @Test
    void writeOffRejectsCurrencyMismatch()
    {
        ArReceipt receipt = receipt();
        receipt.setCurrencyCode("USD");
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("100")));

        assertTrue(exception.getMessage().contains("币种不一致"));
    }

    @Test
    void reverseRestoresBalances()
    {
        ArInvoice invoice = invoice();
        invoice.setId(1L);
        invoice.setReceivedAmount(new BigDecimal("500.000000"));
        invoice.setOutstandingAmount(new BigDecimal("500.000000"));
        ArReceipt receipt = receipt();
        receipt.setId(2L);
        receipt.setAppliedAmount(new BigDecimal("400.000000"));
        receipt.setUnappliedAmount(new BigDecimal("100.000000"));
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);
        when(writeoffMapper.update(any(), any())).thenReturn(1);

        service.reverse(300L, "核销错单");

        ArgumentCaptor<ArInvoice> invoiceCaptor = ArgumentCaptor.forClass(ArInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("200"), invoiceCaptor.getValue().getReceivedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("800"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<ArReceipt> receiptCaptor = ArgumentCaptor.forClass(ArReceipt.class);
        verify(receiptMapper).updateById(receiptCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("100"), receiptCaptor.getValue().getAppliedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("400"), receiptCaptor.getValue().getUnappliedAmount()));
    }

    @Test
    void reverseRejectsAlreadyReversed()
    {
        ArWriteoff writeoff = writeoff();
        writeoff.setStatus(FinanceConstants.WRITEOFF_REVERSED);
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "重复反核销"));

        assertTrue(exception.getMessage().contains("不是有效状态"));
        verify(invoiceMapper, never()).updateById(any(ArInvoice.class));
    }

    @Test
    void reverseReportsCasConflict()
    {
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(writeoffMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "并发"));

        assertTrue(exception.getMessage().contains("已被他人反核销"));
        verify(invoiceMapper, never()).updateById(any(ArInvoice.class));
    }

    @Test
    void selectByInvoiceIdLoadsReceiptSnapshot()
    {
        when(writeoffMapper.selectList(any())).thenReturn(new java.util.ArrayList<>(List.of(writeoff())));
        when(receiptMapper.selectBatchIds(any())).thenReturn(List.of(receipt()));

        List<ArWriteoff> writeoffs = service.selectByInvoiceId(1L);

        assertEquals(1, writeoffs.size());
        assertEquals("RC-202612-00002", writeoffs.get(0).getReceiptNo());
        assertEquals(LocalDate.of(2026, 12, 8), writeoffs.get(0).getReceiptDate());
    }

    private ArWriteoffRequest request(String amount)
    {
        ArWriteoffRequest request = new ArWriteoffRequest();
        request.setInvoiceId(1L);
        request.setReceiptId(2L);
        request.setAmount(new BigDecimal(amount));
        request.setWriteOffDate(LocalDate.of(2026, 12, 10));
        return request;
    }

    private ArInvoice invoice()
    {
        ArInvoice invoice = new ArInvoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("AR-202612-00001");
        invoice.setStatus(FinanceConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("1000.000000"));
        invoice.setReceivedAmount(new BigDecimal("200.000000"));
        invoice.setOutstandingAmount(new BigDecimal("800.000000"));
        invoice.setIsDeleted(0);
        return invoice;
    }

    private ArReceipt receipt()
    {
        ArReceipt receipt = new ArReceipt();
        receipt.setId(2L);
        receipt.setReceiptNo("RC-202612-00002");
        receipt.setReceiptDate(LocalDate.of(2026, 12, 8));
        receipt.setStatus(FinanceConstants.VOUCHER_POSTED);
        receipt.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        receipt.setAmount(new BigDecimal("500.000000"));
        receipt.setAppliedAmount(new BigDecimal("100.000000"));
        receipt.setUnappliedAmount(new BigDecimal("400.000000"));
        receipt.setIsDeleted(0);
        return receipt;
    }

    private ArWriteoff writeoff()
    {
        ArWriteoff writeoff = new ArWriteoff();
        writeoff.setId(300L);
        writeoff.setInvoiceId(1L);
        writeoff.setReceiptId(2L);
        writeoff.setWriteOffAmount(new BigDecimal("300.000000"));
        writeoff.setWriteOffDate(LocalDate.of(2026, 12, 10));
        writeoff.setStatus(FinanceConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        return writeoff;
    }
}
