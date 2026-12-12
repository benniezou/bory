package com.bory.fms.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmApWriteoff;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.FmArWriteoff;
import com.bory.fms.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.domain.dto.ApWriteoffRequest;
import com.bory.fms.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.domain.dto.ArWriteoffRequest;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmApPaymentMapper;
import com.bory.fms.mapper.FmApWriteoffMapper;
import com.bory.fms.mapper.FmArInvoiceMapper;
import com.bory.fms.mapper.FmArReceiptMapper;
import com.bory.fms.mapper.FmArWriteoffMapper;
import com.bory.fms.service.IFmApWriteoffService;
import com.bory.fms.service.IFmArWriteoffService;
import com.bory.fms.support.ApVoucherSupport;
import com.bory.fms.support.ArVoucherSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.Test;

/**
 * FMS 请求级幂等（SM-5.7-002 / SM-5.7-006）：付款/收款创建与核销按 requestId 返回首次结果，
 * 不重复生成单据、不重复累加余额。
 */
class FmsRequestIdempotencyTest
{
    @Test
    void duplicateApPaymentRequestReturnsExistingDraft()
    {
        FmApPaymentMapper mapper = mock(FmApPaymentMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        FmApPaymentServiceImpl service = new FmApPaymentServiceImpl(mapper,
                mock(IFmApWriteoffService.class), mock(ApVoucherSupport.class), numberService);
        FmApPayment existing = new FmApPayment();
        existing.setId(31L);
        existing.setRequestId("pay-req-1");
        when(mapper.selectOne(any())).thenReturn(existing);

        ApPaymentSaveRequest request = new ApPaymentSaveRequest();
        request.setPaymentDate(LocalDate.of(2026, 12, 12));
        request.setSupplierName("测试供应商");
        request.setAmount(new BigDecimal("100"));
        request.setRequestId("pay-req-1");

        assertEquals(31L, service.save(request));
        verifyNoInteractions(numberService);
        verify(mapper, never()).insert(any(FmApPayment.class));
    }

    @Test
    void duplicateArReceiptRequestReturnsExistingDraft()
    {
        FmArReceiptMapper mapper = mock(FmArReceiptMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        FmArReceiptServiceImpl service = new FmArReceiptServiceImpl(mapper,
                mock(IFmArWriteoffService.class), mock(ArVoucherSupport.class), numberService);
        FmArReceipt existing = new FmArReceipt();
        existing.setId(32L);
        existing.setRequestId("rcpt-req-1");
        when(mapper.selectOne(any())).thenReturn(existing);

        ArReceiptSaveRequest request = new ArReceiptSaveRequest();
        request.setReceiptDate(LocalDate.of(2026, 12, 12));
        request.setCustomerName("测试客户");
        request.setAmount(new BigDecimal("100"));
        request.setRequestId("rcpt-req-1");

        assertEquals(32L, service.save(request));
        verifyNoInteractions(numberService);
        verify(mapper, never()).insert(any(FmArReceipt.class));
    }

    @Test
    void duplicateApWriteoffRequestDoesNotTouchBalances()
    {
        FmApWriteoffMapper writeoffMapper = mock(FmApWriteoffMapper.class);
        FmApInvoiceMapper invoiceMapper = mock(FmApInvoiceMapper.class);
        FmApPaymentMapper paymentMapper = mock(FmApPaymentMapper.class);
        FmApWriteoffServiceImpl service = new FmApWriteoffServiceImpl(writeoffMapper, invoiceMapper, paymentMapper);
        FmApInvoice invoice = new FmApInvoice();
        invoice.setId(1L);
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("100"));
        invoice.setOutstandingAmount(new BigDecimal("100"));
        invoice.setPaidAmount(BigDecimal.ZERO);
        FmApPayment payment = new FmApPayment();
        payment.setId(2L);
        payment.setStatus(FmsConstants.VOUCHER_POSTED);
        payment.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        payment.setAmount(new BigDecimal("100"));
        payment.setUnappliedAmount(new BigDecimal("100"));
        payment.setAppliedAmount(BigDecimal.ZERO);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);
        FmApWriteoff existing = new FmApWriteoff();
        existing.setId(55L);
        existing.setRequestId("wo-req-1");
        when(writeoffMapper.selectOne(any())).thenReturn(existing);

        assertEquals(55L, service.writeOff(apWriteoff()));
        verify(writeoffMapper, never()).insert(any(FmApWriteoff.class));
        verify(invoiceMapper, never()).updateById(any(FmApInvoice.class));
        verify(paymentMapper, never()).updateById(any(FmApPayment.class));
    }

    @Test
    void duplicateArWriteoffRequestDoesNotTouchBalances()
    {
        FmArWriteoffMapper writeoffMapper = mock(FmArWriteoffMapper.class);
        FmArInvoiceMapper invoiceMapper = mock(FmArInvoiceMapper.class);
        FmArReceiptMapper receiptMapper = mock(FmArReceiptMapper.class);
        FmArWriteoffServiceImpl service = new FmArWriteoffServiceImpl(writeoffMapper, invoiceMapper, receiptMapper);
        FmArInvoice invoice = new FmArInvoice();
        invoice.setId(1L);
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("100"));
        invoice.setOutstandingAmount(new BigDecimal("100"));
        invoice.setReceivedAmount(BigDecimal.ZERO);
        FmArReceipt receipt = new FmArReceipt();
        receipt.setId(2L);
        receipt.setStatus(FmsConstants.VOUCHER_POSTED);
        receipt.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        receipt.setAmount(new BigDecimal("100"));
        receipt.setUnappliedAmount(new BigDecimal("100"));
        receipt.setAppliedAmount(BigDecimal.ZERO);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);
        FmArWriteoff existing = new FmArWriteoff();
        existing.setId(56L);
        existing.setRequestId("wo-req-2");
        when(writeoffMapper.selectOne(any())).thenReturn(existing);

        assertEquals(56L, service.writeOff(arWriteoff()));
        verify(writeoffMapper, never()).insert(any(FmArWriteoff.class));
        verify(invoiceMapper, never()).updateById(any(FmArInvoice.class));
        verify(receiptMapper, never()).updateById(any(FmArReceipt.class));
    }

    private ApWriteoffRequest apWriteoff()
    {
        ApWriteoffRequest request = new ApWriteoffRequest();
        request.setInvoiceId(1L);
        request.setPaymentId(2L);
        request.setAmount(new BigDecimal("10"));
        request.setWriteOffDate(LocalDate.of(2026, 12, 12));
        request.setRequestId("wo-req-1");
        return request;
    }

    private ArWriteoffRequest arWriteoff()
    {
        ArWriteoffRequest request = new ArWriteoffRequest();
        request.setInvoiceId(1L);
        request.setReceiptId(2L);
        request.setAmount(new BigDecimal("10"));
        request.setWriteOffDate(LocalDate.of(2026, 12, 12));
        request.setRequestId("wo-req-2");
        return request;
    }
}
