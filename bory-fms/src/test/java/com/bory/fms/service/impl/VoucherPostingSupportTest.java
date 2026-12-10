package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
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

class VoucherPostingSupportTest
{
    @Mock
    private FmGlVoucherMapper voucherMapper;
    @Mock
    private FmGlLedgerMapper ledgerMapper;
    @Mock
    private FmGlBalanceMapper balanceMapper;
    @Mock
    private FmGlPeriodMapper periodMapper;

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
        verify(ledgerMapper, never()).insert(any(FmGlLedger.class));
    }

    @Test
    void postWritesLedgerAndCreatesBalanceFromPriorEnding()
    {
        FmGlBalance prior = new FmGlBalance();
        prior.setEndingDebit(new BigDecimal("50"));
        prior.setEndingCredit(BigDecimal.ZERO);
        when(balanceMapper.selectPriorEnding(10L, 1001L, "CNY")).thenReturn(prior);

        support.post(postedCandidate(), balancedLines());

        verify(ledgerMapper, times(2)).insert(any(FmGlLedger.class));
        ArgumentCaptor<FmGlBalance> captor = ArgumentCaptor.forClass(FmGlBalance.class);
        verify(balanceMapper, times(2)).insert(captor.capture());
        FmGlBalance debitSide = captor.getAllValues().get(0);
        assertEquals(1001L, debitSide.getSubjectId());
        assertEquals(0, new BigDecimal("50.000000").compareTo(debitSide.getOpeningDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(debitSide.getPeriodDebit()));
        assertEquals(0, new BigDecimal("150.000000").compareTo(debitSide.getEndingDebit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(debitSide.getEndingCredit()));
        FmGlBalance creditSide = captor.getAllValues().get(1);
        assertEquals(2201L, creditSide.getSubjectId());
        assertEquals(0, BigDecimal.ZERO.compareTo(creditSide.getOpeningDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(creditSide.getPeriodCredit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(creditSide.getEndingCredit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(creditSide.getEndingDebit()));
    }

    @Test
    void postAccumulatesExistingBalanceRow()
    {
        FmGlBalance existing = new FmGlBalance();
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

        ArgumentCaptor<FmGlBalance> captor = ArgumentCaptor.forClass(FmGlBalance.class);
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
        verify(balanceMapper, never()).insert(any(FmGlBalance.class));
    }

    @Test
    void lockOpenPeriodRejectsClosedPeriod()
    {
        FmGlPeriod period = period(2026, 2, FmsConstants.PERIOD_CLOSED);
        when(periodMapper.selectForUpdate(10L)).thenReturn(period);

        ServiceException exception = assertThrows(ServiceException.class, () -> support.lockOpenPeriod(10L));
        assertTrue(exception.getMessage().contains("不允许记账"));
    }

    @Test
    void ensurePriorPeriodsClosedRejectsOpenEarlierPeriod()
    {
        FmGlPeriod period = period(2026, 2, FmsConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of(period(2026, 1, FmsConstants.PERIOD_OPEN)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.ensurePriorPeriodsClosed(period));
        assertTrue(exception.getMessage().contains("2026-01"));
        assertTrue(exception.getMessage().contains("尚未结账"));
    }

    @Test
    void ensurePriorPeriodsClosedChecksPreviousDecemberForJanuary()
    {
        FmGlPeriod january = period(2026, 1, FmsConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(periodMapper.selectOne(any())).thenReturn(period(2025, 12, FmsConstants.PERIOD_OPEN));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.ensurePriorPeriodsClosed(january));
        assertTrue(exception.getMessage().contains("2025-12"));
    }

    @Test
    void ensurePriorPeriodsClosedPassesWhenEarlierPeriodsClosed()
    {
        FmGlPeriod period = period(2026, 2, FmsConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of(period(2026, 1, FmsConstants.PERIOD_CLOSED)));

        support.ensurePriorPeriodsClosed(period);
    }

    @Test
    void recomputeEndingKeepsSingleDirectionForNegativeNet()
    {
        FmGlBalance balance = new FmGlBalance();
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
        FmGlBalance balance = new FmGlBalance();
        balance.setOpeningDebit(BigDecimal.ZERO);
        balance.setOpeningCredit(new BigDecimal("30"));
        balance.setPeriodDebit(new BigDecimal("100"));
        balance.setPeriodCredit(BigDecimal.ZERO);

        VoucherPostingSupport.recomputeEnding(balance);

        assertEquals(0, new BigDecimal("70.000000").compareTo(balance.getEndingDebit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getEndingCredit()));
    }

    private FmGlVoucher postedCandidate()
    {
        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setId(7L);
        voucher.setPeriodId(10L);
        voucher.setVoucherDate(LocalDate.of(2026, 2, 10));
        voucher.setStatus(FmsConstants.VOUCHER_REVIEWED);
        return voucher;
    }

    private List<FmGlVoucherLine> balancedLines()
    {
        FmGlVoucherLine debit = new FmGlVoucherLine();
        debit.setId(600L);
        debit.setVoucherId(7L);
        debit.setLineNo(1);
        debit.setSubjectId(1001L);
        debit.setCurrencyCode("CNY");
        debit.setDebitAmount(new BigDecimal("100"));
        debit.setCreditAmount(BigDecimal.ZERO);
        debit.setLocalDebitAmount(new BigDecimal("100"));
        debit.setLocalCreditAmount(BigDecimal.ZERO);
        FmGlVoucherLine credit = new FmGlVoucherLine();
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

    private FmGlPeriod period(int year, int no, String status)
    {
        FmGlPeriod period = new FmGlPeriod();
        period.setId((long) (year * 100 + no));
        period.setFiscalYear(year);
        period.setPeriodNo(no);
        period.setPeriodStatus(status);
        return period;
    }
}
