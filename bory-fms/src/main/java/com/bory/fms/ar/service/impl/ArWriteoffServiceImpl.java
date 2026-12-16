package com.bory.fms.ar.service.impl;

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
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.ArWriteoff;
import com.bory.fms.ar.domain.dto.ArWriteoffRequest;
import com.bory.fms.ar.mapper.ArInvoiceMapper;
import com.bory.fms.ar.mapper.ArReceiptMapper;
import com.bory.fms.ar.mapper.ArWriteoffMapper;
import com.bory.fms.ar.service.IArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * 核销/反核销：只维护 AR 子账余额列，不产生 GL 凭证。
 * 并发：固定「先锁发票行、再锁收款行」顺序，同一发票的核销串行化；反核销用状态 CAS 防重复。
 */
@Service
public class ArWriteoffServiceImpl implements IArWriteoffService
{
    private final ArWriteoffMapper writeoffMapper;
    private final ArInvoiceMapper invoiceMapper;
    private final ArReceiptMapper receiptMapper;
    private final VoucherPostingSupport postingSupport;

    public ArWriteoffServiceImpl(ArWriteoffMapper writeoffMapper, ArInvoiceMapper invoiceMapper,
            ArReceiptMapper receiptMapper, VoucherPostingSupport postingSupport)
    {
        this.writeoffMapper = writeoffMapper;
        this.invoiceMapper = invoiceMapper;
        this.receiptMapper = receiptMapper;
        this.postingSupport = postingSupport;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long writeOff(ArWriteoffRequest request)
    {
        validateRequest(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        ArInvoice invoice = invoiceMapper.selectForUpdate(request.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        ArReceipt receipt = receiptMapper.selectForUpdate(request.getReceiptId());
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("发票不是已过账状态，不能核销");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(receipt.getStatus()))
        {
            throw new ServiceException("收款单不是已过账状态，不能核销");
        }
        if (!Objects.equals(invoice.getCurrencyCode(), receipt.getCurrencyCode()))
        {
            throw new ServiceException("发票与收款单币种不一致，不能核销");
        }
        if (!Objects.equals(invoice.getCustomerId(), receipt.getCustomerId()))
        {
            throw new ServiceException("发票与收款单客户归属不一致，不能核销");
        }
        postingSupport.ensurePeriodNotClosed(request.getWriteOffDate(), "核销应收单据");
        BigDecimal invoiceOutstanding = AmountUtils.scale(invoice.getOutstandingAmount());
        BigDecimal receiptUnapplied = AmountUtils.scale(receipt.getUnappliedAmount());
        BigDecimal max = invoiceOutstanding.compareTo(receiptUnapplied) <= 0
                ? invoiceOutstanding : receiptUnapplied;
        if (!AmountUtils.isPositive(amount) || amount.compareTo(max) > 0)
        {
            throw new ServiceException(String.format(
                    "核销金额必须大于 0 且不超过可核销余额（发票未收 %s / 收款未核销 %s）",
                    invoiceOutstanding.toPlainString(), receiptUnapplied.toPlainString()));
        }

        ArWriteoff writeoff = new ArWriteoff();
        writeoff.setInvoiceId(invoice.getId());
        writeoff.setReceiptId(receipt.getId());
        writeoff.setWriteOffAmount(amount);
        writeoff.setWriteOffDate(request.getWriteOffDate());
        writeoff.setStatus(FinanceConstants.WRITEOFF_ACTIVE);
        writeoff.setIsDeleted(0);
        AuditSupport.stampCreate(writeoff);
        writeoffMapper.insert(writeoff);

        invoice.setReceivedAmount(AmountUtils.add(invoice.getReceivedAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getReceivedAmount()));
        AuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        receipt.setAppliedAmount(AmountUtils.add(receipt.getAppliedAmount(), amount));
        receipt.setUnappliedAmount(AmountUtils.subtract(receipt.getAmount(), receipt.getAppliedAmount()));
        AuditSupport.stampUpdate(receipt);
        receiptMapper.updateById(receipt);
        return writeoff.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reverse(Long id, String reason)
    {
        ArWriteoff writeoff = id == null ? null : writeoffMapper.selectById(id);
        if (writeoff == null || (writeoff.getIsDeleted() != null && writeoff.getIsDeleted() != 0))
        {
            throw new ServiceException("核销记录不存在或已被删除");
        }
        if (!FinanceConstants.WRITEOFF_ACTIVE.equals(writeoff.getStatus()))
        {
            throw new ServiceException("核销记录不是有效状态，可能已被反核销");
        }
        ArInvoice invoice = invoiceMapper.selectForUpdate(writeoff.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        ArReceipt receipt = receiptMapper.selectForUpdate(writeoff.getReceiptId());
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!Objects.equals(invoice.getCustomerId(), receipt.getCustomerId()))
        {
            throw new ServiceException("发票与收款单客户归属不一致，不能反核销");
        }
        postingSupport.ensurePeriodNotClosed(writeoff.getWriteOffDate(), "反核销应收单据");
        int updated = writeoffMapper.update(null, Wrappers.<ArWriteoff>lambdaUpdate()
                .eq(ArWriteoff::getId, writeoff.getId())
                .eq(ArWriteoff::getStatus, FinanceConstants.WRITEOFF_ACTIVE)
                .set(ArWriteoff::getStatus, FinanceConstants.WRITEOFF_REVERSED)
                .set(ArWriteoff::getReversedAt, LocalDateTime.now())
                .set(ArWriteoff::getReversedBy, AuditSupport.currentOperator())
                .set(ArWriteoff::getReversedReason, StringUtils.isEmpty(reason) ? null : reason.trim())
                .set(ArWriteoff::getUpdateBy, AuditSupport.currentOperator())
                .set(ArWriteoff::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("核销记录已被他人反核销");
        }
        BigDecimal amount = AmountUtils.scale(writeoff.getWriteOffAmount());
        invoice.setReceivedAmount(AmountUtils.subtract(invoice.getReceivedAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getReceivedAmount()));
        AuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        receipt.setAppliedAmount(AmountUtils.subtract(receipt.getAppliedAmount(), amount));
        receipt.setUnappliedAmount(AmountUtils.subtract(receipt.getAmount(), receipt.getAppliedAmount()));
        AuditSupport.stampUpdate(receipt);
        receiptMapper.updateById(receipt);
    }

    @Override
    public List<ArWriteoff> selectByInvoiceId(Long invoiceId)
    {
        List<ArWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<ArWriteoff>()
                .eq(ArWriteoff::getInvoiceId, invoiceId));
        Map<Long, ArReceipt> receipts = loadReceipts(writeoffs);
        for (ArWriteoff writeoff : writeoffs)
        {
            ArReceipt receipt = receipts.get(writeoff.getReceiptId());
            if (receipt != null)
            {
                writeoff.setReceiptNo(receipt.getReceiptNo());
                writeoff.setReceiptDate(receipt.getReceiptDate());
            }
        }
        return writeoffs;
    }

    @Override
    public List<ArWriteoff> selectByReceiptId(Long receiptId)
    {
        List<ArWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<ArWriteoff>()
                .eq(ArWriteoff::getReceiptId, receiptId));
        Map<Long, ArInvoice> invoices = loadInvoices(writeoffs);
        for (ArWriteoff writeoff : writeoffs)
        {
            ArInvoice invoice = invoices.get(writeoff.getInvoiceId());
            if (invoice != null)
            {
                writeoff.setInvoiceNo(invoice.getInvoiceNo());
                writeoff.setInvoiceDate(invoice.getInvoiceDate());
            }
        }
        return writeoffs;
    }

    private List<ArWriteoff> selectHistory(LambdaQueryWrapper<ArWriteoff> wrapper)
    {
        return writeoffMapper.selectList(wrapper
                .eq(ArWriteoff::getIsDeleted, 0)
                .orderByDesc(ArWriteoff::getId));
    }

    private Map<Long, ArReceipt> loadReceipts(List<ArWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(ArWriteoff::getReceiptId).distinct().toList();
        Map<Long, ArReceipt> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (ArReceipt receipt : receiptMapper.selectBatchIds(ids))
        {
            result.put(receipt.getId(), receipt);
        }
        return result;
    }

    private Map<Long, ArInvoice> loadInvoices(List<ArWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(ArWriteoff::getInvoiceId).distinct().toList();
        Map<Long, ArInvoice> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (ArInvoice invoice : invoiceMapper.selectBatchIds(new ArrayList<>(ids)))
        {
            result.put(invoice.getId(), invoice);
        }
        return result;
    }

    private void validateRequest(ArWriteoffRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getInvoiceId() == null)
        {
            throw new ServiceException("发票不能为空");
        }
        if (request.getReceiptId() == null)
        {
            throw new ServiceException("收款单不能为空");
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
