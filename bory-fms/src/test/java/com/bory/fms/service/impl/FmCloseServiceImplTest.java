package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlClose;
import com.bory.fms.domain.FmGlCloseLog;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.dto.ClosePrecheckResult;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmApPaymentMapper;
import com.bory.fms.mapper.FmArInvoiceMapper;
import com.bory.fms.mapper.FmArReceiptMapper;
import com.bory.fms.mapper.FmGlCloseLogMapper;
import com.bory.fms.mapper.FmGlCloseMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.support.CarryForwardSupport;
import com.bory.fms.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 结账预检必须诚实：未过账凭证/借贷不平/前期间未结账都会阻断；
 * 已上线的 AR/AP 模块按本期未过账单据数阻断，COST/CASH 未上线时标记 skipped，不能伪装成通过。
 */
class FmCloseServiceImplTest
{
    @Mock
    private FmGlPeriodMapper periodMapper;
    @Mock
    private FmGlVoucherMapper voucherMapper;
    @Mock
    private FmGlLedgerMapper ledgerMapper;
    @Mock
    private FmGlCloseMapper closeMapper;
    @Mock
    private FmGlCloseLogMapper closeLogMapper;
    @Mock
    private FmArInvoiceMapper arInvoiceMapper;
    @Mock
    private FmArReceiptMapper arReceiptMapper;
    @Mock
    private FmApInvoiceMapper apInvoiceMapper;
    @Mock
    private FmApPaymentMapper apPaymentMapper;
    @Mock
    private CarryForwardSupport carrySupport;

    @InjectMocks
    private FmCloseServiceImpl service;

