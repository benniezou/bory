package com.bory.fms.ar.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.ArWriteoff;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.ar.domain.dto.ArWriteoffRequest;
import com.bory.fms.ar.mapper.ArInvoiceMapper;
import com.bory.fms.ar.mapper.ArReceiptMapper;
import com.bory.fms.ar.mapper.ArWriteoffMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * BORY-12-0339 / BORY-12-0340（AR 侧）：核销与反核销必须比对发票与收款单的客户归属，
 * 且核销日期落在已结账（CLOSED）期间时拒绝回改子账；期间 OPEN 或未建立期间时放行。
 */
class ArWriteoffOwnershipPeriodTest
{
    @Mock
    private ArWriteoffMapper writeoffMapper;
    @Mock
    private ArInvoiceMapper invoiceMapper;
    @Mock
    private ArReceiptMapper receiptMapper;
    @Mock
    private GlPeriodMapper periodMapper;

    private ArWriteoffServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        service = new ArWriteoffServiceImpl(writeoffMapper, invoiceMapper, receiptMapper,
                new VoucherPostingSupport(null, null, null, periodMapper));
    }

    @Test
    void writeOffRejectsCustomerMismatch()
    {
        ArInvoice invoice = invoice();
        invoice.setCustomerId(7L);
        ArReceipt receipt = receipt();
        receipt.setCustomerId(8L);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("300")));

        assertTrue(exception.getMessage().contains("客户"),
                "应提示客户归属不一致，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).insert(any(ArWriteoff.class));
        verify(invoiceMapper, never()).updateById(any(ArInvoice.class));
        verify(receiptMapper, never()).updateById(any(ArReceipt.class));
    }

    @Test
    void writeOffRejectsClosedPeriod()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(periodMapper.selectOne(any())).thenReturn(period(FinanceConstants.PERIOD_CLOSED));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("300")));

        assertTrue(exception.getMessage().contains("已结账"),
                "应提示期间已结账，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).insert(any(ArWriteoff.class));
    }

    @Test
    void writeOffResolvesPeriodByWriteOffDateRange()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(periodMapper.selectOne(any())).thenReturn(period(FinanceConstants.PERIOD_CLOSED));

        assertThrows(ServiceException.class, () -> service.writeOff(request("300")));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<GlPeriod>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(periodMapper).selectOne(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("start_date") && sql.contains("end_date"),
                "期间解析应按核销日期匹配起止区间，实际：" + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 10)),
                "查询参数应包含核销日期 2026-12-10");
    }

    @Test
    void writeOffAllowsOpenPeriod()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(periodMapper.selectOne(any())).thenReturn(period(FinanceConstants.PERIOD_OPEN));
        when(writeoffMapper.insert(any(ArWriteoff.class))).thenAnswer(invocation -> {
            invocation.<ArWriteoff>getArgument(0).setId(300L);
            return 1;
        });

        Long id = service.writeOff(request("300"));

        assertTrue(id == 300L);
        verify(writeoffMapper).insert(any(ArWriteoff.class));
    }

    @Test
    void writeOffAllowsMissingPeriod()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(periodMapper.selectOne(any())).thenReturn(null);
        when(writeoffMapper.insert(any(ArWriteoff.class))).thenAnswer(invocation -> {
            invocation.<ArWriteoff>getArgument(0).setId(300L);
            return 1;
        });

        service.writeOff(request("300"));

        verify(writeoffMapper).insert(any(ArWriteoff.class));
    }

    @Test
    void reverseRejectsCustomerMismatch()
    {
        ArInvoice invoice = invoice();
        invoice.setCustomerId(7L);
        ArReceipt receipt = receipt();
        receipt.setCustomerId(8L);
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "错单"));

        assertTrue(exception.getMessage().contains("客户"),
                "应提示客户归属不一致，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).update(any(), any());
        verify(invoiceMapper, never()).updateById(any(ArInvoice.class));
    }

    @Test
    void reverseRejectsClosedPeriod()
    {
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(receiptMapper.selectForUpdate(2L)).thenReturn(receipt());
        when(periodMapper.selectOne(any())).thenReturn(period(FinanceConstants.PERIOD_CLOSED));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "错单"));

        assertTrue(exception.getMessage().contains("已结账"),
                "应提示期间已结账，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).update(any(), any());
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
        invoice.setCustomerId(7L);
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
        receipt.setCustomerId(7L);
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

    private GlPeriod period(String status)
    {
        GlPeriod period = new GlPeriod();
        period.setId(900L);
        period.setFiscalYear(2026);
        period.setPeriodNo(12);
        period.setStartDate(LocalDate.of(2026, 12, 1));
        period.setEndDate(LocalDate.of(2026, 12, 31));
        period.setPeriodStatus(status);
        return period;
    }
}
