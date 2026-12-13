package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArInvoiceLine;
import com.bory.fms.domain.dto.ArInvoiceDetail;
import com.bory.fms.domain.dto.ArInvoiceSaveRequest;
import com.bory.fms.mapper.FmArInvoiceLineMapper;
import com.bory.fms.mapper.FmArInvoiceMapper;
import com.bory.fms.service.IFmArInvoiceService;
import com.bory.fms.service.IFmArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.ArVoucherSupport;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应收发票：金额全部由行汇总派生（抬头不接收金额入参），审核不生成凭证、过账才生成，
 * 红冲要求零核销（已核销必须先反核销）。并发写路径统一「先锁发票行」。
 */
@Service
public class FmArInvoiceServiceImpl implements IFmArInvoiceService
{
    private final FmArInvoiceMapper invoiceMapper;
    private final FmArInvoiceLineMapper lineMapper;
    private final IFmArWriteoffService writeoffService;
    private final ArVoucherSupport arVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public FmArInvoiceServiceImpl(FmArInvoiceMapper invoiceMapper, FmArInvoiceLineMapper lineMapper,
            IFmArWriteoffService writeoffService, ArVoucherSupport arVoucherSupport,
            BusinessNumberService businessNumberService)
    {
        this.invoiceMapper = invoiceMapper;
        this.lineMapper = lineMapper;
        this.writeoffService = writeoffService;
        this.arVoucherSupport = arVoucherSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<FmArInvoice> selectPage(Page<FmArInvoice> page, FmArInvoice query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<FmArInvoice> wrapper = new LambdaQueryWrapper<FmArInvoice>()
                .eq(FmArInvoice::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getInvoiceNo()), FmArInvoice::getInvoiceNo,
                        query.getInvoiceNo())
                .like(StringUtils.isNotEmpty(query.getCustomerName()), FmArInvoice::getCustomerName,
                        query.getCustomerName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), FmArInvoice::getStatus, query.getStatus())
                .ge(beginDate != null, FmArInvoice::getInvoiceDate, beginDate)
                .le(endDate != null, FmArInvoice::getInvoiceDate, endDate)
                .orderByDesc(FmArInvoice::getInvoiceDate)
                .orderByDesc(FmArInvoice::getInvoiceNo);
        return invoiceMapper.selectPage(page, wrapper);
    }

    @Override
    public ArInvoiceDetail selectDetail(Long id)
    {
        FmArInvoice invoice = requireInvoice(id);
        List<FmArInvoiceLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmArInvoiceLine>()
                .eq(FmArInvoiceLine::getInvoiceId, id)
                .orderByAsc(FmArInvoiceLine::getLineNo));
        ArInvoiceDetail detail = new ArInvoiceDetail();
        detail.setInvoice(invoice);
        detail.setLines(lines);
        detail.setWriteoffs(writeoffService.selectByInvoiceId(id));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ArInvoiceSaveRequest request)
    {
        validateHeader(request);
        PreparedInvoice prepared = prepareLines(request);
        if (request.getId() == null)
        {
            return createInvoice(request, prepared);
        }
        updateInvoice(request, prepared);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmArInvoice invoice = requireInvoice(id);
        if (!FmsConstants.VOUCHER_DRAFT.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        lineMapper.delete(new LambdaQueryWrapper<FmArInvoiceLine>()
                .eq(FmArInvoiceLine::getInvoiceId, id));
        int updated = invoiceMapper.update(null, Wrappers.<FmArInvoice>lambdaUpdate()
                .eq(FmArInvoice::getId, id)
                .eq(FmArInvoice::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmArInvoice::getIsDeleted, 2)
                .set(FmArInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，删除失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id)
    {
        requireInvoice(id);
        int updated = invoiceMapper.update(null, Wrappers.<FmArInvoice>lambdaUpdate()
                .eq(FmArInvoice::getId, id)
                .eq(FmArInvoice::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmArInvoice::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmArInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿发票可以审核，发票状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        FmArInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_REVIEWED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已审核发票可以过账，发票状态可能已被他人变更");
        }
        Map<String, BigDecimal> variables = new HashMap<>();
        variables.put("exclTax", AmountUtils.scale(invoice.getAmountExclTax()));
        variables.put("taxAmount", AmountUtils.scale(invoice.getTaxAmount()));
        variables.put("inclTax", AmountUtils.scale(invoice.getAmountInclTax()));
        String summary = "应收发票 " + invoice.getInvoiceNo() + " " + invoice.getCustomerName();
        Long voucherId = arVoucherSupport.postBusinessVoucher(FmsConstants.SOURCE_TYPE_AR_INVOICE,
                invoice.getId(), invoice.getInvoiceNo(), invoice.getInvoiceDate(), summary, variables,
                invoice.getAmountInclTax());
        int updated = invoiceMapper.update(null, Wrappers.<FmArInvoice>lambdaUpdate()
                .eq(FmArInvoice::getId, id)
                .eq(FmArInvoice::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmArInvoice::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmArInvoice::getVoucherId, voucherId)
                .set(FmArInvoice::getPostedAt, LocalDateTime.now())
                .set(FmArInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        FmArInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已过账发票可以红冲");
        }
        if (!AmountUtils.isZero(invoice.getReceivedAmount()))
        {
            throw new ServiceException("发票已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = arVoucherSupport.reverseVoucher(invoice.getVoucherId(), reason);
        int updated = invoiceMapper.update(null, Wrappers.<FmArInvoice>lambdaUpdate()
                .eq(FmArInvoice::getId, id)
                .eq(FmArInvoice::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmArInvoice::getStatus, FmsConstants.VOUCHER_REVERSED)
                .set(FmArInvoice::getReversalVoucherId, reversalVoucherId)
                .set(FmArInvoice::getReversedAt, LocalDateTime.now())
                .set(FmArInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，红冲失败");
        }
        return reversalVoucherId;
    }

    private Long createInvoice(ArInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getInvoiceDate());
        String invoiceNo = businessNumberService.generate(FmsConstants.NUMBER_AR_INVOICE, numberContext);

        FmArInvoice invoice = new FmArInvoice();
        invoice.setInvoiceNo(invoiceNo);
        applyHeader(invoice, request, prepared);
        invoice.setStatus(FmsConstants.VOUCHER_DRAFT);
        invoice.setIsDeleted(0);
        FmsAuditSupport.stampCreate(invoice);
        invoiceMapper.insert(invoice);
        insertLines(invoice.getId(), prepared.lines);
        return invoice.getId();
    }

    private void updateInvoice(ArInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        FmArInvoice existing = requireInvoice(request.getId());
        if (!FmsConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以编辑；已审核发票暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应收发票");
        FmArInvoice update = new FmArInvoice();
        update.setId(existing.getId());
        applyHeader(update, request, prepared);
        update.setVersion(request.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(invoiceMapper.updateById(update), "应收发票");

        lineMapper.delete(new LambdaQueryWrapper<FmArInvoiceLine>()
                .eq(FmArInvoiceLine::getInvoiceId, existing.getId()));
        insertLines(existing.getId(), prepared.lines);
    }

    private void applyHeader(FmArInvoice invoice, ArInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        invoice.setInvoiceDate(request.getInvoiceDate());
        invoice.setDueDate(request.getDueDate());
        invoice.setCustomerId(request.getCustomerId());
        invoice.setCustomerCode(StringUtils.isEmpty(request.getCustomerCode())
                ? null : request.getCustomerCode().trim());
        invoice.setCustomerName(request.getCustomerName().trim());
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setExchangeRate(BigDecimal.ONE);
        invoice.setAmountExclTax(prepared.totalExclTax);
        invoice.setTaxAmount(prepared.totalTax);
        invoice.setAmountInclTax(prepared.totalInclTax);
        invoice.setReceivedAmount(BigDecimal.ZERO.setScale(FmsConstants.AMOUNT_SCALE));
        invoice.setOutstandingAmount(prepared.totalInclTax);
        invoice.setRemark(request.getRemark());
    }

    private void insertLines(Long invoiceId, List<FmArInvoiceLine> lines)
    {
        for (FmArInvoiceLine line : lines)
        {
            line.setInvoiceId(invoiceId);
            line.setIsDeleted(0);
            FmsAuditSupport.stampCreate(line);
            lineMapper.insert(line);
        }
    }

    private FmArInvoice requireInvoice(Long id)
    {
        FmArInvoice invoice = id == null ? null : invoiceMapper.selectById(id);
        if (invoice == null || (invoice.getIsDeleted() != null && invoice.getIsDeleted() != 0))
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        return invoice;
    }

    private void validateHeader(ArInvoiceSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getInvoiceDate() == null)
        {
            throw new ServiceException("开票日期不能为空");
        }
        if (StringUtils.isEmpty(request.getCustomerName()))
        {
            throw new ServiceException("客户名称不能为空");
        }
        if (StringUtils.isNotEmpty(request.getCurrencyCode())
                && !FmsConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
        {
            throw new ServiceException("第一期仅支持本位币 CNY，暂不支持外币应收");
        }
    }

    private PreparedInvoice prepareLines(ArInvoiceSaveRequest request)
    {
        List<ArInvoiceSaveRequest.Line> requestLines = request.getLines();
        if (requestLines == null || requestLines.isEmpty())
        {
            throw new ServiceException("发票至少需要一行明细");
        }
        PreparedInvoice prepared = new PreparedInvoice();
        int lineNo = 0;
        for (ArInvoiceSaveRequest.Line requestLine : requestLines)
        {
            lineNo++;
            if (requestLine == null)
            {
                throw new ServiceException("第 " + lineNo + " 行明细不能为空");
            }
            if (StringUtils.isEmpty(requestLine.getItemName()))
            {
                throw new ServiceException("第 " + lineNo + " 行品名不能为空");
            }
            if (requestLine.getQty() == null || !AmountUtils.isPositive(requestLine.getQty()))
            {
                throw new ServiceException("第 " + lineNo + " 行数量必须大于 0");
            }
            if (requestLine.getPriceExclTax() == null || AmountUtils.isNegative(requestLine.getPriceExclTax()))
            {
                throw new ServiceException("第 " + lineNo + " 行不含税单价不能为负数");
            }
            BigDecimal taxRate = requestLine.getTaxRate() == null
                    ? BigDecimal.ZERO : requestLine.getTaxRate();
            if (AmountUtils.isNegative(taxRate) || taxRate.compareTo(BigDecimal.ONE) > 0)
            {
                throw new ServiceException("第 " + lineNo + " 行税率必须在 0 到 1 之间（如 13% 填 0.13）");
            }
            BigDecimal amountExclTax = AmountUtils.scale(requestLine.getQty().multiply(requestLine.getPriceExclTax()));
            BigDecimal taxAmount;
            if (requestLine.getTaxAmount() != null)
            {
                if (AmountUtils.isNegative(requestLine.getTaxAmount()))
                {
                    throw new ServiceException("第 " + lineNo + " 行税额不能为负数");
                }
                taxAmount = AmountUtils.scale(requestLine.getTaxAmount());
            }
            else
            {
                taxAmount = AmountUtils.scale(amountExclTax.multiply(taxRate).setScale(2, RoundingMode.HALF_UP));
            }
            BigDecimal amountInclTax = AmountUtils.add(amountExclTax, taxAmount);

            FmArInvoiceLine line = new FmArInvoiceLine();
            line.setLineNo(lineNo);
            line.setItemCode(StringUtils.isEmpty(requestLine.getItemCode())
                    ? null : requestLine.getItemCode().trim());
            line.setItemName(requestLine.getItemName().trim());
            line.setQty(AmountUtils.scale(requestLine.getQty()));
            line.setPriceExclTax(AmountUtils.scale(requestLine.getPriceExclTax()));
            line.setTaxRate(AmountUtils.scale(taxRate));
            line.setAmountExclTax(amountExclTax);
            line.setTaxAmount(taxAmount);
            line.setAmountInclTax(amountInclTax);
            prepared.lines.add(line);

            prepared.totalExclTax = AmountUtils.add(prepared.totalExclTax, amountExclTax);
            prepared.totalTax = AmountUtils.add(prepared.totalTax, taxAmount);
            prepared.totalInclTax = AmountUtils.add(prepared.totalInclTax, amountInclTax);
        }
        if (prepared.totalInclTax.signum() == 0)
        {
            throw new ServiceException("发票含税金额不能为零");
        }
        return prepared;
    }

    private static class PreparedInvoice
    {
        private final List<FmArInvoiceLine> lines = new ArrayList<>();
        private BigDecimal totalExclTax = BigDecimal.ZERO;
        private BigDecimal totalTax = BigDecimal.ZERO;
        private BigDecimal totalInclTax = BigDecimal.ZERO;
    }
}
