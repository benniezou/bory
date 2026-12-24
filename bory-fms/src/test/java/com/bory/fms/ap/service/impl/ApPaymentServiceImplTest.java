package com.bory.fms.ap.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.ap.mapper.ApPaymentMapper;
import com.bory.fms.ap.service.IApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.ap.support.ApVoucherSupport;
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

/** 应付付款单：金额>0、unapplied=amount、过账走 AP_PAYMENT 模板、零核销才可红冲 */
class ApPaymentServiceImplTest
{
    @Mock
    private ApPaymentMapper paymentMapper;
    @Mock
    private IApWriteoffService writeoffService;
    @Mock
    private ApVoucherSupport apVoucherSupport;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private ApPaymentServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
    }

    @Test
    void saveCreatesDraftWithUnappliedAmount()
    {
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_AP_PAYMENT), anyMap()))
                .thenReturn("PY-202612-00001");
        when(paymentMapper.insert(any(ApPayment.class))).thenAnswer(invocation -> {
            invocation.<ApPayment>getArgument(0).setId(200L);
            return 1;
        });

        Long id = service.save(request());

        assertEquals(200L, id);
        ArgumentCaptor<ApPayment> captor = ArgumentCaptor.forClass(ApPayment.class);
        verify(paymentMapper).insert(captor.capture());
        ApPayment saved = captor.getValue();
        assertEquals(FinanceConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals(FinanceConstants.CURRENCY_CNY, saved.getCurrencyCode());
        assertTrue(AmountUtils.equals(new BigDecimal("500"), saved.getAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), saved.getUnappliedAmount()));
        assertTrue(AmountUtils.isZero(saved.getAppliedAmount()));
    }

    @Test
    void saveRejectsZeroAmount()
    {
        ApPaymentSaveRequest request = request();
        request.setAmount(BigDecimal.ZERO);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("大于 0"));
        verify(paymentMapper, never()).insert(any(ApPayment.class));
    }

    @Test
    void saveRejectsNonCny()
    {
        ApPaymentSaveRequest request = request();
        request.setCurrencyCode("USD");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("本位币"));
        verify(paymentMapper, never()).insert(any(ApPayment.class));
    }

    @Test
    void postGeneratesVoucherAndUpdatesStatus()
    {
        ApPayment payment = payment(FinanceConstants.VOUCHER_REVIEWED);
        when(paymentMapper.selectForUpdate(9L)).thenReturn(payment);
        when(apVoucherSupport.postPaymentVoucher(eq(9L), eq("PY-202612-00009"),
                eq(LocalDate.of(2026, 12, 8)), anyString(), any(BigDecimal.class))).thenReturn(902L);
        when(paymentMapper.update(any(), any())).thenReturn(1);

        service.post(9L);

        verify(apVoucherSupport).postPaymentVoucher(eq(9L), eq("PY-202612-00009"),
                eq(LocalDate.of(2026, 12, 8)),
                org.mockito.ArgumentMatchers.contains("供应商A"), any(BigDecimal.class));
        verify(paymentMapper).update(any(), any());
    }

    @Test
    void postRejectsUnreviewedPayment()
    {
        when(paymentMapper.selectForUpdate(9L)).thenReturn(payment(FinanceConstants.VOUCHER_DRAFT));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(9L));

        assertTrue(exception.getMessage().contains("只有已审核付款单可以过账"));
        verify(apVoucherSupport, never()).postPaymentVoucher(any(), any(), any(), any(), any());
    }

    @Test
    void reverseRejectsWhenApplied()
    {
        ApPayment payment = payment(FinanceConstants.VOUCHER_POSTED);
        payment.setAppliedAmount(new BigDecimal("100.000000"));
        payment.setVoucherId(600L);
        when(paymentMapper.selectForUpdate(9L)).thenReturn(payment);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(9L, "红冲"));

        assertTrue(exception.getMessage().contains("反核销"));
        verify(apVoucherSupport, never()).reverseVoucher(any(), any());
    }

    @Test
    void reverseDelegatesVoucherReversal()
    {
        ApPayment payment = payment(FinanceConstants.VOUCHER_POSTED);
        payment.setVoucherId(600L);
        when(paymentMapper.selectForUpdate(9L)).thenReturn(payment);
        when(apVoucherSupport.reverseVoucher(600L, "错付")).thenReturn(903L);
        when(paymentMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(9L, "错付");

        assertEquals(903L, reversalId);
        verify(apVoucherSupport).reverseVoucher(600L, "错付");
    }

    @Test
    void reviewReportsConcurrentChange()
    {
        when(paymentMapper.selectById(9L)).thenReturn(payment(FinanceConstants.VOUCHER_DRAFT));
        when(paymentMapper.update(any(), any())).thenReturn(0);

        assertThrows(ServiceException.class, () -> service.review(9L));
    }

    @Test
    void deleteRejectsNonDraft()
    {
        when(paymentMapper.selectById(9L)).thenReturn(payment(FinanceConstants.VOUCHER_REVIEWED));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.delete(9L));

        assertTrue(exception.getMessage().contains("只有草稿付款单可以删除"));
    }

    private ApPaymentSaveRequest request()
    {
        ApPaymentSaveRequest request = new ApPaymentSaveRequest();
        request.setPaymentDate(LocalDate.of(2026, 12, 8));
        request.setSupplierName("供应商A");
        request.setPaymentMethod("电汇");
        request.setAmount(new BigDecimal("500"));
        return request;
    }

    private ApPayment payment(String status)
    {
        ApPayment payment = new ApPayment();
        payment.setId(9L);
        payment.setPaymentNo("PY-202612-00009");
        payment.setPaymentDate(LocalDate.of(2026, 12, 8));
        payment.setSupplierName("供应商A");
        payment.setStatus(status);
        payment.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        payment.setAmount(new BigDecimal("500.000000"));
        payment.setAppliedAmount(BigDecimal.ZERO);
        payment.setUnappliedAmount(new BigDecimal("500.000000"));
        payment.setIsDeleted(0);
        return payment;
    }
}
