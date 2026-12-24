package com.bory.fms.gl.service.impl;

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
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.support.VoucherPostingSupport;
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
        TableInfoHelper.initTableInfo(assistant, GlVoucher.class);
        TableInfoHelper.initTableInfo(assistant, GlLedger.class);
        TableInfoHelper.initTableInfo(assistant, GlPeriod.class);
    }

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
        ArgumentCaptor<GlLedger> ledgerCaptor = ArgumentCaptor.forClass(GlLedger.class);
        verify(ledgerMapper, times(2)).insert(ledgerCaptor.capture());
        assertEquals(2, ledgerCaptor.getAllValues().size());
        ArgumentCaptor<GlBalance> balanceCaptor = ArgumentCaptor.forClass(GlBalance.class);
        verify(balanceMapper, times(2)).insert(balanceCaptor.capture());
        GlBalance debitBalance = bySubject(balanceCaptor.getAllValues(), SUBJECT_DEBIT);
        GlBalance creditBalance = bySubject(balanceCaptor.getAllValues(), SUBJECT_CREDIT);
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
        verify(ledgerMapper, never()).insert(any(GlLedger.class));
        verify(balanceMapper, never()).insert(any(GlBalance.class));
        verify(balanceMapper, never()).updateById(any(GlBalance.class));
    }

    @Test
    void replayCannotAccumulateExistingBalanceTwice()
    {
        GlBalance existing = new GlBalance();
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
        verify(balanceMapper, times(1)).insert(any(GlBalance.class));
    }

    private static GlVoucher voucher()
    {
        GlVoucher voucher = new GlVoucher();
        voucher.setId(VOUCHER_ID);
        voucher.setPeriodId(PERIOD_ID);
        voucher.setVoucherDate(LocalDate.of(2026, 12, 11));
        voucher.setStatus(com.bory.fms.constant.FinanceConstants.VOUCHER_REVIEWED);
        return voucher;
    }

    private static List<GlVoucherLine> balancedLines()
    {
        GlVoucherLine debit = new GlVoucherLine();
        debit.setId(2001L);
        debit.setVoucherId(VOUCHER_ID);
        debit.setSubjectId(SUBJECT_DEBIT);
        debit.setCurrencyCode("CNY");
        debit.setDebitAmount(new BigDecimal("100.00"));
        debit.setCreditAmount(new BigDecimal("0.00"));
        debit.setLocalDebitAmount(new BigDecimal("100.00"));
        debit.setLocalCreditAmount(new BigDecimal("0.00"));

        GlVoucherLine credit = new GlVoucherLine();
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

    private static GlBalance bySubject(List<GlBalance> balances, Long subjectId)
    {
        return balances.stream()
                .filter(balance -> subjectId.equals(balance.getSubjectId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少科目 " + subjectId + " 的余额行"));
    }
}
