package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmApWriteoff;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.dto.ApWriteoffRequest;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmApPaymentMapper;
import com.bory.fms.mapper.FmApWriteoffMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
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

/**
 * BORY-12-0339 / BORY-12-0340（AP 侧）：核销与反核销必须比对发票与付款单的供应商归属，
 * 且核销日期落在已结账（CLOSED）期间时拒绝回改子账；期间 OPEN 或未建立期间时放行。
 */
class FmApWriteoffOwnershipPeriodTest
{
    @Mock
    private FmApWriteoffMapper writeoffMapper;
    @Mock
    private FmApInvoiceMapper invoiceMapper;
    @Mock
    private FmApPaymentMapper paymentMapper;
    @Mock
    private FmGlPeriodMapper periodMapper;

    private FmApWriteoffServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        service = new FmApWriteoffServiceImpl(writeoffMapper, invoiceMapper, paymentMapper,
                new VoucherPostingSupport(null, null, null, periodMapper));
    }

    @Test
    void writeOffRejectsSupplierMismatch()
    {
        FmApInvoice invoice = invoice();
        invoice.setSupplierId(11L);
        FmApPayment payment = payment();
        payment.setSupplierId(12L);
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("300")));

        assertTrue(exception.getMessage().contains("供应商"),
                "应提示供应商归属不一致，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).insert(any(FmApWriteoff.class));
        verify(invoiceMapper, never()).updateById(any(FmApInvoice.class));
        verify(paymentMapper, never()).updateById(any(FmApPayment.class));
    }

    @Test
    void writeOffRejectsClosedPeriod()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(periodMapper.selectOne(any())).thenReturn(period(FmsConstants.PERIOD_CLOSED));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.writeOff(request("300")));

        assertTrue(exception.getMessage().contains("已结账"),
                "应提示期间已结账，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).insert(any(FmApWriteoff.class));
    }

    @Test
    void writeOffResolvesPeriodByWriteOffDateRange()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(periodMapper.selectOne(any())).thenReturn(period(FmsConstants.PERIOD_CLOSED));

        assertThrows(ServiceException.class, () -> service.writeOff(request("300")));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<FmGlPeriod>> captor = ArgumentCaptor.forClass(Wrapper.class);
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
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(periodMapper.selectOne(any())).thenReturn(period(FmsConstants.PERIOD_OPEN));
        when(writeoffMapper.insert(any(FmApWriteoff.class))).thenAnswer(invocation -> {
            invocation.<FmApWriteoff>getArgument(0).setId(300L);
            return 1;
        });

        Long id = service.writeOff(request("300"));

        assertTrue(id == 300L);
        verify(writeoffMapper).insert(any(FmApWriteoff.class));
    }

    @Test
    void writeOffAllowsMissingPeriod()
    {
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(periodMapper.selectOne(any())).thenReturn(null);
        when(writeoffMapper.insert(any(FmApWriteoff.class))).thenAnswer(invocation -> {
            invocation.<FmApWriteoff>getArgument(0).setId(300L);
            return 1;
        });

        service.writeOff(request("300"));

        verify(writeoffMapper).insert(any(FmApWriteoff.class));
    }

    @Test
    void reverseRejectsSupplierMismatch()
    {
        FmApInvoice invoice = invoice();
        invoice.setSupplierId(11L);
        FmApPayment payment = payment();
        payment.setSupplierId(12L);
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice);
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "错单"));

        assertTrue(exception.getMessage().contains("供应商"),
                "应提示供应商归属不一致，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).update(any(), any());
        verify(invoiceMapper, never()).updateById(any(FmApInvoice.class));
    }

    @Test
    void reverseRejectsClosedPeriod()
    {
        when(writeoffMapper.selectById(300L)).thenReturn(writeoff());
        when(invoiceMapper.selectForUpdate(1L)).thenReturn(invoice());
        when(paymentMapper.selectForUpdate(2L)).thenReturn(payment());
        when(periodMapper.selectOne(any())).thenReturn(period(FmsConstants.PERIOD_CLOSED));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reverse(300L, "错单"));

        assertTrue(exception.getMessage().contains("已结账"),
                "应提示期间已结账，实际：" + exception.getMessage());
        verify(writeoffMapper, never()).update(any(), any());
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

    private FmApInvoice invoice()
    {
        FmApInvoice invoice = new FmApInvoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("AP-202612-00001");
        invoice.setSupplierId(11L);
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setAmountInclTax(new BigDecimal("1000.000000"));
        invoice.setPaidAmount(new BigDecimal("200.000000"));
        invoice.setOutstandingAmount(new BigDecimal("800.000000"));
        invoice.setIsDeleted(0);
        return invoice;
    }

    private FmApPayment payment()
    {
        FmApPayment payment = new FmApPayment();
        payment.setId(2L);
        payment.setPaymentNo("PM-202612-00002");
        payment.setSupplierId(11L);
        payment.setPaymentDate(LocalDate.of(2026, 12, 8));
        payment.setStatus(FmsConstants.VOUCHER_POSTED);
        payment.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        payment.setAmount(new BigDecimal("500.000000"));
        payment.setAppliedAmount(new BigDecimal("100.000000"));
        payment.setUnappliedAmount(new BigDecimal("400.000000"));
        payment.setIsDeleted(0);
        return payment;
    }

    private FmApWriteoff writeoff()
    {
        FmApWriteoff writeoff = new FmApWriteoff();
        writeoff.setId(300L);
        writeoff.setInvoiceId(1L);
        writeoff.setPaymentId(2L);
        writeoff.setWriteOffAmount(new BigDecimal("300.000000"));
        writeoff.setWriteOffDate(LocalDate.of(2026, 12, 10));
        writeoff.setStatus(FmsConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        return writeoff;
    }

    private FmGlPeriod period(String status)
    {
        FmGlPeriod period = new FmGlPeriod();
        period.setId(900L);
        period.setFiscalYear(2026);
        period.setPeriodNo(12);
        period.setStartDate(LocalDate.of(2026, 12, 1));
        period.setEndDate(LocalDate.of(2026, 12, 31));
        period.setPeriodStatus(status);
        return period;
    }
}
