package com.bory.fms.ap.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.ApWriteoff;
import com.bory.fms.ap.domain.dto.ApWriteoffRequest;
import com.bory.fms.ap.mapper.ApInvoiceMapper;
import com.bory.fms.ap.mapper.ApPaymentMapper;
import com.bory.fms.ap.mapper.ApWriteoffMapper;
import com.bory.fms.ap.service.IApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * 核销/反核销：只维护 AP 子账余额列，不产生 GL 凭证。
 * 并发：固定「先锁发票行、再锁付款行」顺序，同一发票的核销串行化；反核销用状态 CAS 防重复。
 */
@Service
public class ApWriteoffServiceImpl implements IApWriteoffService
{
    private final ApWriteoffMapper writeoffMapper;
    private final ApInvoiceMapper invoiceMapper;
    private final ApPaymentMapper paymentMapper;
    private final VoucherPostingSupport postingSupport;

    public ApWriteoffServiceImpl(ApWriteoffMapper writeoffMapper, ApInvoiceMapper invoiceMapper,
            ApPaymentMapper paymentMapper, VoucherPostingSupport postingSupport)
    {
        this.writeoffMapper = writeoffMapper;
        this.invoiceMapper = invoiceMapper;
        this.paymentMapper = paymentMapper;
        this.postingSupport = postingSupport;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long writeOff(ApWriteoffRequest request)
    {
        validateRequest(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        ApInvoice invoice = invoiceMapper.selectForUpdate(request.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        ApPayment payment = paymentMapper.selectForUpdate(request.getPaymentId());
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("发票不是已过账状态，不能核销");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(payment.getStatus()))
        {
            throw new ServiceException("付款单不是已过账状态，不能核销");
        }
        if (!Objects.equals(invoice.getCurrencyCode(), payment.getCurrencyCode()))
        {
            throw new ServiceException("发票与付款单币种不一致，不能核销");
        }
        if (!Objects.equals(invoice.getSupplierId(), payment.getSupplierId()))
        {
            throw new ServiceException("发票与付款单供应商归属不一致，不能核销");
        }
        postingSupport.ensurePeriodNotClosed(request.getWriteOffDate(), "核销应付单据");
        BigDecimal invoiceOutstanding = AmountUtils.scale(invoice.getOutstandingAmount());
        BigDecimal paymentUnapplied = AmountUtils.scale(payment.getUnappliedAmount());
        BigDecimal max = invoiceOutstanding.compareTo(paymentUnapplied) <= 0
                ? invoiceOutstanding : paymentUnapplied;
        if (!AmountUtils.isPositive(amount) || amount.compareTo(max) > 0)
        {
            throw new ServiceException(String.format(
                    "核销金额必须大于 0 且不超过可核销余额（发票未付 %s / 付款未核销 %s）",
                    invoiceOutstanding.toPlainString(), paymentUnapplied.toPlainString()));
        }

        ApWriteoff writeoff = new ApWriteoff();
        writeoff.setInvoiceId(invoice.getId());
        writeoff.setPaymentId(payment.getId());
        writeoff.setWriteOffAmount(amount);
        writeoff.setWriteOffDate(request.getWriteOffDate());
        writeoff.setStatus(FinanceConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        AuditSupport.stampCreate(writeoff);
        writeoffMapper.insert(writeoff);

        invoice.setPaidAmount(AmountUtils.add(invoice.getPaidAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getPaidAmount()));
        AuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        payment.setAppliedAmount(AmountUtils.add(payment.getAppliedAmount(), amount));
        payment.setUnappliedAmount(AmountUtils.subtract(payment.getAmount(), payment.getAppliedAmount()));
        AuditSupport.stampUpdate(payment);
        paymentMapper.updateById(payment);
        return writeoff.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reverse(Long id, String reason)
    {
        ApWriteoff writeoff = id == null ? null : writeoffMapper.selectById(id);
        if (writeoff == null || (writeoff.getIsDeleted() != null && writeoff.getIsDeleted() != 0))
        {
            throw new ServiceException("核销记录不存在或已被删除");
        }
        if (!FinanceConstants.WRITEOFF_ACTIVE.equals(writeoff.getStatus()))
        {
            throw new ServiceException("核销记录不是有效状态，可能已被反核销");
        }
        ApInvoice invoice = invoiceMapper.selectForUpdate(writeoff.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        ApPayment payment = paymentMapper.selectForUpdate(writeoff.getPaymentId());
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        if (!Objects.equals(invoice.getSupplierId(), payment.getSupplierId()))
        {
            throw new ServiceException("发票与付款单供应商归属不一致，不能反核销");
        }
        postingSupport.ensurePeriodNotClosed(writeoff.getWriteOffDate(), "反核销应付单据");
        int updated = writeoffMapper.update(null, Wrappers.<ApWriteoff>lambdaUpdate()
                .eq(ApWriteoff::getId, writeoff.getId())
                .eq(ApWriteoff::getStatus, FinanceConstants.WRITEOFF_ACTIVE)
                .set(ApWriteoff::getStatus, FinanceConstants.WRITEOFF_REVERSED)
                .set(ApWriteoff::getReversedAt, LocalDateTime.now())
                .set(ApWriteoff::getReversedBy, AuditSupport.currentOperator())
                .set(ApWriteoff::getReversedReason, StringUtils.isEmpty(reason) ? null : reason.trim())
                .set(ApWriteoff::getUpdateBy, AuditSupport.currentOperator())
                .set(ApWriteoff::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("核销记录已被他人反核销");
        }
        BigDecimal amount = AmountUtils.scale(writeoff.getWriteOffAmount());
        invoice.setPaidAmount(AmountUtils.subtract(invoice.getPaidAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getPaidAmount()));
        AuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        payment.setAppliedAmount(AmountUtils.subtract(payment.getAppliedAmount(), amount));
        payment.setUnappliedAmount(AmountUtils.subtract(payment.getAmount(), payment.getAppliedAmount()));
        AuditSupport.stampUpdate(payment);
        paymentMapper.updateById(payment);
    }

    @Override
    public List<ApWriteoff> selectByInvoiceId(Long invoiceId)
    {
        List<ApWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<ApWriteoff>()
                .eq(ApWriteoff::getInvoiceId, invoiceId));
        Map<Long, ApPayment> payments = loadPayments(writeoffs);
        for (ApWriteoff writeoff : writeoffs)
        {
            ApPayment payment = payments.get(writeoff.getPaymentId());
            if (payment != null)
            {
                writeoff.setPaymentNo(payment.getPaymentNo());
                writeoff.setPaymentDate(payment.getPaymentDate());
            }
        }
        return writeoffs;
    }

    @Override
    public List<ApWriteoff> selectByPaymentId(Long paymentId)
    {
        List<ApWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<ApWriteoff>()
                .eq(ApWriteoff::getPaymentId, paymentId));
        Map<Long, ApInvoice> invoices = loadInvoices(writeoffs);
        for (ApWriteoff writeoff : writeoffs)
        {
            ApInvoice invoice = invoices.get(writeoff.getInvoiceId());
            if (invoice != null)
            {
                writeoff.setInvoiceNo(invoice.getInvoiceNo());
                writeoff.setInvoiceDate(invoice.getInvoiceDate());
            }
        }
        return writeoffs;
    }

    private List<ApWriteoff> selectHistory(LambdaQueryWrapper<ApWriteoff> wrapper)
    {
        return writeoffMapper.selectList(wrapper
                .eq(ApWriteoff::getIsDeleted, 0)
                .orderByDesc(ApWriteoff::getId));
    }

    private Map<Long, ApPayment> loadPayments(List<ApWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(ApWriteoff::getPaymentId).distinct().toList();
        Map<Long, ApPayment> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (ApPayment payment : paymentMapper.selectBatchIds(ids))
        {
            result.put(payment.getId(), payment);
        }
        return result;
    }

    private Map<Long, ApInvoice> loadInvoices(List<ApWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(ApWriteoff::getInvoiceId).distinct().toList();
        Map<Long, ApInvoice> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (ApInvoice invoice : invoiceMapper.selectBatchIds(new ArrayList<>(ids)))
        {
            result.put(invoice.getId(), invoice);
        }
        return result;
    }

    private void validateRequest(ApWriteoffRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getInvoiceId() == null)
        {
            throw new ServiceException("发票不能为空");
        }
        if (request.getPaymentId() == null)
        {
            throw new ServiceException("付款单不能为空");
        }
        if (request.getAmount() == null)
        {
            throw new ServiceException("核销金额不能为空");
        }
        if (request.getWriteOffDate() == null)
        {
            throw new ServiceException("核销日期不能为空");
        }
    }
}