    private FmGlPeriod february;
    private FmGlClose storedClose;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        february = new FmGlPeriod();
        february.setId(2L);
        february.setFiscalYear(2026);
        february.setPeriodNo(2);
        february.setStartDate(LocalDate.of(2026, 2, 1));
        february.setEndDate(LocalDate.of(2026, 2, 28));
        february.setPeriodStatus(FmsConstants.PERIOD_OPEN);
        when(periodMapper.selectById(2L)).thenReturn(february);
        when(periodMapper.selectForUpdate(2L)).thenReturn(february);
        when(carrySupport.pendingProfitBalances(2L)).thenReturn(List.of());
        when(carrySupport.hasPostedCarryVoucher(2L)).thenReturn(false);
        // 模拟单行存储：预检插入后，结账阶段能读到同一行并升级为 CLOSED
        storedClose = null;
        when(closeMapper.selectOne(any())).thenAnswer(invocation -> storedClose);
        when(closeMapper.insert(any(FmGlClose.class))).thenAnswer(invocation -> {
            storedClose = invocation.getArgument(0);
            return 1;
        });
    }

    @Test
    void precheckBlocksOnUnpostedVoucher()
    {
        when(voucherMapper.selectCount(any())).thenReturn(1L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item unposted = findByCode(result, "VOUCHER_UNPOSTED");
        assertFalse(unposted.isPassed());
        assertTrue(unposted.isSkipped() == false);
        assertTrue(unposted.getDetail().contains("1 张"));
        ClosePrecheckResult.Item ar = findByCode(result, "AR_CHECK");
        assertFalse(ar.isSkipped());
        assertTrue(ar.isPassed());
        ArgumentCaptor<FmGlClose> captor = ArgumentCaptor.forClass(FmGlClose.class);
        verify(closeMapper).insert(captor.capture());
        assertEquals(FmsConstants.CLOSE_BLOCKED, captor.getValue().getCloseStatus());
        assertEquals(0, captor.getValue().getVoucherChecked());
    }

    @Test
    void precheckBlocksOnUnbalancedLedger()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(new BigDecimal("100.000000"));
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(new BigDecimal("99.000000"));
        when(periodMapper.selectList(any())).thenReturn(List.of());

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        assertFalse(findByCode(result, "VOUCHER_BALANCED").isPassed());
    }

    @Test
    void precheckBlocksWhenPreviousPeriodOpen()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        FmGlPeriod january = new FmGlPeriod();
        january.setId(1L);
        january.setFiscalYear(2026);
        january.setPeriodNo(1);
        january.setPeriodStatus(FmsConstants.PERIOD_OPEN);
        when(periodMapper.selectList(any())).thenReturn(List.of(january));

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item prior = findByCode(result, "PRIOR_CLOSED");
        assertFalse(prior.isPassed());
        assertTrue(prior.getDetail().contains("2026-01"));
    }

    @Test
    void precheckBlocksWhenProfitNotCarried()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(carrySupport.pendingProfitBalances(2L)).thenReturn(List.of(profitBalance()));

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item carried = findByCode(result, "PERIOD_CARRIED");
        assertFalse(carried.isPassed());
        assertFalse(carried.isSkipped());
        assertTrue(carried.getDetail().contains("尚未结转"));
        assertTrue(carried.getDetail().contains("6001"));
    }

    @Test
    void precheckBlocksWhenProfitPostedAfterCarry()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(carrySupport.pendingProfitBalances(2L)).thenReturn(List.of(profitBalance()));
        when(carrySupport.hasPostedCarryVoucher(2L)).thenReturn(true);

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item carried = findByCode(result, "PERIOD_CARRIED");
        assertFalse(carried.isPassed());
        assertTrue(carried.getDetail().contains("红字冲销结转凭证"));
    }

    @Test
    void precheckPassesCarryItemWhenNothingToCarry()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());

        ClosePrecheckResult result = service.precheck(2L);

        assertTrue(result.isReady());
        ClosePrecheckResult.Item carried = findByCode(result, "PERIOD_CARRIED");
        assertTrue(carried.isPassed());
        assertTrue(carried.getDetail().contains("无需结转"));
    }

    @Test
    void precheckBlocksOnUnpostedArDocuments()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(arInvoiceMapper.selectCount(any())).thenReturn(1L);
        when(arReceiptMapper.selectCount(any())).thenReturn(2L);

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item ar = findByCode(result, "AR_CHECK");
        assertFalse(ar.isPassed());
        assertFalse(ar.isSkipped());
        assertTrue(ar.getDetail().contains("3 张"));
        assertTrue(ar.getDetail().contains("发票 1"));
        assertTrue(ar.getDetail().contains("收款单 2"));
        ClosePrecheckResult.Item ap = findByCode(result, "AP_CHECK");
        assertTrue(ap.isPassed());
    }

    @Test
    void precheckBlocksOnUnpostedApDocuments()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(apInvoiceMapper.selectCount(any())).thenReturn(2L);
        when(apPaymentMapper.selectCount(any())).thenReturn(1L);

        ClosePrecheckResult result = service.precheck(2L);

        assertFalse(result.isReady());
        ClosePrecheckResult.Item ap = findByCode(result, "AP_CHECK");
        assertFalse(ap.isPassed());
        assertFalse(ap.isSkipped());
        assertTrue(ap.getDetail().contains("3 张"));
        assertTrue(ap.getDetail().contains("发票 2"));
        assertTrue(ap.getDetail().contains("付款单 1"));
        ClosePrecheckResult.Item ar = findByCode(result, "AR_CHECK");
        assertTrue(ar.isPassed());
    }

    @Test
    void precheckPassesRevenueAndPayableGatesWhenAllPosted()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(arInvoiceMapper.selectCount(any())).thenReturn(0L);
        when(arReceiptMapper.selectCount(any())).thenReturn(0L);
        when(apInvoiceMapper.selectCount(any())).thenReturn(0L);
        when(apPaymentMapper.selectCount(any())).thenReturn(0L);

        ClosePrecheckResult result = service.precheck(2L);

        assertTrue(result.isReady());
        assertTrue(findByCode(result, "AR_CHECK").isPassed());
        assertTrue(findByCode(result, "AP_CHECK").isPassed());
        assertTrue(findByCode(result, "COST_CHECK").isSkipped());
        assertTrue(findByCode(result, "CASH_CHECK").isSkipped());
    }

    @Test
    void reopenBlockedByPostedCarryVoucher()
    {
        february.setPeriodStatus(FmsConstants.PERIOD_CLOSED);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        FmGlVoucher carry = new FmGlVoucher();
        carry.setId(99L);
        carry.setPeriodId(2L);
        carry.setSourceType(FmsConstants.SOURCE_TYPE_CLOSE_CARRY);
        carry.setStatus(FmsConstants.VOUCHER_POSTED);
        when(voucherMapper.selectList(any())).thenReturn(List.of(carry));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reopen(2L, "反结账"));
        assertTrue(exception.getMessage().contains("期末结转凭证"));
        assertTrue(exception.getMessage().contains("2026-02"));
        verify(periodMapper, never()).update(any(), any());
    }

    @Test
    void closeLocksPeriodRechecksAndWritesLog()
    {
        when(voucherMapper.selectCount(any())).thenReturn(0L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());
        when(periodMapper.update(any(), any())).thenReturn(1);

        service.close(2L, "2月结账");

        verify(periodMapper).selectForUpdate(2L);
        // 预检先插入一行（READY），结账阶段升级同一行为 CLOSED；只允许一次插入、一次更新
        verify(closeMapper).insert(any(FmGlClose.class));
        ArgumentCaptor<FmGlClose> closedCaptor = ArgumentCaptor.forClass(FmGlClose.class);
        verify(closeMapper).updateById(closedCaptor.capture());
        assertEquals(FmsConstants.CLOSE_CLOSED, closedCaptor.getValue().getCloseStatus());
        assertEquals(1, closedCaptor.getValue().getVoucherChecked());
        ArgumentCaptor<FmGlCloseLog> logCaptor = ArgumentCaptor.forClass(FmGlCloseLog.class);
        verify(closeLogMapper).insert(logCaptor.capture());
        assertEquals(FmsConstants.ACTION_CLOSE, logCaptor.getValue().getActionType());
        assertEquals("2月结账", logCaptor.getValue().getActionReason());
        // 期间状态流转必须走条件更新（OPEN → CLOSED），不能整行覆盖
        verify(periodMapper).update(any(), any());
    }

    @Test
    void closeRejectsWhenPrecheckFailsAfterLock()
    {
        when(voucherMapper.selectCount(any())).thenReturn(1L);
        when(ledgerMapper.sumLocalDebit(2L)).thenReturn(BigDecimal.ZERO);
        when(ledgerMapper.sumLocalCredit(2L)).thenReturn(BigDecimal.ZERO);
        when(periodMapper.selectList(any())).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.close(2L, null));
        verify(periodMapper, never()).update(any(), any());
        verify(closeLogMapper, never()).insert(any(FmGlCloseLog.class));
    }

    @Test
    void reopenBlockedByLaterClosedPeriod()
    {
        february.setPeriodStatus(FmsConstants.PERIOD_CLOSED);
        FmGlPeriod march = new FmGlPeriod();
        march.setId(3L);
        march.setFiscalYear(2026);
        march.setPeriodNo(3);
        march.setPeriodStatus(FmsConstants.PERIOD_CLOSED);
        when(periodMapper.selectList(any())).thenReturn(List.of(march));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.reopen(2L, "反结账"));
        assertTrue(exception.getMessage().contains("2026-03"));
        verify(periodMapper, never()).update(any(), any());
    }

    @Test
    void closeRejectsClosedPeriod()
    {
        february.setPeriodStatus(FmsConstants.PERIOD_CLOSED);
        assertThrows(ServiceException.class, () -> service.close(2L, null));
        verify(closeMapper, never()).insert(any(FmGlClose.class));
    }

    private FmGlBalance profitBalance()
    {
        FmGlBalance balance = new FmGlBalance();
        balance.setSubjectId(37L);
        balance.setSubjectCode("6001");
        balance.setSubjectName("主营业务收入");
        balance.setSubjectCategory(FmsConstants.CATEGORY_PROFIT);
        balance.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        balance.setEndingDebit(BigDecimal.ZERO);
        balance.setEndingCredit(new BigDecimal("100"));
        return balance;
    }

    private ClosePrecheckResult.Item findByCode(ClosePrecheckResult result, String code)
    {
        return result.getItems().stream().filter(item -> code.equals(item.getCode())).findFirst().orElseThrow();
    }
}
