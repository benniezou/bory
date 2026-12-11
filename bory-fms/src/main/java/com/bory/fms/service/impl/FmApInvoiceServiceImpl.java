package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApInvoiceLine;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.dto.ApInvoiceDetail;
import com.bory.fms.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.mapper.FmApInvoiceLineMapper;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.service.IFmApInvoiceService;
import com.bory.fms.service.IFmApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.ApVoucherSupport;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应付发票：金额全部由行汇总派生（抬头不接收金额入参），行级选择借方科目；
 * 审核不生成凭证、过账才装配并过账，红冲要求零核销（已核销必须先反核销）。
 * 并发写路径统一「先锁发票行」。
 */
@Service
public class FmApInvoiceServiceImpl implements IFmApInvoiceService
{
    private final FmApInvoiceMapper invoiceMapper;
    private final FmApInvoiceLineMapper lineMapper;
    private final FmGlSubjectMapper subjectMapper;
    private final IFmApWriteoffService writeoffService;
    private final ApVoucherSupport apVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public FmApInvoiceServiceImpl(FmApInvoiceMapper invoiceMapper, FmApInvoiceLineMapper lineMapper,
            FmGlSubjectMapper subjectMapper, IFmApWriteoffService writeoffService,
            ApVoucherSupport apVoucherSupport, BusinessNumberService businessNumberService)
    {
        this.invoiceMapper = invoiceMapper;
        this.lineMapper = lineMapper;
        this.subjectMapper = subjectMapper;
        this.writeoffService = writeoffService;
        this.apVoucherSupport = apVoucherSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<FmApInvoice> selectPage(Page<FmApInvoice> page, FmApInvoice query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<FmApInvoice> wrapper = new LambdaQueryWrapper<FmApInvoice>()
                .eq(FmApInvoice::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getInvoiceNo()), FmApInvoice::getInvoiceNo,
                        query.getInvoiceNo())
                .like(StringUtils.isNotEmpty(query.getSupplierName()), FmApInvoice::getSupplierName,
                        query.getSupplierName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), FmApInvoice::getStatus, query.getStatus())
                .ge(beginDate != null, FmApInvoice::getInvoiceDate, beginDate)
                .le(endDate != null, FmApInvoice::getInvoiceDate, endDate)
                .orderByDesc(FmApInvoice::getInvoiceDate)
                .orderByDesc(FmApInvoice::getInvoiceNo);
        return invoiceMapper.selectPage(page, wrapper);
    }

    @Override
    public ApInvoiceDetail selectDetail(Long id)
    {
        FmApInvoice invoice = requireInvoice(id);
        List<FmApInvoiceLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmApInvoiceLine>()
                .eq(FmApInvoiceLine::getInvoiceId, id)
                .orderByAsc(FmApInvoiceLine::getLineNo));
        ApInvoiceDetail detail = new ApInvoiceDetail();
        detail.setInvoice(invoice);
        detail.setLines(lines);
        detail.setWriteoffs(writeoffService.selectByInvoiceId(id));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ApInvoiceSaveRequest request)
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
        FmApInvoice invoice = requireInvoice(id);
        if (!FmsConstants.VOUCHER_DRAFT.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        lineMapper.delete(new LambdaQueryWrapper<FmApInvoiceLine>()
                .eq(FmApInvoiceLine::getInvoiceId, id));
        int updated = invoiceMapper.update(null, Wrappers.<FmApInvoice>lambdaUpdate()
                .eq(FmApInvoice::getId, id)
                .eq(FmApInvoice::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmApInvoice::getIsDeleted, 2)
                .set(FmApInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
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
        int updated = invoiceMapper.update(null, Wrappers.<FmApInvoice>lambdaUpdate()
                .eq(FmApInvoice::getId, id)
                .eq(FmApInvoice::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmApInvoice::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmApInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿发票可以审核，发票状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        FmApInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_REVIEWED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已审核发票可以过账，发票状态可能已被他人变更");
        }
        List<FmApInvoiceLine> lines = lineMapper.selectList(new LambdaQueryWrapper<FmApInvoiceLine>()
                .eq(FmApInvoiceLine::getInvoiceId, id)
                .orderByAsc(FmApInvoiceLine::getLineNo));
        Long voucherId = apVoucherSupport.postInvoiceVoucher(invoice, lines);
        int updated = invoiceMapper.update(null, Wrappers.<FmApInvoice>lambdaUpdate()
                .eq(FmApInvoice::getId, id)
                .eq(FmApInvoice::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmApInvoice::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmApInvoice::getVoucherId, voucherId)
                .set(FmApInvoice::getPostedAt, LocalDateTime.now())
                .set(FmApInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        FmApInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已过账发票可以红冲");
        }
        if (!AmountUtils.isZero(invoice.getPaidAmount()))
        {
            throw new ServiceException("发票已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = apVoucherSupport.reverseVoucher(invoice.getVoucherId(), reason);
        int updated = invoiceMapper.update(null, Wrappers.<FmApInvoice>lambdaUpdate()
                .eq(FmApInvoice::getId, id)
                .eq(FmApInvoice::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmApInvoice::getStatus, FmsConstants.VOUCHER_REVERSED)
                .set(FmApInvoice::getReversalVoucherId, reversalVoucherId)
                .set(FmApInvoice::getReversedAt, LocalDateTime.now())
                .set(FmApInvoice::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApInvoice::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，红冲失败");
        }
        return reversalVoucherId;
    }

    private Long createInvoice(ApInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getInvoiceDate());
        String invoiceNo = businessNumberService.generate(FmsConstants.NUMBER_AP_INVOICE, numberContext);

        FmApInvoice invoice = new FmApInvoice();
        invoice.setInvoiceNo(invoiceNo);
        applyHeader(invoice, request, prepared);
        invoice.setStatus(FmsConstants.VOUCHER_DRAFT);
        invoice.setIsDeleted(0);
        FmsAuditSupport.stampCreate(invoice);
        invoiceMapper.insert(invoice);
        insertLines(invoice.getId(), prepared.lines);
        return invoice.getId();
    }

    private void updateInvoice(ApInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        FmApInvoice existing = requireInvoice(request.getId());
        if (!FmsConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以编辑；已审核发票暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应付发票");
        FmApInvoice update = new FmApInvoice();
        update.setId(existing.getId());
        applyHeader(update, request, prepared);
        update.setVersion(request.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(invoiceMapper.updateById(update), "应付发票");

        lineMapper.delete(new LambdaQueryWrapper<FmApInvoiceLine>()
                .eq(FmApInvoiceLine::getInvoiceId, existing.getId()));
        insertLines(existing.getId(), prepared.lines);
    }

    private void applyHeader(FmApInvoice invoice, ApInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        invoice.setInvoiceDate(request.getInvoiceDate());
        invoice.setDueDate(request.getDueDate());
        invoice.setSupplierId(request.getSupplierId());
        invoice.setSupplierCode(StringUtils.isEmpty(request.getSupplierCode())
                ? null : request.getSupplierCode().trim());
        invoice.setSupplierName(request.getSupplierName().trim());
        invoice.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        invoice.setExchangeRate(BigDecimal.ONE);
        invoice.setAmountExclTax(prepared.totalExclTax);
        invoice.setTaxAmount(prepared.totalTax);
        invoice.setAmountInclTax(prepared.totalInclTax);
        invoice.setPaidAmount(BigDecimal.ZERO.setScale(FmsConstants.AMOUNT_SCALE));
        invoice.setOutstandingAmount(prepared.totalInclTax);
        invoice.setRemark(request.getRemark());
    }

    private void insertLines(Long invoiceId, List<FmApInvoiceLine> lines)
    {
        for (FmApInvoiceLine line : lines)
        {
            line.setInvoiceId(invoiceId);
            line.setIsDeleted(0);
            FmsAuditSupport.stampCreate(line);
            lineMapper.insert(line);
        }
    }

    private FmApInvoice requireInvoice(Long id)
    {
        FmApInvoice invoice = id == null ? null : invoiceMapper.selectById(id);
        if (invoice == null || (invoice.getIsDeleted() != null && invoice.getIsDeleted() != 0))
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        return invoice;
    }

    private void validateHeader(ApInvoiceSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getInvoiceDate() == null)
        {
            throw new ServiceException("开票日期不能为空");
        }
        if (StringUtils.isEmpty(request.getSupplierName()))
        {
            throw new ServiceException("供应商名称不能为空");
        }
        if (StringUtils.isNotEmpty(request.getCurrencyCode())
                && !FmsConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
        {
            throw new ServiceException("第一期仅支持本位币 CNY，暂不支持外币应付");
        }
    }

    private PreparedInvoice prepareLines(ApInvoiceSaveRequest request)
    {
        List<ApInvoiceSaveRequest.Line> requestLines = request.getLines();
        if (requestLines == null || requestLines.isEmpty())
        {
            throw new ServiceException("发票至少需要一行明细");
        }
        Map<Long, FmGlSubject> subjects = loadExpenseSubjects(requestLines);
        PreparedInvoice prepared = new PreparedInvoice();
        int lineNo = 0;
        for (ApInvoiceSaveRequest.Line requestLine : requestLines)
        {
            lineNo++;
            if (requestLine == null)
            {
                throw new ServiceException("第 " + lineNo + " 行明细不能为空");
            }
            FmGlSubject expenseSubject = requireExpenseSubject(lineNo, requestLine.getExpenseSubjectId(),
                    subjects);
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

            FmApInvoiceLine line = new FmApInvoiceLine();
            line.setLineNo(lineNo);
            line.setExpenseSubjectId(expenseSubject.getId());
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

    private Map<Long, FmGlSubject> loadExpenseSubjects(List<ApInvoiceSaveRequest.Line> requestLines)
    {
        Set<Long> subjectIds = new HashSet<>();
        for (ApInvoiceSaveRequest.Line requestLine : requestLines)
        {
            if (requestLine != null && requestLine.getExpenseSubjectId() != null)
            {
                subjectIds.add(requestLine.getExpenseSubjectId());
            }
        }
        Map<Long, FmGlSubject> subjects = new HashMap<>();
        if (subjectIds.isEmpty())
        {
            return subjects;
        }
        for (FmGlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        return subjects;
    }

    private FmGlSubject requireExpenseSubject(int lineNo, Long subjectId, Map<Long, FmGlSubject> subjects)
    {
        if (subjectId == null)
        {
            throw new ServiceException("第 " + lineNo + " 行借方科目不能为空");
        }
        FmGlSubject subject = subjects.get(subjectId);
        if (subject == null || (subject.getIsDeleted() != null && subject.getIsDeleted() != 0))
        {
            throw new ServiceException("第 " + lineNo + " 行借方科目不存在");
        }
        if (!Integer.valueOf(1).equals(subject.getEnabled()))
        {
            throw new ServiceException(String.format("第 %d 行借方科目【%s %s】已停用",
                    lineNo, subject.getSubjectCode(), subject.getSubjectName()));
        }
        if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
        {
            throw new ServiceException(String.format("第 %d 行借方科目【%s %s】不是末级科目",
                    lineNo, subject.getSubjectCode(), subject.getSubjectName()));
        }
        if (FmsConstants.AP_EXPENSE_FORBIDDEN_SUBJECTS.contains(subject.getSubjectCode()))
        {
            throw new ServiceException(String.format("第 %d 行借方科目【%s %s】不能选择（应付/税额固定行科目）",
                    lineNo, subject.getSubjectCode(), subject.getSubjectName()));
        }
        return subject;
    }

    private static class PreparedInvoice
    {
        private final List<FmApInvoiceLine> lines = new ArrayList<>();
        private BigDecimal totalExclTax = BigDecimal.ZERO;
        private BigDecimal totalTax = BigDecimal.ZERO;
        private BigDecimal totalInclTax = BigDecimal.ZERO;
    }
}
