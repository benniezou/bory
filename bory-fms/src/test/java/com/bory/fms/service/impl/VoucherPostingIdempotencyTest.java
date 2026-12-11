package com.bory.fms.service.impl;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * 凭证重复过账幂等窗口：CAS 只允许 REVIEWED→POSTED 一次，
 * 重放请求（携带旧快照）在写任何明细账/余额之前被拒；
 * 同一分录已有明细账时在写余额之前再次被拒。
 */
class VoucherPostingIdempotencyTest
{
    private static final Long PERIOD_ID = 10L;
    private static final Long VOUCHER_ID = 1001L;
    private static final Long SUBJECT_DEBIT = 300L;
    private static final Long SUBJECT_CREDIT = 301L;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FmGlVoucher.class);
        TableInfoHelper.initTableInfo(assistant, FmGlLedger.class);
        TableInfoHelper.initTableInfo(assistant, FmGlPeriod.class);
    }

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
    }

    @Test
    void replayOfReviewedSnapshotIsRejectedByCasBeforeAnyLedgerOrBalanceWrite()
    {
        when(voucherMapper.update(any(), any())).thenReturn(1, 0);
        when(ledgerMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(eq(PERIOD_ID), anyLong(), anyString())).thenReturn(null);
        when(balanceMapper.selectPriorEnding(eq(PERIOD_ID), anyLong(), anyString())).thenReturn(null);

        support.post(voucher(), balancedLines());

        ServiceException ex = assertThrows(ServiceException.class, () -> support.post(voucher(), balancedLines()));

        assertEquals("凭证状态已被他人变更，只有已审核凭证才能过账", ex.getMessage());
        verify(voucherMapper, times(2)).update(any(), any());
        ArgumentCaptor<FmGlLedger> ledgerCaptor = ArgumentCaptor.forClass(FmGlLedger.class);
        verify(ledgerMapper, times(2)).insert(ledgerCaptor.capture());
        assertEquals(2, ledgerCaptor.getAllValues().size());
        ArgumentCaptor<FmGlBalance> balanceCaptor = ArgumentCaptor.forClass(FmGlBalance.class);
        verify(balanceMapper, times(2)).insert(balanceCaptor.capture());
        FmGlBalance debitBalance = bySubject(balanceCaptor.getAllValues(), SUBJECT_DEBIT);
        FmGlBalance creditBalance = bySubject(balanceCaptor.getAllValues(), SUBJECT_CREDIT);
        assertEquals(0, debitBalance.getPeriodDebit().compareTo(new BigDecimal("100.00")));
        assertEquals(0, creditBalance.getPeriodCredit().compareTo(new BigDecimal("100.00")));
    }

    @Test
    void existingLedgerLineBlocksPostingBeforeAnyBalanceWrite()
    {
        when(voucherMapper.update(any(), any())).thenReturn(1);
        when(ledgerMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> support.post(voucher(), balancedLines()));

        assertEquals("凭证明细已存在明细账记录，不能重复过账", ex.getMessage());
        verify(voucherMapper, times(1)).update(any(), any());
        verify(ledgerMapper, never()).insert(any(FmGlLedger.class));
        verify(balanceMapper, never()).insert(any(FmGlBalance.class));
        verify(balanceMapper, never()).updateById(any(FmGlBalance.class));
    }

    @Test
    void replayCannotAccumulateExistingBalanceTwice()
    {
        FmGlBalance existing = new FmGlBalance();
        existing.setId(88L);
        existing.setPeriodId(PERIOD_ID);
        existing.setSubjectId(SUBJECT_DEBIT);
        existing.setCurrencyCode("CNY");
        existing.setOpeningDebit(new BigDecimal("0.00"));
        existing.setOpeningCredit(new BigDecimal("0.00"));
        existing.setPeriodDebit(new BigDecimal("50.00"));
        existing.setPeriodCredit(new BigDecimal("0.00"));
        existing.setEndingDebit(new BigDecimal("50.00"));
        existing.setEndingCredit(new BigDecimal("0.00"));

        when(voucherMapper.update(any(), any())).thenReturn(1, 0);
        when(ledgerMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(PERIOD_ID, SUBJECT_DEBIT, "CNY")).thenReturn(existing);
        when(balanceMapper.selectForUpdate(PERIOD_ID, SUBJECT_CREDIT, "CNY")).thenReturn(null);
        when(balanceMapper.selectPriorEnding(eq(PERIOD_ID), anyLong(), anyString())).thenReturn(null);

        support.post(voucher(), balancedLines());
        assertThrows(ServiceException.class, () -> support.post(voucher(), balancedLines()));

        verify(balanceMapper, times(1)).updateById(existing);
        assertEquals(0, existing.getPeriodDebit().compareTo(new BigDecimal("150.00")));
        assertEquals(0, existing.getEndingDebit().compareTo(new BigDecimal("150.00")));
        verify(balanceMapper, times(1)).insert(any(FmGlBalance.class));
    }

    private static FmGlVoucher voucher()
    {
        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setId(VOUCHER_ID);
        voucher.setPeriodId(PERIOD_ID);
        voucher.setVoucherDate(LocalDate.of(2026, 12, 11));
        voucher.setStatus(com.bory.fms.constant.FmsConstants.VOUCHER_REVIEWED);
        return voucher;
    }

    private static List<FmGlVoucherLine> balancedLines()
    {
        FmGlVoucherLine debit = new FmGlVoucherLine();
        debit.setId(2001L);
        debit.setVoucherId(VOUCHER_ID);
        debit.setSubjectId(SUBJECT_DEBIT);
        debit.setCurrencyCode("CNY");
        debit.setDebitAmount(new BigDecimal("100.00"));
        debit.setCreditAmount(new BigDecimal("0.00"));
        debit.setLocalDebitAmount(new BigDecimal("100.00"));
        debit.setLocalCreditAmount(new BigDecimal("0.00"));

        FmGlVoucherLine credit = new FmGlVoucherLine();
        credit.setId(2002L);
        credit.setVoucherId(VOUCHER_ID);
        credit.setSubjectId(SUBJECT_CREDIT);
        credit.setCurrencyCode("CNY");
        credit.setDebitAmount(new BigDecimal("0.00"));
        credit.setCreditAmount(new BigDecimal("100.00"));
        credit.setLocalDebitAmount(new BigDecimal("0.00"));
        credit.setLocalCreditAmount(new BigDecimal("100.00"));
        return Arrays.asList(debit, credit);
    }

    private static FmGlBalance bySubject(List<FmGlBalance> balances, Long subjectId)
    {
        return balances.stream()
                .filter(balance -> subjectId.equals(balance.getSubjectId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少科目 " + subjectId + " 的余额行"));
    }
}
