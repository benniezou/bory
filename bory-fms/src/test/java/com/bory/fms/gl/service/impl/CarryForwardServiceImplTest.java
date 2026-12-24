package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.GlVoucherSource;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.gl.mapper.GlVoucherSourceMapper;
import com.bory.fms.gl.support.CarryForwardSupport;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * 期末结转（账结法）：损益余额逐科目反向冲平、本年利润按方向对冲、
 * 审核即过账，以及未过账凭证/重复结转/外币损益/无余额四类拒绝。
 */
class CarryForwardServiceImplTest
{
    private static final Long PERIOD_ID = 10L;
    private static final Long VOUCHER_ID = 900L;
    private static final Long PROFIT_SUBJECT_ID = 32L;

    @Mock
    private GlVoucherMapper voucherMapper;
    @Mock
    private GlVoucherLineMapper lineMapper;
    @Mock
    private GlVoucherSourceMapper sourceMapper;
    @Mock
    private GlSubjectMapper subjectMapper;
    @Mock
    private CarryForwardSupport carrySupport;
    @Mock
    private VoucherPostingSupport postingSupport;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private CarryForwardServiceImpl service;

    private GlPeriod period;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        period = new GlPeriod();
        period.setId(PERIOD_ID);
        period.setFiscalYear(2026);
        period.setPeriodNo(2);
        period.setStartDate(LocalDate.of(2026, 2, 1));
        period.setEndDate(LocalDate.of(2026, 2, 28));
        period.setPeriodStatus(FinanceConstants.PERIOD_OPEN);
        when(postingSupport.lockOpenPeriod(PERIOD_ID)).thenReturn(period);
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(carrySupport.hasPostedCarryVoucher(PERIOD_ID)).thenReturn(false);
        when(carrySupport.foreignProfitBalances(PERIOD_ID)).thenReturn(List.of());
        when(subjectMapper.selectOne(any())).thenReturn(profitSubject());
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00009");
        when(sourceMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            GlVoucher voucher = invocation.getArgument(0);
            voucher.setId(VOUCHER_ID);
            return 1;
        }).when(voucherMapper).insert(any(GlVoucher.class));
        doAnswer(invocation -> {
            GlVoucherLine line = invocation.getArgument(0);
            line.setId(1000L + line.getLineNo());
            return 1;
        }).when(lineMapper).insert(any(GlVoucherLine.class));
    }

    @Test
    void carryForwardZeroesProfitBalancesAndPostsImmediately()
    {
        when(carrySupport.pendingProfitBalances(PERIOD_ID)).thenReturn(List.of(
                balance(37L, "6001", "主营业务收入", "0", "100"),
                balance(45L, "6602", "管理费用", "40", "0")));

        Long voucherId = service.carryForward(PERIOD_ID);

        assertEquals(VOUCHER_ID, voucherId);
        ArgumentCaptor<GlVoucher> voucherCaptor = ArgumentCaptor.forClass(GlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        GlVoucher voucher = voucherCaptor.getValue();
        assertEquals(FinanceConstants.VOUCHER_REVIEWED, voucher.getStatus());
        assertEquals(FinanceConstants.VOUCHER_TYPE_GENERAL, voucher.getVoucherType());
        assertEquals(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY, voucher.getSourceType());
        assertEquals(PERIOD_ID, voucher.getSourceId());
        assertEquals(LocalDate.of(2026, 2, 28), voucher.getVoucherDate());
        assertEquals("PV-202602-00009", voucher.getVoucherNo());
        // 收入 100 借记 + 成本费用 40 贷记，两侧合计都是 140
        assertEquals(0, new BigDecimal("140").compareTo(voucher.getTotalDebit()));
        assertEquals(0, new BigDecimal("140").compareTo(voucher.getTotalCredit()));

        ArgumentCaptor<GlVoucherLine> lineCaptor = ArgumentCaptor.forClass(GlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(4)).insert(lineCaptor.capture());
        List<GlVoucherLine> lines = lineCaptor.getAllValues();
        // 收入类期末贷方余额 → 借记该科目
        assertEquals(37L, lines.get(0).getSubjectId());
        assertEquals(0, new BigDecimal("100").compareTo(lines.get(0).getDebitAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(0).getCreditAmount()));
        // 费用类期末借方余额 → 贷记该科目
        assertEquals(45L, lines.get(1).getSubjectId());
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(1).getDebitAmount()));
        assertEquals(0, new BigDecimal("40").compareTo(lines.get(1).getCreditAmount()));
        // 本年利润：收入结转贷记 100，成本费用结转借记 40
        assertEquals(PROFIT_SUBJECT_ID, lines.get(2).getSubjectId());
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(2).getDebitAmount()));
        assertEquals(0, new BigDecimal("100").compareTo(lines.get(2).getCreditAmount()));
        assertEquals(PROFIT_SUBJECT_ID, lines.get(3).getSubjectId());
        assertEquals(0, new BigDecimal("40").compareTo(lines.get(3).getDebitAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(3).getCreditAmount()));
        assertEquals(VOUCHER_ID, lines.get(0).getVoucherId());
        assertEquals(FinanceConstants.CURRENCY_CNY, lines.get(0).getCurrencyCode());

        ArgumentCaptor<GlVoucherSource> sourceCaptor = ArgumentCaptor.forClass(GlVoucherSource.class);
        verify(sourceMapper).insert(sourceCaptor.capture());
        assertEquals("FMS:CLOSE_CARRY:" + PERIOD_ID + ":1", sourceCaptor.getValue().getSourceKey());
        assertEquals(FinanceConstants.SOURCE_SYSTEM, sourceCaptor.getValue().getSourceSystem());

        ArgumentCaptor<List<GlVoucherLine>> postedLines = ArgumentCaptor.forClass(List.class);
        verify(postingSupport).post(eq(voucher), postedLines.capture());
        assertEquals(4, postedLines.getValue().size());
    }

    @Test
    void carryForwardOmitsProfitLineForMissingDirection()
    {
        when(carrySupport.pendingProfitBalances(PERIOD_ID)).thenReturn(List.of(
                balance(37L, "6001", "主营业务收入", "0", "100")));

        service.carryForward(PERIOD_ID);

        ArgumentCaptor<GlVoucherLine> lineCaptor = ArgumentCaptor.forClass(GlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        assertEquals(PROFIT_SUBJECT_ID, lineCaptor.getAllValues().get(1).getSubjectId());
        assertEquals(0, new BigDecimal("100").compareTo(
                lineCaptor.getAllValues().get(1).getCreditAmount()));
    }

    @Test
    void carryForwardRejectsUnpostedVouchers()
    {
        when(voucherMapper.selectCount(any())).thenReturn(2L);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.carryForward(PERIOD_ID));
        assertTrue(exception.getMessage().contains("2 张草稿/已审核凭证未过账"));
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
        verify(postingSupport, never()).post(any(), any());
    }

    @Test
    void carryForwardRejectsDuplicatedCarry()
    {
        when(carrySupport.hasPostedCarryVoucher(PERIOD_ID)).thenReturn(true);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.carryForward(PERIOD_ID));
        assertTrue(exception.getMessage().contains("不能重复结转"));
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
    }

    @Test
    void carryForwardRejectsForeignCurrencyProfitBalance()
    {
        when(carrySupport.foreignProfitBalances(PERIOD_ID)).thenReturn(List.of(
                balance(37L, "6001", "主营业务收入", "0", "100")));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.carryForward(PERIOD_ID));
        assertTrue(exception.getMessage().contains("外币余额"));
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
    }

    @Test
    void carryForwardRejectsWhenNothingToCarry()
    {
        when(carrySupport.pendingProfitBalances(PERIOD_ID)).thenReturn(List.of());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.carryForward(PERIOD_ID));
        assertTrue(exception.getMessage().contains("没有需要结转的损益余额"));
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
    }

    @Test
    void carryForwardRejectsDisabledProfitSubject()
    {
        GlSubject disabled = profitSubject();
        disabled.setEnabled(0);
        when(subjectMapper.selectOne(any())).thenReturn(disabled);
        when(carrySupport.pendingProfitBalances(PERIOD_ID)).thenReturn(List.of(
                balance(37L, "6001", "主营业务收入", "0", "100")));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.carryForward(PERIOD_ID));
        assertTrue(exception.getMessage().contains("已停用"));
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
    }

    @Test
    void carryForwardSourceKeyGrowsAfterReversedCarry()
    {
        when(sourceMapper.selectCount(any())).thenReturn(1L);
        when(carrySupport.pendingProfitBalances(PERIOD_ID)).thenReturn(List.of(
                balance(37L, "6001", "主营业务收入", "0", "100")));

        service.carryForward(PERIOD_ID);

        ArgumentCaptor<GlVoucherSource> sourceCaptor = ArgumentCaptor.forClass(GlVoucherSource.class);
        verify(sourceMapper).insert(sourceCaptor.capture());
        assertEquals("FMS:CLOSE_CARRY:" + PERIOD_ID + ":2", sourceCaptor.getValue().getSourceKey());
    }

    private GlBalance balance(Long subjectId, String code, String name, String endingDebit,
            String endingCredit)
    {
        GlBalance balance = new GlBalance();
        balance.setSubjectId(subjectId);
        balance.setSubjectCode(code);
        balance.setSubjectName(name);
        balance.setSubjectCategory(FinanceConstants.CATEGORY_PROFIT);
        balance.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        balance.setEndingDebit(new BigDecimal(endingDebit));
        balance.setEndingCredit(new BigDecimal(endingCredit));
        return balance;
    }

    private GlSubject profitSubject()
    {
        GlSubject subject = new GlSubject();
        subject.setId(PROFIT_SUBJECT_ID);
        subject.setSubjectCode(FinanceConstants.SUBJECT_CODE_CURRENT_YEAR_PROFIT);
        subject.setSubjectName("本年利润");
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        return subject;
    }
}
