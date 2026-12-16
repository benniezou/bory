package com.bory.fms.ap.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.ApWriteoff;
import com.bory.fms.ap.domain.dto.ApWriteoffRequest;
import com.bory.fms.ap.mapper.ApInvoiceMapper;
import com.bory.fms.ap.mapper.ApPaymentMapper;
import com.bory.fms.ap.mapper.ApWriteoffMapper;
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
/** 应付核销/反核销：余额重算、超额/币种/状态校验、反核销 CAS 防重复、锁序发票在前 */
class ApWriteoffServiceImplTest
{
    @Mock
    private ApWriteoffMapper writeoffMapper;
    @Mock
    private ApInvoiceMapper invoiceMapper;
    @Mock
    private ApPaymentMapper paymentMapper;

    @Mock
    private VoucherPostingSupport postingSupport;

    @InjectMocks
    private ApWriteoffServiceImpl service;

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
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(writeoffMapper.insert(any(ApWriteoff.class))).thenAnswer(invocation -> {
            invocation.<ApWriteoff>getArgument(0).setId(300L);
            return 1;
        });

        Long id = service.writeOff(request("300"));

        assertEquals(300L, id);
        ArgumentCaptor<ApWriteoff> writeoffCaptor = ArgumentCaptor.forClass(ApWriteoff.class);
        verify(writeoffMapper).insert(writeoffCaptor.capture());
        assertEquals(FinanceConstants.WRITEOFF_ACTIVE, writeoffCaptor.getValue().getStatus());
        assertTrue(AmountUtils.equals(new BigDecimal("300"), writeoffCaptor.getValue().getWriteOffAmount()));

