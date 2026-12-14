package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.FmArWriteoff;
import com.bory.fms.domain.dto.ArWriteoffRequest;
import com.bory.fms.mapper.FmArInvoiceMapper;
import com.bory.fms.mapper.FmArReceiptMapper;
import com.bory.fms.mapper.FmArWriteoffMapper;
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

/** 核销/反核销：余额重算、超额/币种/状态校验、反核销 CAS 防重复 */
class FmArWriteoffServiceImplTest
{
    @Mock
    private FmArWriteoffMapper writeoffMapper;
    @Mock
    private FmArInvoiceMapper invoiceMapper;
    @Mock
    private FmArReceiptMapper receiptMapper;

    @Mock
    private VoucherPostingSupport postingSupport;

    @InjectMocks
    private FmArWriteoffServiceImpl service;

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
        when(writeoffMapper.insert(any(FmArWriteoff.class))).thenAnswer(invocation -> {
            invocation.<FmArWriteoff>getArgument(0).setId(300L);
            return 1;
        });
        ArWriteoffRequest request = request("300");

        Long id = service.writeOff(request);

        assertEquals(300L, id);
        ArgumentCaptor<FmArWriteoff> writeoffCaptor = ArgumentCaptor.forClass(FmArWriteoff.class);
        verify(writeoffMapper).insert(writeoffCaptor.capture());
        assertEquals(FmsConstants.WRITEOFF_ACTIVE, writeoffCaptor.getValue().getStatus());
        assertTrue(AmountUtils.equals(new BigDecimal("300"), writeoffCaptor.getValue().getWriteOffAmount()));

        ArgumentCaptor<FmArInvoice> invoiceCaptor = ArgumentCaptor.forClass(FmArInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getReceivedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<FmArReceipt> receiptCaptor = ArgumentCaptor.forClass(FmArReceipt.class);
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
        verify(writeoffMapper, never()).insert(any(FmArWriteoff.class));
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
        FmArInvoice invoice = invoice();
        invoice.setStatus(FmsConstants.VOUCHER_REVIEWED);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("100")));

        assertTrue(exception.getMessage().contains("发票不是已过账状态"));
    }

    @Test
    void writeOffRejectsCurrencyMismatch()
    {
        FmArReceipt receipt = receipt();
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
        FmArInvoice invoice = invoice();
        invoice.setId(1L);
        invoice.setReceivedAmount(new BigDecimal("500.000000"));
        invoice.setOutstandingAmount(new BigDecimal("500.000000"));
        FmArReceipt receipt = receipt();
        receipt.setId(2L);
        receipt.setAppliedAmount(new BigDecimal("400.000000"));
        receipt.setUnappliedAmount(new BigDecimal("100.000000"));
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);
        when(writeoffMapper.update(any(), any())).thenReturn(1);

        service.reverse(300L, "核销错单");

        ArgumentCaptor<FmArInvoice> invoiceCaptor = ArgumentCaptor.forClass(FmArInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("200"), invoiceCaptor.getValue().getReceivedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("800"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<FmArReceipt> receiptCaptor = ArgumentCaptor.forClass(FmArReceipt.class);
        verify(receiptMapper).updateById(receiptCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("100"), receiptCaptor.getValue().getAppliedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("400"), receiptCaptor.getValue().getUnappliedAmount()));
    }

    @Test
    void reverseRejectsAlreadyReversed()
    {
        FmArWriteoff writeoff = writeoff();
        writeoff.setStatus(FmsConstants.WRITEOFF_REVERSED);
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "重复反核销"));

        assertTrue(exception.getMessage().contains("不是有效状态"));
        verify(invoiceMapper, never()).updateById(any(FmArInvoice.class));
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
        verify(invoiceMapper, never()).updateById(any(FmArInvoice.class));
    }

    @Test
    void selectByInvoiceIdLoadsReceiptSnapshot()
    {
        when(writeoffMapper.selectList(any())).thenReturn(new java.util.ArrayList<>(List.of(writeoff())));
        when(receiptMapper.selectBatchIds(any())).thenReturn(List.of(receipt()));

        List<FmArWriteoff> writeoffs = service.selectByInvoiceId(1L);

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

    private FmArInvoice invoice()
    {
        FmArInvoice invoice = new FmArInvoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("AR-202612-00001");
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("1000.000000"));
        invoice.setReceivedAmount(new BigDecimal("200.000000"));
        invoice.setOutstandingAmount(new BigDecimal("800.000000"));
        invoice.setIsDeleted(0);
        return invoice;
    }

    private FmArReceipt receipt()
    {
        FmArReceipt receipt = new FmArReceipt();
        receipt.setId(2L);
        receipt.setReceiptNo("RC-202612-00002");
        receipt.setReceiptDate(LocalDate.of(2026, 12, 8));
        receipt.setStatus(FmsConstants.VOUCHER_POSTED);
        receipt.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        receipt.setAmount(new BigDecimal("500.000000"));
        receipt.setAppliedAmount(new BigDecimal("100.000000"));
        receipt.setUnappliedAmount(new BigDecimal("400.000000"));
        receipt.setIsDeleted(0);
        return receipt;
    }

    private FmArWriteoff writeoff()
    {
        FmArWriteoff writeoff = new FmArWriteoff();
        writeoff.setId(300L);
        writeoff.setInvoiceId(1L);
        writeoff.setReceiptId(2L);
        writeoff.setWriteOffAmount(new BigDecimal("300.000000"));
        writeoff.setWriteOffDate(LocalDate.of(2026, 12, 10));
        writeoff.setStatus(FmsConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        return writeoff;
    }
}
