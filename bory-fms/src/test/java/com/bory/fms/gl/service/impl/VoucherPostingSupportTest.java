package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.fms.gl.support.VoucherPostingSupport;
class VoucherPostingSupportTest
{
    @Mock
    private GlVoucherMapper voucherMapper;
    @Mock
    private GlLedgerMapper ledgerMapper;
    @Mock
    private GlBalanceMapper balanceMapper;
    @Mock
    private GlPeriodMapper periodMapper;

    @InjectMocks
    private VoucherPostingSupport support;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        when(voucherMapper.update(any(), any())).thenReturn(1);
        when(ledgerMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(eq(10L), anyLong(), anyString())).thenReturn(null);
        when(balanceMapper.selectPriorEnding(eq(10L), anyLong(), anyString())).thenReturn(null);
    }

    @Test
    void postFailsWhenStatusCasMisses()
    {
        when(voucherMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.post(postedCandidate(), balancedLines()));

        assertTrue(exception.getMessage().contains("已被他人变更"));
        verify(ledgerMapper, never()).insert(any(GlLedger.class));
    }

    @Test
    void postWritesLedgerAndCreatesBalanceFromPriorEnding()
    {
        GlBalance prior = new GlBalance();
        prior.setEndingDebit(new BigDecimal("50"));
        prior.setEndingCredit(BigDecimal.ZERO);
        when(balanceMapper.selectPriorEnding(10L, 1001L, "CNY")).thenReturn(prior);

        support.post(postedCandidate(), balancedLines());

        verify(ledgerMapper, times(2)).insert(any(GlLedger.class));
        ArgumentCaptor<GlBalance> captor = ArgumentCaptor.forClass(GlBalance.class);
        verify(balanceMapper, times(2)).insert(captor.capture());
        GlBalance debitSide = captor.getAllValues().get(0);
        assertEquals(1001L, debitSide.getSubjectId());
        assertEquals(0, new BigDecimal("50.000000").compareTo(debitSide.getOpeningDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(debitSide.getPeriodDebit()));
        assertEquals(0, new BigDecimal("150.000000").compareTo(debitSide.getEndingDebit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(debitSide.getEndingCredit()));
        GlBalance creditSide = captor.getAllValues().get(1);
        assertEquals(2201L, creditSide.getSubjectId());
        assertEquals(0, BigDecimal.ZERO.compareTo(creditSide.getOpeningDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(creditSide.getPeriodCredit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(creditSide.getEndingCredit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(creditSide.getEndingDebit()));
    }

    @Test
    void postAccumulatesExistingBalanceRow()
    {
        GlBalance existing = new GlBalance();
        existing.setId(77L);
        existing.setPeriodId(10L);
        existing.setSubjectId(1001L);
        existing.setCurrencyCode("CNY");
        existing.setOpeningDebit(BigDecimal.ZERO);
        existing.setOpeningCredit(BigDecimal.ZERO);
        existing.setPeriodDebit(new BigDecimal("20.000000"));
        existing.setPeriodCredit(BigDecimal.ZERO);
        existing.setEndingDebit(new BigDecimal("20.000000"));
        existing.setEndingCredit(BigDecimal.ZERO);
        when(balanceMapper.selectForUpdate(10L, 1001L, "CNY")).thenReturn(existing);

        support.post(postedCandidate(), balancedLines());

        ArgumentCaptor<GlBalance> captor = ArgumentCaptor.forClass(GlBalance.class);
        verify(balanceMapper).updateById(captor.capture());
        assertEquals(0, new BigDecimal("120.000000").compareTo(captor.getValue().getPeriodDebit()));
        assertEquals(0, new BigDecimal("120.000000").compareTo(captor.getValue().getEndingDebit()));
    }

    @Test
    void postRejectsDuplicateLedgerEntry()
    {
        when(ledgerMapper.selectCount(any())).thenReturn(1L);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.post(postedCandidate(), balancedLines()));

        assertTrue(exception.getMessage().contains("不能重复过账"));
        verify(balanceMapper, never()).insert(any(GlBalance.class));
    }

    @Test
    void lockOpenPeriodRejectsClosedPeriod()
    {
        GlPeriod period = period(2026, 2, FinanceConstants.PERIOD_CLOSED);
        when(periodMapper.selectForUpdate(10L)).thenReturn(period);

        ServiceException exception = assertThrows(ServiceException.class, () -> support.lockOpenPeriod(10L));
        assertTrue(exception.getMessage().contains("不允许记账"));
    }

    @Test
    void ensurePriorPeriodsClosedRejectsOpenEarlierPeriod()
    {
        GlPeriod period = period(2026, 2, FinanceConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of(period(2026, 1, FinanceConstants.PERIOD_OPEN)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.ensurePriorPeriodsClosed(period));
        assertTrue(exception.getMessage().contains("2026-01"));
        assertTrue(exception.getMessage().contains("尚未结账"));
    }

    @Test
    void ensurePriorPeriodsClosedChecksPreviousDecemberForJanuary()
    {
        GlPeriod january = period(2026, 1, FinanceConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(periodMapper.selectOne(any())).thenReturn(period(2025, 12, FinanceConstants.PERIOD_OPEN));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.ensurePriorPeriodsClosed(january));
        assertTrue(exception.getMessage().contains("2025-12"));
    }

    @Test
    void ensurePriorPeriodsClosedPassesWhenEarlierPeriodsClosed()
    {
        GlPeriod period = period(2026, 2, FinanceConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of(period(2026, 1, FinanceConstants.PERIOD_CLOSED)));

        support.ensurePriorPeriodsClosed(period);
    }

    @Test
    void recomputeEndingKeepsSingleDirectionForNegativeNet()
    {
        GlBalance balance = new GlBalance();
        balance.setOpeningDebit(new BigDecimal("30"));
        balance.setOpeningCredit(BigDecimal.ZERO);
        balance.setPeriodDebit(BigDecimal.ZERO);
        balance.setPeriodCredit(new BigDecimal("100"));

        VoucherPostingSupport.recomputeEnding(balance);

        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getEndingDebit()));
        assertEquals(0, new BigDecimal("70.000000").compareTo(balance.getEndingCredit()));
    }

    @Test
    void recomputeEndingHandlesOpeningCreditOffset()
    {
        GlBalance balance = new GlBalance();
        balance.setOpeningDebit(BigDecimal.ZERO);
        balance.setOpeningCredit(new BigDecimal("30"));
        balance.setPeriodDebit(new BigDecimal("100"));
        balance.setPeriodCredit(BigDecimal.ZERO);

        VoucherPostingSupport.recomputeEnding(balance);

        assertEquals(0, new BigDecimal("70.000000").compareTo(balance.getEndingDebit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getEndingCredit()));
    }

    private GlVoucher postedCandidate()
    {
        GlVoucher voucher = new GlVoucher();
        voucher.setId(7L);
        voucher.setPeriodId(10L);
        voucher.setVoucherDate(LocalDate.of(2026, 2, 10));
        voucher.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        return voucher;
    }

    private List<GlVoucherLine> balancedLines()
    {
        GlVoucherLine debit = new GlVoucherLine();
        debit.setId(600L);
        debit.setVoucherId(7L);
        debit.setLineNo(1);
        debit.setSubjectId(1001L);
        debit.setCurrencyCode("CNY");
        debit.setDebitAmount(new BigDecimal("100"));
        debit.setCreditAmount(BigDecimal.ZERO);
        debit.setLocalDebitAmount(new BigDecimal("100"));
        debit.setLocalCreditAmount(BigDecimal.ZERO);
        GlVoucherLine credit = new GlVoucherLine();
        credit.setId(601L);
        credit.setVoucherId(7L);
        credit.setLineNo(2);
        credit.setSubjectId(2201L);
        credit.setCurrencyCode("CNY");
        credit.setDebitAmount(BigDecimal.ZERO);
        credit.setCreditAmount(new BigDecimal("100"));
        credit.setLocalDebitAmount(BigDecimal.ZERO);
        credit.setLocalCreditAmount(new BigDecimal("100"));
        return List.of(debit, credit);
    }

    private GlPeriod period(int year, int no, String status)
    {
        GlPeriod period = new GlPeriod();
        period.setId((long) (year * 100 + no));
        period.setFiscalYear(year);
        period.setPeriodNo(no);
        period.setPeriodStatus(status);
        return period;
    }
}
