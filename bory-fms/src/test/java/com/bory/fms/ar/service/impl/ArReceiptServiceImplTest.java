package com.bory.fms.ar.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.ar.mapper.ArReceiptMapper;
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

/** 应收收款单：金额>0、unapplied=amount、过账 DR 1002 / CR 1122、零核销才可红冲 */
class ArReceiptServiceImplTest
{
    @Mock
    private ArReceiptMapper receiptMapper;
    @Mock
    private IArWriteoffService writeoffService;
    @Mock
    private ArVoucherSupport arVoucherSupport;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private ArReceiptServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
    }

    @Test
    void saveCreatesDraftWithUnappliedAmount()
    {
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_AR_RECEIPT), anyMap()))
                .thenReturn("RC-202612-00001");
        when(receiptMapper.insert(any(ArReceipt.class))).thenAnswer(invocation -> {
            invocation.<ArReceipt>getArgument(0).setId(200L);
            return 1;
        });

        Long id = service.save(request());

        assertEquals(200L, id);
        ArgumentCaptor<ArReceipt> captor = ArgumentCaptor.forClass(ArReceipt.class);
        verify(receiptMapper).insert(captor.capture());
        ArReceipt saved = captor.getValue();
        assertEquals(FinanceConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals(FinanceConstants.CURRENCY_CNY, saved.getCurrencyCode());
        assertTrue(AmountUtils.equals(new BigDecimal("500"), saved.getAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), saved.getUnappliedAmount()));
        assertTrue(AmountUtils.isZero(saved.getAppliedAmount()));
    }

    @Test
    void saveRejectsZeroAmount()
    {
        ArReceiptSaveRequest request = request();
        request.setAmount(BigDecimal.ZERO);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("大于 0"));
        verify(receiptMapper, never()).insert(any(ArReceipt.class));
    }

    @Test
    void postGeneratesVoucherAndUpdatesStatus()
    {
        ArReceipt receipt = posted("REVIEWED");
        when(receiptMapper.selectForUpdate(9L)).thenReturn(receipt);
        when(arVoucherSupport.postBusinessVoucher(eq(FinanceConstants.SOURCE_TYPE_AR_RECEIPT), eq(9L),
                eq("RC-202612-00009"), eq(LocalDate.of(2026, 12, 8)), anyString(), anyMap(),
                eq(new BigDecimal("500.000000"))))
                .thenReturn(902L);
        when(receiptMapper.update(any(), any())).thenReturn(1);

        service.post(9L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, BigDecimal>> variablesCaptor = ArgumentCaptor.forClass(Map.class);
        verify(arVoucherSupport).postBusinessVoucher(eq(FinanceConstants.SOURCE_TYPE_AR_RECEIPT), eq(9L),
                eq("RC-202612-00009"), eq(LocalDate.of(2026, 12, 8)),
                org.mockito.ArgumentMatchers.contains("应收收款"), variablesCaptor.capture(),
                eq(new BigDecimal("500.000000")));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), variablesCaptor.getValue().get("amount")));
    }

    @Test
    void reverseRejectsWhenApplied()
    {
        ArReceipt receipt = posted("POSTED");
        receipt.setAppliedAmount(new BigDecimal("100.000000"));
        receipt.setVoucherId(600L);
        when(receiptMapper.selectForUpdate(9L)).thenReturn(receipt);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(9L, "红冲"));

        assertTrue(exception.getMessage().contains("反核销"));
        verify(arVoucherSupport, never()).reverseVoucher(any(), any());
    }

    @Test
    void reverseDelegatesVoucherReversal()
    {
        ArReceipt receipt = posted("POSTED");
        receipt.setVoucherId(600L);
        when(receiptMapper.selectForUpdate(9L)).thenReturn(receipt);
        when(arVoucherSupport.reverseVoucher(600L, "错收")).thenReturn(903L);
        when(receiptMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(9L, "错收");

        assertEquals(903L, reversalId);
        verify(arVoucherSupport).reverseVoucher(600L, "错收");
    }

    @Test
    void reviewReportsConcurrentChange()
    {
        ArReceipt receipt = posted("DRAFT");
        when(receiptMapper.selectById(9L)).thenReturn(receipt);
        when(receiptMapper.update(any(), any())).thenReturn(0);

        assertThrows(ServiceException.class, () -> service.review(9L));
    }

    private ArReceiptSaveRequest request()
    {
        ArReceiptSaveRequest request = new ArReceiptSaveRequest();
        request.setReceiptDate(LocalDate.of(2026, 12, 8));
        request.setCustomerName("客户A");
        request.setReceiptMethod("电汇");
        request.setAmount(new BigDecimal("500"));
        return request;
    }

    private ArReceipt posted(String status)
    {
        ArReceipt receipt = new ArReceipt();
        receipt.setId(9L);
        receipt.setReceiptNo("RC-202612-00009");
        receipt.setReceiptDate(LocalDate.of(2026, 12, 8));
        receipt.setCustomerName("客户A");
        receipt.setStatus(status);
        receipt.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        receipt.setAmount(new BigDecimal("500.000000"));
        receipt.setAppliedAmount(BigDecimal.ZERO);
        receipt.setUnappliedAmount(new BigDecimal("500.000000"));
        receipt.setIsDeleted(0);
        return receipt;
    }
}
