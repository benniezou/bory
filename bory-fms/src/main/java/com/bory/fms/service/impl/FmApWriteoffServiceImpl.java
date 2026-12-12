package com.bory.fms.service.impl;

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
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmApWriteoff;
import com.bory.fms.domain.dto.ApWriteoffRequest;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmApPaymentMapper;
import com.bory.fms.mapper.FmApWriteoffMapper;
import com.bory.fms.service.IFmApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 核销/反核销：只维护 AP 子账余额列，不产生 GL 凭证。
 * 并发：固定「先锁发票行、再锁付款行」顺序，同一发票的核销串行化；反核销用状态 CAS 防重复。
 */
@Service
public class FmApWriteoffServiceImpl implements IFmApWriteoffService
{
    private final FmApWriteoffMapper writeoffMapper;
    private final FmApInvoiceMapper invoiceMapper;
    private final FmApPaymentMapper paymentMapper;

    public FmApWriteoffServiceImpl(FmApWriteoffMapper writeoffMapper, FmApInvoiceMapper invoiceMapper,
            FmApPaymentMapper paymentMapper)
    {
        this.writeoffMapper = writeoffMapper;
        this.invoiceMapper = invoiceMapper;
        this.paymentMapper = paymentMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long writeOff(ApWriteoffRequest request)
    {
        validateRequest(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        FmApInvoice invoice = invoiceMapper.selectForUpdate(request.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        FmApPayment payment = paymentMapper.selectForUpdate(request.getPaymentId());
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("发票不是已过账状态，不能核销");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(payment.getStatus()))
        {
            throw new ServiceException("付款单不是已过账状态，不能核销");
        }
        if (!Objects.equals(invoice.getCurrencyCode(), payment.getCurrencyCode()))
        {
            throw new ServiceException("发票与付款单币种不一致，不能核销");
        }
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
        String requestId = request.getRequestId() == null ? null : request.getRequestId().trim();
        if (StringUtils.isNotEmpty(requestId))
        {
            FmApWriteoff existing = findByRequestId(requestId);
            if (existing != null)
            {
                return existing.getId();
            }
        }

        FmApWriteoff writeoff = new FmApWriteoff();
        writeoff.setInvoiceId(invoice.getId());
        writeoff.setPaymentId(payment.getId());
        writeoff.setRequestId(requestId);
        writeoff.setWriteOffAmount(amount);
        writeoff.setWriteOffDate(request.getWriteOffDate());
        writeoff.setStatus(FmsConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        FmsAuditSupport.stampCreate(writeoff);
        try
        {
            writeoffMapper.insert(writeoff);
        }
        catch (DataIntegrityViolationException e)
        {
            FmApWriteoff existing = StringUtils.isNotEmpty(requestId) ? findByRequestId(requestId) : null;
            if (existing != null)
            {
                return existing.getId();
            }
            throw e;
        }

        invoice.setPaidAmount(AmountUtils.add(invoice.getPaidAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getPaidAmount()));
        FmsAuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        payment.setAppliedAmount(AmountUtils.add(payment.getAppliedAmount(), amount));
        payment.setUnappliedAmount(AmountUtils.subtract(payment.getAmount(), payment.getAppliedAmount()));
        FmsAuditSupport.stampUpdate(payment);
        paymentMapper.updateById(payment);
        return writeoff.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reverse(Long id, String reason)
    {
        FmApWriteoff writeoff = id == null ? null : writeoffMapper.selectById(id);
        if (writeoff == null || (writeoff.getIsDeleted() != null && writeoff.getIsDeleted() != 0))
        {
            throw new ServiceException("核销记录不存在或已被删除");
        }
        if (!FmsConstants.WRITEOFF_ACTIVE.equals(writeoff.getStatus()))
        {
            throw new ServiceException("核销记录不是有效状态，可能已被反核销");
        }
        FmApInvoice invoice = invoiceMapper.selectForUpdate(writeoff.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        FmApPayment payment = paymentMapper.selectForUpdate(writeoff.getPaymentId());
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        int updated = writeoffMapper.update(null, Wrappers.<FmApWriteoff>lambdaUpdate()
                .eq(FmApWriteoff::getId, writeoff.getId())
                .eq(FmApWriteoff::getStatus, FmsConstants.WRITEOFF_ACTIVE)
                .set(FmApWriteoff::getStatus, FmsConstants.WRITEOFF_REVERSED)
                .set(FmApWriteoff::getReversedAt, LocalDateTime.now())
                .set(FmApWriteoff::getReversedBy, FmsAuditSupport.currentOperator())
                .set(FmApWriteoff::getReversedReason, StringUtils.isEmpty(reason) ? null : reason.trim())
                .set(FmApWriteoff::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApWriteoff::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("核销记录已被他人反核销");
        }
        BigDecimal amount = AmountUtils.scale(writeoff.getWriteOffAmount());
        invoice.setPaidAmount(AmountUtils.subtract(invoice.getPaidAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getPaidAmount()));
        FmsAuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        payment.setAppliedAmount(AmountUtils.subtract(payment.getAppliedAmount(), amount));
        payment.setUnappliedAmount(AmountUtils.subtract(payment.getAmount(), payment.getAppliedAmount()));
        FmsAuditSupport.stampUpdate(payment);
        paymentMapper.updateById(payment);
    }

    @Override
    public List<FmApWriteoff> selectByInvoiceId(Long invoiceId)
    {
        List<FmApWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<FmApWriteoff>()
                .eq(FmApWriteoff::getInvoiceId, invoiceId));
        Map<Long, FmApPayment> payments = loadPayments(writeoffs);
        for (FmApWriteoff writeoff : writeoffs)
        {
            FmApPayment payment = payments.get(writeoff.getPaymentId());
            if (payment != null)
            {
                writeoff.setPaymentNo(payment.getPaymentNo());
                writeoff.setPaymentDate(payment.getPaymentDate());
            }
        }
        return writeoffs;
    }

    @Override
    public List<FmApWriteoff> selectByPaymentId(Long paymentId)
    {
        List<FmApWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<FmApWriteoff>()
                .eq(FmApWriteoff::getPaymentId, paymentId));
        Map<Long, FmApInvoice> invoices = loadInvoices(writeoffs);
        for (FmApWriteoff writeoff : writeoffs)
        {
            FmApInvoice invoice = invoices.get(writeoff.getInvoiceId());
            if (invoice != null)
            {
                writeoff.setInvoiceNo(invoice.getInvoiceNo());
                writeoff.setInvoiceDate(invoice.getInvoiceDate());
            }
        }
        return writeoffs;
    }

    private List<FmApWriteoff> selectHistory(LambdaQueryWrapper<FmApWriteoff> wrapper)
    {
        return writeoffMapper.selectList(wrapper
                .eq(FmApWriteoff::getIsDeleted, 0)
                .orderByDesc(FmApWriteoff::getId));
    }

    private Map<Long, FmApPayment> loadPayments(List<FmApWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(FmApWriteoff::getPaymentId).distinct().toList();
        Map<Long, FmApPayment> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (FmApPayment payment : paymentMapper.selectBatchIds(ids))
        {
            result.put(payment.getId(), payment);
        }
        return result;
    }

    private Map<Long, FmApInvoice> loadInvoices(List<FmApWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(FmApWriteoff::getInvoiceId).distinct().toList();
        Map<Long, FmApInvoice> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (FmApInvoice invoice : invoiceMapper.selectBatchIds(new ArrayList<>(ids)))
        {
            result.put(invoice.getId(), invoice);
        }
        return result;
    }

    private FmApWriteoff findByRequestId(String requestId)
    {
        return writeoffMapper.selectOne(new LambdaQueryWrapper<FmApWriteoff>()
                .eq(FmApWriteoff::getRequestId, requestId)
                .eq(FmApWriteoff::getIsDeleted, 0)
                .last("LIMIT 1"));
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
