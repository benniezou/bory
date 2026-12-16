package com.bory.fms.ap.service.impl;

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
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApInvoiceLine;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.ap.domain.dto.ApInvoiceDetail;
import com.bory.fms.ap.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.ap.mapper.ApInvoiceLineMapper;
import com.bory.fms.ap.mapper.ApInvoiceMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.ap.service.IApInvoiceService;
import com.bory.fms.ap.service.IApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.ap.support.ApVoucherSupport;
import com.bory.fms.support.AuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应付发票：金额全部由行汇总派生（抬头不接收金额入参），行级选择借方科目；
 * 审核不生成凭证、过账才装配并过账，红冲要求零核销（已核销必须先反核销）。
 * 并发写路径统一「先锁发票行」。
 */
@Service
public class ApInvoiceServiceImpl implements IApInvoiceService
{
    private final ApInvoiceMapper invoiceMapper;
    private final ApInvoiceLineMapper lineMapper;
    private final GlSubjectMapper subjectMapper;
    private final IApWriteoffService writeoffService;
    private final ApVoucherSupport apVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public ApInvoiceServiceImpl(ApInvoiceMapper invoiceMapper, ApInvoiceLineMapper lineMapper,
            GlSubjectMapper subjectMapper, IApWriteoffService writeoffService,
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
    public IPage<ApInvoice> selectPage(Page<ApInvoice> page, ApInvoice query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<ApInvoice> wrapper = new LambdaQueryWrapper<ApInvoice>()
                .eq(ApInvoice::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getInvoiceNo()), ApInvoice::getInvoiceNo,
                        query.getInvoiceNo())
                .like(StringUtils.isNotEmpty(query.getSupplierName()), ApInvoice::getSupplierName,
                        query.getSupplierName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), ApInvoice::getStatus, query.getStatus())
                .ge(beginDate != null, ApInvoice::getInvoiceDate, beginDate)
                .le(endDate != null, ApInvoice::getInvoiceDate, endDate)
                .orderByDesc(ApInvoice::getInvoiceDate)
                .orderByDesc(ApInvoice::getInvoiceNo);
        return invoiceMapper.selectPage(page, wrapper);
    }

    @Override
    public ApInvoiceDetail selectDetail(Long id)
    {
        ApInvoice invoice = requireInvoice(id);
        List<ApInvoiceLine> lines = lineMapper.selectList(new LambdaQueryWrapper<ApInvoiceLine>()
                .eq(ApInvoiceLine::getInvoiceId, id)
                .orderByAsc(ApInvoiceLine::getLineNo));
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
        ApInvoice invoice = requireInvoice(id);
        if (!FinanceConstants.VOUCHER_DRAFT.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        lineMapper.delete(new LambdaQueryWrapper<ApInvoiceLine>()
                .eq(ApInvoiceLine::getInvoiceId, id));
        int updated = invoiceMapper.update(null, Wrappers.<ApInvoice>lambdaUpdate()
                .eq(ApInvoice::getId, id)
                .eq(ApInvoice::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(ApInvoice::getIsDeleted, 2)
                .set(ApInvoice::getUpdateBy, AuditSupport.currentOperator())
                .set(ApInvoice::getUpdateByName, AuditSupport.currentOperatorName()));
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
        int updated = invoiceMapper.update(null, Wrappers.<ApInvoice>lambdaUpdate()
                .eq(ApInvoice::getId, id)
                .eq(ApInvoice::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(ApInvoice::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(ApInvoice::getUpdateBy, AuditSupport.currentOperator())
                .set(ApInvoice::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿发票可以审核，发票状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        ApInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_REVIEWED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已审核发票可以过账，发票状态可能已被他人变更");
        }
        List<ApInvoiceLine> lines = lineMapper.selectList(new LambdaQueryWrapper<ApInvoiceLine>()
                .eq(ApInvoiceLine::getInvoiceId, id)
                .orderByAsc(ApInvoiceLine::getLineNo));
        Long voucherId = apVoucherSupport.postInvoiceVoucher(invoice, lines);
        int updated = invoiceMapper.update(null, Wrappers.<ApInvoice>lambdaUpdate()
                .eq(ApInvoice::getId, id)
                .eq(ApInvoice::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(ApInvoice::getStatus, FinanceConstants.VOUCHER_POSTED)
                .set(ApInvoice::getVoucherId, voucherId)
                .set(ApInvoice::getPostedAt, LocalDateTime.now())
                .set(ApInvoice::getUpdateBy, AuditSupport.currentOperator())
                .set(ApInvoice::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("发票状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        ApInvoice invoice = invoiceMapper.selectForUpdate(id);
        if (invoice == null)
        {
            throw new ServiceException("发票不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(invoice.getStatus()))
        {
            throw new ServiceException("只有已过账发票可以红冲");
        }
        if (!AmountUtils.isZero(invoice.getPaidAmount()))
        {
            throw new ServiceException("发票已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = apVoucherSupport.reverseVoucher(invoice.getVoucherId(), reason);
        int updated = invoiceMapper.update(null, Wrappers.<ApInvoice>lambdaUpdate()
                .eq(ApInvoice::getId, id)
                .eq(ApInvoice::getStatus, FinanceConstants.VOUCHER_POSTED)
                .set(ApInvoice::getStatus, FinanceConstants.VOUCHER_REVERSED)
                .set(ApInvoice::getReversalVoucherId, reversalVoucherId)
                .set(ApInvoice::getReversedAt, LocalDateTime.now())
                .set(ApInvoice::getUpdateBy, AuditSupport.currentOperator())
                .set(ApInvoice::getUpdateByName, AuditSupport.currentOperatorName()));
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
        String invoiceNo = businessNumberService.generate(FinanceConstants.NUMBER_AP_INVOICE, numberContext);

        ApInvoice invoice = new ApInvoice();
        invoice.setInvoiceNo(invoiceNo);
        applyHeader(invoice, request, prepared);
        invoice.setStatus(FinanceConstants.VOUCHER_DRAFT);
        invoice.setIsDeleted(0);
        AuditSupport.stampCreate(invoice);
        invoiceMapper.insert(invoice);
        insertLines(invoice.getId(), prepared.lines);
        return invoice.getId();
    }

    private void updateInvoice(ApInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        ApInvoice existing = requireInvoice(request.getId());
        if (!FinanceConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿发票可以编辑；已审核发票暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应付发票");
        ApInvoice update = new ApInvoice();
        update.setId(existing.getId());
        applyHeader(update, request, prepared);
        update.setVersion(request.getVersion());
        AuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(invoiceMapper.updateById(update), "应付发票");

        lineMapper.delete(new LambdaQueryWrapper<ApInvoiceLine>()
                .eq(ApInvoiceLine::getInvoiceId, existing.getId()));
        insertLines(existing.getId(), prepared.lines);
    }

    private void applyHeader(ApInvoice invoice, ApInvoiceSaveRequest request, PreparedInvoice prepared)
    {
        invoice.setInvoiceDate(request.getInvoiceDate());
        invoice.setDueDate(request.getDueDate());
        invoice.setSupplierId(request.getSupplierId());
        invoice.setSupplierCode(StringUtils.isEmpty(request.getSupplierCode())
                ? null : request.getSupplierCode().trim());
        invoice.setSupplierName(request.getSupplierName().trim());
        invoice.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        invoice.setExchangeRate(BigDecimal.ONE);
        invoice.setAmountExclTax(prepared.totalExclTax);
        invoice.setTaxAmount(prepared.totalTax);
        invoice.setAmountInclTax(prepared.totalInclTax);
        invoice.setPaidAmount(BigDecimal.ZERO.setScale(FinanceConstants.AMOUNT_SCALE));
        invoice.setOutstandingAmount(prepared.totalInclTax);
        invoice.setRemark(request.getRemark());
    }

    private void insertLines(Long invoiceId, List<ApInvoiceLine> lines)
    {
        for (ApInvoiceLine line : lines)
        {
            line.setInvoiceId(invoiceId);
            line.setIsDeleted(0);
            AuditSupport.stampCreate(line);
            lineMapper.insert(line);
        }
    }

    private ApInvoice requireInvoice(Long id)
    {
        ApInvoice invoice = id == null ? null : invoiceMapper.selectById(id);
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
                && !FinanceConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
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
        Map<Long, GlSubject> subjects = loadExpenseSubjects(requestLines);
        PreparedInvoice prepared = new PreparedInvoice();
        int lineNo = 0;
        for (ApInvoiceSaveRequest.Line requestLine : requestLines)
        {
            lineNo++;
            if (requestLine == null)
            {
                throw new ServiceException("第 " + lineNo + " 行明细不能为空");
            }
            GlSubject expenseSubject = requireExpenseSubject(lineNo, requestLine.getExpenseSubjectId(),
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

            ApInvoiceLine line = new ApInvoiceLine();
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

    private Map<Long, GlSubject> loadExpenseSubjects(List<ApInvoiceSaveRequest.Line> requestLines)
    {
        Set<Long> subjectIds = new HashSet<>();
        for (ApInvoiceSaveRequest.Line requestLine : requestLines)
        {
            if (requestLine != null && requestLine.getExpenseSubjectId() != null)
            {
                subjectIds.add(requestLine.getExpenseSubjectId());
            }
        }
        Map<Long, GlSubject> subjects = new HashMap<>();
        if (subjectIds.isEmpty())
        {
            return subjects;
        }
        for (GlSubject subject : subjectMapper.selectBatchIds(subjectIds))
        {
            subjects.put(subject.getId(), subject);
        }
        return subjects;
    }

    private GlSubject requireExpenseSubject(int lineNo, Long subjectId, Map<Long, GlSubject> subjects)
    {
        if (subjectId == null)
        {
            throw new ServiceException("第 " + lineNo + " 行借方科目不能为空");
        }
        GlSubject subject = subjects.get(subjectId);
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
        if (FinanceConstants.AP_EXPENSE_FORBIDDEN_SUBJECTS.contains(subject.getSubjectCode()))
        {
            throw new ServiceException(String.format("第 %d 行借方科目【%s %s】不能选择（应付/税额固定行科目）",
                    lineNo, subject.getSubjectCode(), subject.getSubjectName()));
        }
        return subject;
    }

    private static class PreparedInvoice
    {
        private final List<ApInvoiceLine> lines = new ArrayList<>();
        private BigDecimal totalExclTax = BigDecimal.ZERO;
        private BigDecimal totalTax = BigDecimal.ZERO;
        private BigDecimal totalInclTax = BigDecimal.ZERO;
    }
}
