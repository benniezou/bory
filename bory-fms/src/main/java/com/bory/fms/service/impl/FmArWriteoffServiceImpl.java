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
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.FmArWriteoff;
import com.bory.fms.domain.dto.ArWriteoffRequest;
import com.bory.fms.mapper.FmArInvoiceMapper;
import com.bory.fms.mapper.FmArReceiptMapper;
import com.bory.fms.mapper.FmArWriteoffMapper;
import com.bory.fms.service.IFmArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 核销/反核销：只维护 AR 子账余额列，不产生 GL 凭证。
 * 并发：固定「先锁发票行、再锁收款行」顺序，同一发票的核销串行化；反核销用状态 CAS 防重复。
 */
@Service
public class FmArWriteoffServiceImpl implements IFmArWriteoffService
{
    private final FmArWriteoffMapper writeoffMapper;
    private final FmArInvoiceMapper invoiceMapper;
    private final FmArReceiptMapper receiptMapper;

    public FmArWriteoffServiceImpl(FmArWriteoffMapper writeoffMapper, FmArInvoiceMapper invoiceMapper,
            FmArReceiptMapper receiptMapper)
    {
        this.writeoffMapper = writeoffMapper;
        this.invoiceMapper = invoiceMapper;
        this.receiptMapper = receiptMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long writeOff(ArWriteoffRequest request)
    {
        validateRequest(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        FmArInvoice invoice = invoiceMapper.selectForUpdate(request.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        FmArReceipt receipt = receiptMapper.selectForUpdate(request.getReceiptId());
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("发票不是已过账状态，不能核销");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(receipt.getStatus()))
        {
            throw new ServiceException("收款单不是已过账状态，不能核销");
        }
        if (!Objects.equals(invoice.getCurrencyCode(), receipt.getCurrencyCode()))
        {
            throw new ServiceException("发票与收款单币种不一致，不能核销");
        }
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
        String requestId = request.getRequestId() == null ? null : request.getRequestId().trim();
        if (StringUtils.isNotEmpty(requestId))
        {
            FmArWriteoff existing = findByRequestId(requestId);
            if (existing != null)
            {
                return existing.getId();
            }
        }

        FmArWriteoff writeoff = new FmArWriteoff();
        writeoff.setInvoiceId(invoice.getId());
        writeoff.setReceiptId(receipt.getId());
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
            FmArWriteoff existing = StringUtils.isNotEmpty(requestId) ? findByRequestId(requestId) : null;
            if (existing != null)
            {
                return existing.getId();
            }
            throw e;
        }

        invoice.setReceivedAmount(AmountUtils.add(invoice.getReceivedAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getReceivedAmount()));
        FmsAuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        receipt.setAppliedAmount(AmountUtils.add(receipt.getAppliedAmount(), amount));
        receipt.setUnappliedAmount(AmountUtils.subtract(receipt.getAmount(), receipt.getAppliedAmount()));
        FmsAuditSupport.stampUpdate(receipt);
        receiptMapper.updateById(receipt);
        return writeoff.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reverse(Long id, String reason)
    {
        FmArWriteoff writeoff = id == null ? null : writeoffMapper.selectById(id);
        if (writeoff == null || (writeoff.getIsDeleted() != null && writeoff.getIsDeleted() != 0))
        {
            throw new ServiceException("核销记录不存在或已被删除");
        }
        if (!FmsConstants.WRITEOFF_ACTIVE.equals(writeoff.getStatus()))
        {
            throw new ServiceException("核销记录不是有效状态，可能已被反核销");
        }
        FmArInvoice invoice = invoiceMapper.selectForUpdate(writeoff.getInvoiceId());
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        FmArReceipt receipt = receiptMapper.selectForUpdate(writeoff.getReceiptId());
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        int updated = writeoffMapper.update(null, Wrappers.<FmArWriteoff>lambdaUpdate()
                .eq(FmArWriteoff::getId, writeoff.getId())
                .eq(FmArWriteoff::getStatus, FmsConstants.WRITEOFF_ACTIVE)
                .set(FmArWriteoff::getStatus, FmsConstants.WRITEOFF_REVERSED)
                .set(FmArWriteoff::getReversedAt, LocalDateTime.now())
                .set(FmArWriteoff::getReversedBy, FmsAuditSupport.currentOperator())
                .set(FmArWriteoff::getReversedReason, StringUtils.isEmpty(reason) ? null : reason.trim())
                .set(FmArWriteoff::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArWriteoff::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("核销记录已被他人反核销");
        }
        BigDecimal amount = AmountUtils.scale(writeoff.getWriteOffAmount());
        invoice.setReceivedAmount(AmountUtils.subtract(invoice.getReceivedAmount(), amount));
        invoice.setOutstandingAmount(
                AmountUtils.subtract(invoice.getAmountInclTax(), invoice.getReceivedAmount()));
        FmsAuditSupport.stampUpdate(invoice);
        invoiceMapper.updateById(invoice);

        receipt.setAppliedAmount(AmountUtils.subtract(receipt.getAppliedAmount(), amount));
        receipt.setUnappliedAmount(AmountUtils.subtract(receipt.getAmount(), receipt.getAppliedAmount()));
        FmsAuditSupport.stampUpdate(receipt);
        receiptMapper.updateById(receipt);
    }

    @Override
    public List<FmArWriteoff> selectByInvoiceId(Long invoiceId)
    {
        List<FmArWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<FmArWriteoff>()
                .eq(FmArWriteoff::getInvoiceId, invoiceId));
        Map<Long, FmArReceipt> receipts = loadReceipts(writeoffs);
        for (FmArWriteoff writeoff : writeoffs)
        {
            FmArReceipt receipt = receipts.get(writeoff.getReceiptId());
            if (receipt != null)
            {
                writeoff.setReceiptNo(receipt.getReceiptNo());
                writeoff.setReceiptDate(receipt.getReceiptDate());
            }
        }
        return writeoffs;
    }

    @Override
    public List<FmArWriteoff> selectByReceiptId(Long receiptId)
    {
        List<FmArWriteoff> writeoffs = selectHistory(new LambdaQueryWrapper<FmArWriteoff>()
                .eq(FmArWriteoff::getReceiptId, receiptId));
        Map<Long, FmArInvoice> invoices = loadInvoices(writeoffs);
        for (FmArWriteoff writeoff : writeoffs)
        {
            FmArInvoice invoice = invoices.get(writeoff.getInvoiceId());
            if (invoice != null)
            {
                writeoff.setInvoiceNo(invoice.getInvoiceNo());
                writeoff.setInvoiceDate(invoice.getInvoiceDate());
            }
        }
        return writeoffs;
    }

    private List<FmArWriteoff> selectHistory(LambdaQueryWrapper<FmArWriteoff> wrapper)
    {
        return writeoffMapper.selectList(wrapper
                .eq(FmArWriteoff::getIsDeleted, 0)
                .orderByDesc(FmArWriteoff::getId));
    }

    private Map<Long, FmArReceipt> loadReceipts(List<FmArWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(FmArWriteoff::getReceiptId).distinct().toList();
        Map<Long, FmArReceipt> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (FmArReceipt receipt : receiptMapper.selectBatchIds(ids))
        {
            result.put(receipt.getId(), receipt);
        }
        return result;
    }

    private Map<Long, FmArInvoice> loadInvoices(List<FmArWriteoff> writeoffs)
    {
        List<Long> ids = writeoffs.stream().map(FmArWriteoff::getInvoiceId).distinct().toList();
        Map<Long, FmArInvoice> result = new HashMap<>();
        if (ids.isEmpty())
        {
            return result;
        }
        for (FmArInvoice invoice : invoiceMapper.selectBatchIds(new ArrayList<>(ids)))
        {
            result.put(invoice.getId(), invoice);
        }
        return result;
    }

    private FmArWriteoff findByRequestId(String requestId)
    {
        return writeoffMapper.selectOne(new LambdaQueryWrapper<FmArWriteoff>()
                .eq(FmArWriteoff::getRequestId, requestId)
                .eq(FmArWriteoff::getIsDeleted, 0)
                .last("LIMIT 1"));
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
