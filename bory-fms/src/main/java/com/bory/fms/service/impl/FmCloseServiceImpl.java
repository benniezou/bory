package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArReceipt;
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
import com.bory.fms.service.IFmCloseService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.CarryForwardSupport;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmCloseServiceImpl implements IFmCloseService
{
    private final FmGlPeriodMapper periodMapper;
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlLedgerMapper ledgerMapper;
    private final FmGlCloseMapper closeMapper;
    private final FmGlCloseLogMapper closeLogMapper;
    private final FmArInvoiceMapper arInvoiceMapper;
    private final FmArReceiptMapper arReceiptMapper;
    private final FmApInvoiceMapper apInvoiceMapper;
    private final FmApPaymentMapper apPaymentMapper;
    private final CarryForwardSupport carrySupport;

    public FmCloseServiceImpl(FmGlPeriodMapper periodMapper, FmGlVoucherMapper voucherMapper,
            FmGlLedgerMapper ledgerMapper, FmGlCloseMapper closeMapper, FmGlCloseLogMapper closeLogMapper,
            FmArInvoiceMapper arInvoiceMapper, FmArReceiptMapper arReceiptMapper,
            FmApInvoiceMapper apInvoiceMapper, FmApPaymentMapper apPaymentMapper,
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
        FmGlPeriod period = requirePeriod(periodId);
        ClosePrecheckResult result = buildPrecheck(period);
        persistPrecheck(period, result);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long periodId, String reason)
    {
        FmGlPeriod locked = periodMapper.selectForUpdate(periodId);
        if (locked == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        if (!FmsConstants.PERIOD_OPEN.equals(locked.getPeriodStatus()))
        {
            throw new ServiceException(String.format("期间 %s 当前状态为 %s，只有进行中的期间可以结账",
                    FmsPeriodUtils.label(locked), locked.getPeriodStatus()));
        }
        // 持锁后再预检：并发录入的草稿/审核凭证会在这里被看到，而不是在锁外被漏掉
        ClosePrecheckResult result = buildPrecheck(locked);
        persistPrecheck(locked, result);
        if (!result.isReady())
        {
            throw new ServiceException(String.format("期间 %s 结账预检未通过，请先处理未通过项",
                    FmsPeriodUtils.label(locked)));
        }

        LocalDateTime now = LocalDateTime.now();
        Long operatorId = FmsAuditSupport.currentUserId();
        periodMapper.update(null, Wrappers.<FmGlPeriod>lambdaUpdate()
                .eq(FmGlPeriod::getId, periodId)
                .eq(FmGlPeriod::getPeriodStatus, FmsConstants.PERIOD_OPEN)
                .set(FmGlPeriod::getPeriodStatus, FmsConstants.PERIOD_CLOSED)
                .set(FmGlPeriod::getClosedAt, now)
                .set(FmGlPeriod::getClosedBy, operatorId)
                .set(FmGlPeriod::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlPeriod::getUpdateByName, FmsAuditSupport.currentOperatorName()));

        FmGlClose close = findClose(periodId);
        if (close == null)
        {
            close = new FmGlClose();
            close.setPeriodId(periodId);
            close.setIsDeleted(0);
            close.setCloseStatus(FmsConstants.CLOSE_CLOSED);
            close.setVoucherChecked(1);
            close.setArChecked(0);
            close.setApChecked(0);
            close.setCostChecked(0);
            close.setCashChecked(0);
            close.setClosedBy(operatorId);
            close.setClosedAt(now);
            FmsAuditSupport.stampCreate(close);
            closeMapper.insert(close);
        }
        else
        {
            close.setCloseStatus(FmsConstants.CLOSE_CLOSED);
            close.setVoucherChecked(1);
            close.setClosedBy(operatorId);
            close.setClosedAt(now);
            FmsAuditSupport.stampUpdate(close);
            closeMapper.updateById(close);
        }
        writeLog(periodId, FmsConstants.ACTION_CLOSE, reason, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reopen(Long periodId, String reason)
    {
        FmGlPeriod locked = periodMapper.selectForUpdate(periodId);
        if (locked == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        if (!FmsConstants.PERIOD_CLOSED.equals(locked.getPeriodStatus()))
        {
            throw new ServiceException(String.format("期间 %s 尚未结账，无需反结账",
                    FmsPeriodUtils.label(locked)));
        }
        List<FmGlPeriod> later = new java.util.ArrayList<>(periodMapper.selectList(
                new LambdaQueryWrapper<FmGlPeriod>()
                        .eq(FmGlPeriod::getFiscalYear, locked.getFiscalYear())
                        .gt(FmGlPeriod::getPeriodNo, locked.getPeriodNo())));
        later.addAll(periodMapper.selectList(new LambdaQueryWrapper<FmGlPeriod>()
                .gt(FmGlPeriod::getFiscalYear, locked.getFiscalYear())));
        for (FmGlPeriod candidate : later)
        {
            if (FmsConstants.PERIOD_CLOSED.equals(candidate.getPeriodStatus()))
            {
                throw new ServiceException(String.format("后续期间 %s 已结账，需先反结账后续期间",
                        FmsPeriodUtils.label(candidate)));
            }
        }
        requireNoPostedCarryVoucher(locked, later);

        Long operatorId = FmsAuditSupport.currentUserId();
        periodMapper.update(null, Wrappers.<FmGlPeriod>lambdaUpdate()
                .eq(FmGlPeriod::getId, periodId)
                .eq(FmGlPeriod::getPeriodStatus, FmsConstants.PERIOD_CLOSED)
                .set(FmGlPeriod::getPeriodStatus, FmsConstants.PERIOD_OPEN)
                .set(FmGlPeriod::getClosedAt, null)
                .set(FmGlPeriod::getClosedBy, null)
                .set(FmGlPeriod::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlPeriod::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        FmGlClose close = findClose(periodId);
        if (close != null)
        {
            close.setCloseStatus(FmsConstants.CLOSE_PENDING);
            close.setClosedBy(null);
            close.setClosedAt(null);
            FmsAuditSupport.stampUpdate(close);
            closeMapper.updateById(close);
        }
        writeLog(periodId, FmsConstants.ACTION_REOPEN, reason, operatorId);
    }

    @Override
    public List<FmGlCloseLog> selectLogs(Long periodId)
    {
        List<FmGlCloseLog> logs = closeLogMapper.selectList(new LambdaQueryWrapper<FmGlCloseLog>()
                .eq(periodId != null, FmGlCloseLog::getPeriodId, periodId)
                .orderByDesc(FmGlCloseLog::getActionAt));
        for (FmGlCloseLog log : logs)
        {
            FmGlPeriod period = periodMapper.selectById(log.getPeriodId());
            log.setPeriodName(period == null ? null : FmsPeriodUtils.label(period));
        }
        return logs;
    }

    private ClosePrecheckResult buildPrecheck(FmGlPeriod period)
    {
        ClosePrecheckResult result = new ClosePrecheckResult();
        result.setPeriodId(period.getId());
        result.setPeriodName(FmsPeriodUtils.label(period));

        Long unposted = voucherMapper.selectCount(new LambdaQueryWrapper<FmGlVoucher>()
                .eq(FmGlVoucher::getPeriodId, period.getId())
                .in(FmGlVoucher::getStatus, FmsConstants.VOUCHER_DRAFT, FmsConstants.VOUCHER_REVIEWED));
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
                safeCount(arInvoiceMapper.selectCount(new LambdaQueryWrapper<FmArInvoice>()
                        .eq(FmArInvoice::getIsDeleted, 0)
                        .in(FmArInvoice::getStatus, FmsConstants.VOUCHER_DRAFT, FmsConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, FmArInvoice::getInvoiceDate, period.getStartDate())
                        .le(period.getEndDate() != null, FmArInvoice::getInvoiceDate, period.getEndDate()))),
                safeCount(arReceiptMapper.selectCount(new LambdaQueryWrapper<FmArReceipt>()
                        .eq(FmArReceipt::getIsDeleted, 0)
                        .in(FmArReceipt::getStatus, FmsConstants.VOUCHER_DRAFT, FmsConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, FmArReceipt::getReceiptDate, period.getStartDate())
                        .le(period.getEndDate() != null, FmArReceipt::getReceiptDate, period.getEndDate())))));
        result.getItems().add(buildDocumentGate("AP_CHECK", "应付模块关闭检查", "应付", "付款",
                safeCount(apInvoiceMapper.selectCount(new LambdaQueryWrapper<FmApInvoice>()
                        .eq(FmApInvoice::getIsDeleted, 0)
                        .in(FmApInvoice::getStatus, FmsConstants.VOUCHER_DRAFT, FmsConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, FmApInvoice::getInvoiceDate, period.getStartDate())
                        .le(period.getEndDate() != null, FmApInvoice::getInvoiceDate, period.getEndDate()))),
                safeCount(apPaymentMapper.selectCount(new LambdaQueryWrapper<FmApPayment>()
                        .eq(FmApPayment::getIsDeleted, 0)
                        .in(FmApPayment::getStatus, FmsConstants.VOUCHER_DRAFT, FmsConstants.VOUCHER_REVIEWED)
                        .ge(period.getStartDate() != null, FmApPayment::getPaymentDate, period.getStartDate())
                        .le(period.getEndDate() != null, FmApPayment::getPaymentDate, period.getEndDate())))));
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
    private void requireNoPostedCarryVoucher(FmGlPeriod period, List<FmGlPeriod> later)
    {
        List<Long> scope = new java.util.ArrayList<>();
        scope.add(period.getId());
        for (FmGlPeriod candidate : later)
        {
            scope.add(candidate.getId());
        }
        List<FmGlVoucher> carries = voucherMapper.selectList(new LambdaQueryWrapper<FmGlVoucher>()
                .in(FmGlVoucher::getPeriodId, scope)
                .eq(FmGlVoucher::getSourceType, FmsConstants.SOURCE_TYPE_CLOSE_CARRY)
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_POSTED));
        if (carries.isEmpty())
        {
            return;
        }
        FmGlPeriod carried = period;
        for (FmGlPeriod candidate : later)
        {
            if (candidate.getId().equals(carries.get(0).getPeriodId()))
            {
                carried = candidate;
                break;
            }
        }
        throw new ServiceException(String.format("期间 %s 存在期末结转凭证，反结账前请先红字冲销该结转凭证",
                FmsPeriodUtils.label(carried)));
    }

    private ClosePrecheckResult.Item buildCarryItem(FmGlPeriod period)
    {
        List<FmGlBalance> pending = carrySupport.pendingProfitBalances(period.getId());
        if (pending.isEmpty())
        {
            return new ClosePrecheckResult.Item("PERIOD_CARRIED", "本期损益已结转", true, false,
                    carrySupport.hasPostedCarryVoucher(period.getId())
                            ? "本期损益已结转" : "本期无损益余额，无需结转");
        }
        boolean carried = carrySupport.hasPostedCarryVoucher(period.getId());
        StringBuilder codes = new StringBuilder();
        for (FmGlBalance row : pending)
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

    private String findOpenPriorPeriod(FmGlPeriod period)
    {
        List<FmGlPeriod> earlier = periodMapper.selectList(new LambdaQueryWrapper<FmGlPeriod>()
                .eq(FmGlPeriod::getFiscalYear, period.getFiscalYear())
                .lt(FmGlPeriod::getPeriodNo, period.getPeriodNo())
                .orderByAsc(FmGlPeriod::getPeriodNo));
        for (FmGlPeriod candidate : earlier)
        {
            if (!FmsConstants.PERIOD_CLOSED.equals(candidate.getPeriodStatus()))
            {
                return String.format("期间 %s 尚未结账", FmsPeriodUtils.label(candidate));
            }
        }
        if (period.getPeriodNo() != null && period.getPeriodNo() == 1)
        {
            FmGlPeriod december = periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                    .eq(FmGlPeriod::getFiscalYear, period.getFiscalYear() - 1)
                    .eq(FmGlPeriod::getPeriodNo, 12)
                    .last("LIMIT 1"));
            if (december != null && !FmsConstants.PERIOD_CLOSED.equals(december.getPeriodStatus()))
            {
                return String.format("上一年度期间 %s 尚未结账", FmsPeriodUtils.label(december));
            }
        }
        return null;
    }

    private void persistPrecheck(FmGlPeriod period, ClosePrecheckResult result)
    {
        boolean voucherChecked = result.getItems().stream()
                .filter(item -> "VOUCHER_UNPOSTED".equals(item.getCode()) || "VOUCHER_BALANCED".equals(item.getCode()))
                .allMatch(ClosePrecheckResult.Item::isPassed);
        FmGlClose close = findClose(period.getId());
        if (close == null)
        {
            close = new FmGlClose();
            close.setPeriodId(period.getId());
            close.setIsDeleted(0);
            close.setCloseStatus(result.isReady() ? FmsConstants.CLOSE_READY : FmsConstants.CLOSE_BLOCKED);
            close.setVoucherChecked(voucherChecked ? 1 : 0);
            close.setArChecked(0);
            close.setApChecked(0);
            close.setCostChecked(0);
            close.setCashChecked(0);
            FmsAuditSupport.stampCreate(close);
            closeMapper.insert(close);
            return;
        }
        if (FmsConstants.CLOSE_CLOSED.equals(close.getCloseStatus()))
        {
            return;
        }
        close.setCloseStatus(result.isReady() ? FmsConstants.CLOSE_READY : FmsConstants.CLOSE_BLOCKED);
        close.setVoucherChecked(voucherChecked ? 1 : 0);
        FmsAuditSupport.stampUpdate(close);
        closeMapper.updateById(close);
    }

    private void writeLog(Long periodId, String action, String reason, Long operatorId)
    {
        FmGlCloseLog log = new FmGlCloseLog();
        log.setPeriodId(periodId);
        log.setActionType(action);
        log.setActionReason(reason);
        log.setOperatorId(operatorId);
        log.setActionAt(LocalDateTime.now());
        log.setIsDeleted(0);
        FmsAuditSupport.stampCreate(log);
        closeLogMapper.insert(log);
    }

    private FmGlClose findClose(Long periodId)
    {
        return closeMapper.selectOne(new LambdaQueryWrapper<FmGlClose>()
                .eq(FmGlClose::getPeriodId, periodId)
                .last("LIMIT 1"));
    }

    private FmGlPeriod requirePeriod(Long periodId)
    {
        FmGlPeriod period = periodId == null ? null : periodMapper.selectById(periodId);
        if (period == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        return period;
    }
}
