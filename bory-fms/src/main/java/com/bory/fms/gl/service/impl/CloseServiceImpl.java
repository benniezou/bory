package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlClose;
import com.bory.fms.gl.domain.GlCloseLog;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.dto.ClosePrecheckResult;
import com.bory.fms.ap.mapper.ApInvoiceMapper;
import com.bory.fms.ap.mapper.ApPaymentMapper;
import com.bory.fms.ar.mapper.ArInvoiceMapper;
import com.bory.fms.ar.mapper.ArReceiptMapper;
import com.bory.fms.gl.mapper.GlCloseLogMapper;
import com.bory.fms.gl.mapper.GlCloseMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.gl.service.ICloseService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.gl.support.CarryForwardSupport;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.support.PeriodUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CloseServiceImpl implements ICloseService
{
    private final GlPeriodMapper periodMapper;
    private final GlVoucherMapper voucherMapper;
    private final GlLedgerMapper ledgerMapper;
    private final GlCloseMapper closeMapper;
    private final GlCloseLogMapper closeLogMapper;
    private final ArInvoiceMapper arInvoiceMapper;
    private final ArReceiptMapper arReceiptMapper;
    private final ApInvoiceMapper apInvoiceMapper;
    private final ApPaymentMapper apPaymentMapper;
    private final CarryForwardSupport carrySupport;

    public CloseServiceImpl(GlPeriodMapper periodMapper, GlVoucherMapper voucherMapper,
            GlLedgerMapper ledgerMapper, GlCloseMapper closeMapper, GlCloseLogMapper closeLogMapper,
            ArInvoiceMapper arInvoiceMapper, ArReceiptMapper arReceiptMapper,
            ApInvoiceMapper apInvoiceMapper, ApPaymentMapper apPaymentMapper,
            CarryForwardSupport carrySupport)
    {
        this.periodMapper = periodMapper;
        this.voucherMapper = voucherMapper;
        this.ledgerMapper = ledgerMapper;
        this.closeMapper = closeMapper;
        this.closeLogMapper = closeLogMapper;
        this.arInvoiceMapper = arInvoiceMapper;
        this.arReceiptMapper = arReceiptMapper;
        this.apInvoiceMapper = apInvoiceMapper;
        this.apPaymentMapper = apPaymentMapper;
        this.carrySupport = carrySupport;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClosePrecheckResult precheck(Long periodId)
    {
        GlPeriod period = requirePeriod(periodId);
        ClosePrecheckResult result = buildPrecheck(period);
        persistPrecheck(period, result);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long periodId, String reason)
    {
        GlPeriod locked = periodMapper.selectForUpdate(periodId);
        if (locked == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        if (!FinanceConstants.PERIOD_OPEN.equals(locked.getPeriodStatus()))
        {
            throw new ServiceException(String.format("期间 %s 当前状态为 %s，只有进行中的期间可以结账",
                    PeriodUtils.label(locked), locked.getPeriodStatus()));
        }
        // 持锁后再预检：并发录入的草稿/审核凭证会在这里被看到，而不是在锁外被漏掉
        ClosePrecheckResult result = buildPrecheck(locked);
        persistPrecheck(locked, result);
        if (!result.isReady())
        {
            throw new ServiceException(String.format("期间 %s 结账预检未通过，请先处理未通过项",
                    PeriodUtils.label(locked)));
        }

        LocalDateTime now = LocalDateTime.now();
        Long operatorId = AuditSupport.currentUserId();
        periodMapper.update(null, Wrappers.<GlPeriod>lambdaUpdate()
                .eq(GlPeriod::getId, periodId)
                .eq(GlPeriod::getPeriodStatus, FinanceConstants.PERIOD_OPEN)
                .set(GlPeriod::getPeriodStatus, FinanceConstants.PERIOD_CLOSED)
                .set(GlPeriod::getClosedAt, now)
                .set(GlPeriod::getClosedBy, operatorId)
                .set(GlPeriod::getUpdateBy, AuditSupport.currentOperator())
                .set(GlPeriod::getUpdateByName, AuditSupport.currentOperatorName()));

        GlClose close = findClose(periodId);
        if (close == null)
        {
            close = new GlClose();
            close.setPeriodId(periodId);
            close.setIsDeleted(0);
            close.setCloseStatus(FinanceConstants.CLOSE_CLOSED);
            close.setVoucherChecked(1);
            close.setArChecked(0);
            close.setApChecked(0);
            close.setCostChecked(0);
            close.setCashChecked(0);
            close.setClosedBy(operatorId);
            close.setClosedAt(now);
            AuditSupport.stampCreate(close);
            closeMapper.insert(close);
        }
        else
        {
            close.setCloseStatus(FinanceConstants.CLOSE_CLOSED);
            close.setVoucherChecked(1);
            close.setClosedBy(operatorId);
            close.setClosedAt(now);
            AuditSupport.stampUpdate(close);
            closeMapper.updateById(close);
        }
        writeLog(periodId, FinanceConstants.ACTION_CLOSE, reason, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reopen(Long periodId, String reason)
    {
        GlPeriod locked = periodMapper.selectForUpdate(periodId);
        if (locked == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        if (!FinanceConstants.PERIOD_CLOSED.equals(locked.getPeriodStatus()))
        {
            throw new ServiceException(String.format("期间 %s 尚未结账，无需反结账",
                    PeriodUtils.label(locked)));
        }
        List<GlPeriod> later = new java.util.ArrayList<>(periodMapper.selectList(
                new LambdaQueryWrapper<GlPeriod>()
                        .eq(GlPeriod::getFiscalYear, locked.getFiscalYear())
                        .gt(GlPeriod::getPeriodNo, locked.getPeriodNo())));
        later.addAll(periodMapper.selectList(new LambdaQueryWrapper<GlPeriod>()
                .gt(GlPeriod::getFiscalYear, locked.getFiscalYear())));
        for (GlPeriod candidate : later)
        {
            if (FinanceConstants.PERIOD_CLOSED.equals(candidate.getPeriodStatus()))
            {
                throw new ServiceException(String.format("后续期间 %s 已结账，需先反结账后续期间",
                        PeriodUtils.label(candidate)));
            }
        }
        requireNoPostedCarryVoucher(locked, later);

        Long operatorId = AuditSupport.currentUserId();
        periodMapper.update(null, Wrappers.<GlPeriod>lambdaUpdate()
                .eq(GlPeriod::getId, periodId)
                .eq(GlPeriod::getPeriodStatus, FinanceConstants.PERIOD_CLOSED)
                .set(GlPeriod::getPeriodStatus, FinanceConstants.PERIOD_OPEN)
                .set(GlPeriod::getClosedAt, null)
                .set(GlPeriod::getClosedBy, null)
                .set(GlPeriod::getUpdateBy, AuditSupport.currentOperator())
                .set(GlPeriod::getUpdateByName, AuditSupport.currentOperatorName()));
        GlClose close = findClose(periodId);
        if (close != null)
        {
            close.setCloseStatus(FinanceConstants.CLOSE_PENDING);
            close.setClosedBy(null);
            close.setClosedAt(null);
            AuditSupport.stampUpdate(close);
            closeMapper.updateById(close);
        }
        writeLog(periodId, FinanceConstants.ACTION_REOPEN, reason, operatorId);
    }

    @Override
    public List<GlCloseLog> selectLogs(Long periodId)
    {
        List<GlCloseLog> logs = closeLogMapper.selectList(new LambdaQueryWrapper<GlCloseLog>()
                .eq(periodId != null, GlCloseLog::getPeriodId, periodId)
                .orderByDesc(GlCloseLog::getActionAt));
        for (GlCloseLog log : logs)
        {
            GlPeriod period = periodMapper.selectById(log.getPeriodId());
            log.setPeriodName(period == null ? null : PeriodUtils.label(period));
        }
        return logs;
    }

    private ClosePrecheckResult buildPrecheck(GlPeriod period)
    {
        ClosePrecheckResult result = new ClosePrecheckResult();
        result.setPeriodId(period.getId());
        result.setPeriodName(PeriodUtils.label(period));

        Long unposted = voucherMapper.selectCount(new LambdaQueryWrapper<GlVoucher>()
                .eq(GlVoucher::getPeriodId, period.getId())
                .in(GlVoucher::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED));
        boolean voucherPassed = unposted == null || unposted == 0;
        result.getItems().add(new ClosePrecheckResult.Item("VOUCHER_UNPOSTED", "本期凭证已全部过账",
                voucherPassed, false,
                voucherPassed ? "无未过账凭证" : String.format("仍有 %d 张草稿/已审核凭证未过账", unposted)));

        BigDecimal debit = AmountUtils.scale(ledgerMapper.sumLocalDebit(period.getId()));
        BigDecimal credit = AmountUtils.scale(ledgerMapper.sumLocalCredit(period.getId()));
        boolean ledgerPassed = AmountUtils.equals(debit, credit);
        String ledgerDetail;
        if (debit.signum() == 0 && credit.signum() == 0)
        {
            ledgerDetail = "本期尚无过账分录";
        }
        else
        {
            ledgerDetail = ledgerPassed
                    ? String.format("本期借方 %s = 贷方 %s", debit.toPlainString(), credit.toPlainString())
                    : String.format("本期借方 %s ≠ 贷方 %s", debit.toPlainString(), credit.toPlainString());
        }
        result.getItems().add(new ClosePrecheckResult.Item("VOUCHER_BALANCED", "本期借贷平衡",
                ledgerPassed, false, ledgerDetail));

        String priorFail = findOpenPriorPeriod(period);
        result.getItems().add(new ClosePrecheckResult.Item("PRIOR_CLOSED", "以前期间已结账",
                priorFail == null, false, priorFail == null ? "以前期间均已结账" : priorFail));

        result.getItems().add(buildCarryItem(period));

        result.getItems().add(buildDocumentGate("AR_CHECK", "应收模块关闭检查", "应收", "收款",
                safeCount(arInvoiceMapper.selectCount(new LambdaQueryWrapper<ArInvoice>()
                        .eq(ArInvoice::getIsDeleted, 0)
                        .in(ArInvoice::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, ArInvoice::getInvoiceDate, period.getStartDate())
                        .le(period.getEndDate() != null, ArInvoice::getInvoiceDate, period.getEndDate()))),
                safeCount(arReceiptMapper.selectCount(new LambdaQueryWrapper<ArReceipt>()
                        .eq(ArReceipt::getIsDeleted, 0)
                        .in(ArReceipt::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, ArReceipt::getReceiptDate, period.getStartDate())
                        .le(period.getEndDate() != null, ArReceipt::getReceiptDate, period.getEndDate())))));
        result.getItems().add(buildDocumentGate("AP_CHECK", "应付模块关闭检查", "应付", "付款",
                safeCount(apInvoiceMapper.selectCount(new LambdaQueryWrapper<ApInvoice>()
                        .eq(ApInvoice::getIsDeleted, 0)
                        .in(ApInvoice::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, ApInvoice::getInvoiceDate, period.getStartDate())
                        .le(period.getEndDate() != null, ApInvoice::getInvoiceDate, period.getEndDate()))),
                safeCount(apPaymentMapper.selectCount(new LambdaQueryWrapper<ApPayment>()
                        .eq(ApPayment::getIsDeleted, 0)
                        .in(ApPayment::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, ApPayment::getPaymentDate, period.getStartDate())
                        .le(period.getEndDate() != null, ApPayment::getPaymentDate, period.getEndDate())))));
        result.getItems().add(new ClosePrecheckResult.Item("COST_CHECK", "成本模块关闭检查",
                false, true, "成本模块未上线（第一期范围外），不参与结账门禁"));
        result.getItems().add(new ClosePrecheckResult.Item("CASH_CHECK", "资金模块关闭检查",
                false, true, "资金模块未上线（第一期范围外），不参与结账门禁"));

        boolean ready = true;
        for (ClosePrecheckResult.Item item : result.getItems())
        {
            if (!item.isSkipped() && !item.isPassed())
            {
                ready = false;
                break;
            }
        }
        result.setReady(ready);
        return result;
    }

    private ClosePrecheckResult.Item buildDocumentGate(String code, String name, String module,
            String secondDocLabel, long invoiceUnposted, long secondUnposted)
    {
        long total = invoiceUnposted + secondUnposted;
        boolean passed = total == 0;
        String detail = passed
                ? String.format("本期%s发票与%s单已全部过账", module, secondDocLabel)
                : String.format("仍有 %d 张未过账%s单据（发票 %d / %s单 %d）", total, module,
                        invoiceUnposted, secondDocLabel, secondUnposted);
        return new ClosePrecheckResult.Item(code, name, passed, false, detail);
    }

    private static long safeCount(Long value)
    {
        return value == null ? 0L : value;
    }

    /** 本期及后续期间只要有已过账结转凭证就必须先红冲：结转金额取自这些期间的余额，反结账后余额会变 */
    private void requireNoPostedCarryVoucher(GlPeriod period, List<GlPeriod> later)
    {
        List<Long> scope = new java.util.ArrayList<>();
        scope.add(period.getId());
        for (GlPeriod candidate : later)
        {
            scope.add(candidate.getId());
        }
        List<GlVoucher> carries = voucherMapper.selectList(new LambdaQueryWrapper<GlVoucher>()
                .in(GlVoucher::getPeriodId, scope)
                .eq(GlVoucher::getSourceType, FinanceConstants.SOURCE_TYPE_CLOSE_CARRY)
                .eq(GlVoucher::getStatus, FinanceConstants.VOUCHER_POSTED));
        if (carries.isEmpty())
        {
            return;
        }
        GlPeriod carried = period;
        for (GlPeriod candidate : later)
        {
            if (candidate.getId().equals(carries.get(0).getPeriodId()))
            {
                carried = candidate;
                break;
            }
        }
        throw new ServiceException(String.format("期间 %s 存在期末结转凭证，反结账前请先红字冲销该结转凭证",
                PeriodUtils.label(carried)));
    }

    private ClosePrecheckResult.Item buildCarryItem(GlPeriod period)
    {
        List<GlBalance> pending = carrySupport.pendingProfitBalances(period.getId());
        if (pending.isEmpty())
        {
            return new ClosePrecheckResult.Item("PERIOD_CARRIED", "本期损益已结转", true, false,
                    carrySupport.hasPostedCarryVoucher(period.getId())
                            ? "本期损益已结转" : "本期无损益余额，无需结转");
        }
        boolean carried = carrySupport.hasPostedCarryVoucher(period.getId());
        StringBuilder codes = new StringBuilder();
        for (GlBalance row : pending)
        {
            if (codes.length() > 0)
            {
                codes.append("、");
            }
            codes.append(row.getSubjectCode());
        }
        String detail = carried
                ? String.format("本期结转后仍有 %d 个损益科目存在余额（%s），请先红字冲销结转凭证后重新结转",
                        pending.size(), codes)
                : String.format("本期损益尚未结转（%d 个科目存在余额：%s），请先执行期末结转",
                        pending.size(), codes);
        return new ClosePrecheckResult.Item("PERIOD_CARRIED", "本期损益已结转", false, false, detail);
    }

    private String findOpenPriorPeriod(GlPeriod period)
    {
        List<GlPeriod> earlier = periodMapper.selectList(new LambdaQueryWrapper<GlPeriod>()
                .eq(GlPeriod::getFiscalYear, period.getFiscalYear())
                .lt(GlPeriod::getPeriodNo, period.getPeriodNo())
                .orderByAsc(GlPeriod::getPeriodNo));
        for (GlPeriod candidate : earlier)
        {
            if (!FinanceConstants.PERIOD_CLOSED.equals(candidate.getPeriodStatus()))
            {
                return String.format("期间 %s 尚未结账", PeriodUtils.label(candidate));
            }
        }
        if (period.getPeriodNo() != null && period.getPeriodNo() == 1)
        {
            GlPeriod december = periodMapper.selectOne(new LambdaQueryWrapper<GlPeriod>()
                    .eq(GlPeriod::getFiscalYear, period.getFiscalYear() - 1)
                    .eq(GlPeriod::getPeriodNo, 12)
                    .last("LIMIT 1"));
            if (december != null && !FinanceConstants.PERIOD_CLOSED.equals(december.getPeriodStatus()))
            {
                return String.format("上一年度期间 %s 尚未结账", PeriodUtils.label(december));
            }
        }
        return null;
    }

    private void persistPrecheck(GlPeriod period, ClosePrecheckResult result)
    {
        boolean voucherChecked = result.getItems().stream()
                .filter(item -> "VOUCHER_UNPOSTED".equals(item.getCode()) || "VOUCHER_BALANCED".equals(item.getCode()))
                .allMatch(ClosePrecheckResult.Item::isPassed);
        GlClose close = findClose(period.getId());
        if (close == null)
        {
            close = new GlClose();
            close.setPeriodId(period.getId());
            close.setIsDeleted(0);
            close.setCloseStatus(result.isReady() ? FinanceConstants.CLOSE_READY : FinanceConstants.CLOSE_BLOCKED);
            close.setVoucherChecked(voucherChecked ? 1 : 0);
            close.setArChecked(0);
            close.setApChecked(0);
            close.setCostChecked(0);
            close.setCashChecked(0);
            AuditSupport.stampCreate(close);
            closeMapper.insert(close);
            return;
        }
        if (FinanceConstants.CLOSE_CLOSED.equals(close.getCloseStatus()))
        {
            return;
        }
        close.setCloseStatus(result.isReady() ? FinanceConstants.CLOSE_READY : FinanceConstants.CLOSE_BLOCKED);
        close.setVoucherChecked(voucherChecked ? 1 : 0);
        AuditSupport.stampUpdate(close);
        closeMapper.updateById(close);
    }

    private void writeLog(Long periodId, String action, String reason, Long operatorId)
    {
        GlCloseLog log = new GlCloseLog();
        log.setPeriodId(periodId);
        log.setActionType(action);
        log.setActionReason(reason);
        log.setOperatorId(operatorId);
        log.setActionAt(LocalDateTime.now());
        log.setIsDeleted(0);
        AuditSupport.stampCreate(log);
        closeLogMapper.insert(log);
    }

    private GlClose findClose(Long periodId)
    {
        return closeMapper.selectOne(new LambdaQueryWrapper<GlClose>()
                .eq(GlClose::getPeriodId, periodId)
                .last("LIMIT 1"));
    }

    private GlPeriod requirePeriod(Long periodId)
    {
        GlPeriod period = periodId == null ? null : periodMapper.selectById(periodId);
        if (period == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        return period;
    }
}