        ArgumentCaptor<ApInvoice> invoiceCaptor = ArgumentCaptor.forClass(ApInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getPaidAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<ApPayment> paymentCaptor = ArgumentCaptor.forClass(ApPayment.class);
        verify(paymentMapper).updateById(paymentCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("400"), paymentCaptor.getValue().getAppliedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("100"), paymentCaptor.getValue().getUnappliedAmount()));
    }

    @Test
    void writeOffLocksInvoiceBeforePayment()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());

        service.writeOff(request("300"));

        org.mockito.InOrder lockOrder = org.mockito.Mockito.inOrder(invoiceMapper, paymentMapper);
        lockOrder.verify(invoiceMapper).selectForUpdate(1L);
        lockOrder.verify(paymentMapper).selectForUpdate(2L);
    }

    @Test
    void writeOffRejectsOverLimit()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("401")));

        assertTrue(exception.getMessage().contains("不超过可核销余额"));
        verify(writeoffMapper, never()).insert(any(ApWriteoff.class));
    }

    @Test
    void writeOffRejectsNonPositiveAmount()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("0")));

        assertTrue(exception.getMessage().contains("必须大于 0"));
    }

    @Test
    void writeOffRejectsNonPostedPayment()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        ApPayment payment = payment();
        payment.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("100")));

        assertTrue(exception.getMessage().contains("付款单不是已过账状态"));
    }

    @Test
    void writeOffRejectsCurrencyMismatch()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        ApPayment payment = payment();
        payment.setCurrencyCode("USD");
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("100")));

        assertTrue(exception.getMessage().contains("币种不一致"));
    }

    @Test
    void reverseRestoresBalances()
    {
        ApInvoice invoice = invoice();
        invoice.setPaidAmount(new BigDecimal("500.000000"));
        invoice.setOutstandingAmount(new BigDecimal("500.000000"));
        ApPayment payment = payment();
        payment.setAppliedAmount(new BigDecimal("400.000000"));
        payment.setUnappliedAmount(new BigDecimal("100.000000"));
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);
        when(writeoffMapper.update(any(), any())).thenReturn(1);

        service.reverse(300L, "核销错单");

        ArgumentCaptor<ApInvoice> invoiceCaptor = ArgumentCaptor.forClass(ApInvoice.class);
        verify(invoiceMapper).updateById(invoiceCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("200"), invoiceCaptor.getValue().getPaidAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("800"), invoiceCaptor.getValue().getOutstandingAmount()));

        ArgumentCaptor<ApPayment> paymentCaptor = ArgumentCaptor.forClass(ApPayment.class);
        verify(paymentMapper).updateById(paymentCaptor.capture());
        assertTrue(AmountUtils.equals(new BigDecimal("100"), paymentCaptor.getValue().getAppliedAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("400"), paymentCaptor.getValue().getUnappliedAmount()));
    }

    @Test
    void reverseRejectsAlreadyReversed()
    {
        ApWriteoff writeoff = writeoff();
        writeoff.setStatus(FinanceConstants.WRITEOFF_REVERSED);
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "重复反核销"));

        assertTrue(exception.getMessage().contains("不是有效状态"));
        verify(invoiceMapper, never()).updateById(any(ApInvoice.class));
    }

    @Test
    void reverseReportsCasConflict()
    {
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(writeoffMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "并发"));

        assertTrue(exception.getMessage().contains("已被他人反核销"));
        verify(invoiceMapper, never()).updateById(any(ApInvoice.class));
    }

    @Test
    void selectByInvoiceIdLoadsPaymentSnapshot()
    {
        when(writeoffMapper.selectList(any())).thenReturn(new java.util.ArrayList<>(List.of(writeoff())));
        when(paymentMapper.selectBatchIds(any())).thenReturn(List.of(payment()));

        List<ApWriteoff> writeoffs = service.selectByInvoiceId(1L);

        assertEquals(1, writeoffs.size());
        assertEquals("PY-202612-00002", writeoffs.get(0).getPaymentNo());
        assertEquals(LocalDate.of(2026, 12, 8), writeoffs.get(0).getPaymentDate());
    }

    @Test
    void selectByPaymentIdLoadsInvoiceSnapshot()
    {
        when(writeoffMapper.selectList(any())).thenReturn(new java.util.ArrayList<>(List.of(writeoff())));
        when(invoiceMapper.selectBatchIds(any())).thenReturn(List.of(invoice()));

        List<ApWriteoff> writeoffs = service.selectByPaymentId(2L);

        assertEquals(1, writeoffs.size());
        assertEquals("AP-202612-00001", writeoffs.get(0).getInvoiceNo());
        assertEquals(LocalDate.of(2026, 12, 5), writeoffs.get(0).getInvoiceDate());
    }

    private ApWriteoffRequest request(String amount)
    {
        ApWriteoffRequest request = new ApWriteoffRequest();
        request.setInvoiceId(1L);
        request.setPaymentId(2L);
        request.setAmount(new BigDecimal(amount));
        request.setWriteOffDate(LocalDate.of(2026, 12, 10));
        return request;
    }

    private ApInvoice invoice()
    {
        ApInvoice invoice = new ApInvoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("AP-202612-00001");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 5));
        invoice.setStatus(FinanceConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("1000.000000"));
        invoice.setPaidAmount(new BigDecimal("200.000000"));
        invoice.setOutstandingAmount(new BigDecimal("800.000000"));
        invoice.setIsDeleted(0);
        return invoice;
    }

    private ApPayment payment()
    {
        ApPayment payment = new ApPayment();
        payment.setId(2L);
        payment.setPaymentNo("PY-202612-00002");
        payment.setPaymentDate(LocalDate.of(2026, 12, 8));
        payment.setStatus(FinanceConstants.VOUCHER_POSTED);
        payment.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        payment.setAmount(new BigDecimal("500.000000"));
        payment.setAppliedAmount(new BigDecimal("100.000000"));
        payment.setUnappliedAmount(new BigDecimal("400.000000"));
        payment.setIsDeleted(0);
        return payment;
    }

    private ApWriteoff writeoff()
    {
        ApWriteoff writeoff = new ApWriteoff();
        writeoff.setId(300L);
        writeoff.setInvoiceId(1L);
        writeoff.setPaymentId(2L);
        writeoff.setWriteOffAmount(new BigDecimal("300.000000"));
        writeoff.setWriteOffDate(LocalDate.of(2026, 12, 10));
        writeoff.setStatus(FinanceConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        return writeoff;
    }
}
