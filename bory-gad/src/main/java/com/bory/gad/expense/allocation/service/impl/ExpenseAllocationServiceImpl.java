package com.bory.gad.expense.allocation.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationActionRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationUpsertRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationLineMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationRuleMapper;
import com.bory.gad.expense.allocation.service.IExpenseAllocationService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationValidateVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationVO;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 费用分摊单编排（gad_expense_allocation）：分摊单号由 GAD_EXPENSE_ALLOCATION 发号（前缀 GAD-EAL）拒绝手工编号；
 * 来源费用单须同公司且状态为 CONFIRMED/POSTED/CLOSED，币种一致；规则可选但须同公司并落 rule_version 快照；
 * 状态 DRAFT → CONFIRMED、DRAFT/CONFIRMED → CANCELLED（CANCELLED 终态）；仅 DRAFT 可编辑；
 * 确认要求至少 1 条明细且明细金额合计 6 位精度精确等于 total_amount，确认人不得为创建人；
 * 确认/刷新时 allocated_amount=明细合计、remaining_amount=total_amount-allocated_amount。
 */
@Service
public class ExpenseAllocationServiceImpl implements IExpenseAllocationService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION;

    private final ExpenseAllocationTxService txService;

    private final ExpenseAllocationMapper allocationMapper;

    private final ExpenseAllocationLineMapper lineMapper;

    private final ExpenseBillMapper billMapper;

    private final ExpenseAllocationRuleMapper ruleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseAllocationServiceImpl(ExpenseAllocationTxService txService,
                                        ExpenseAllocationMapper allocationMapper,
                                        ExpenseAllocationLineMapper lineMapper,
                                        ExpenseBillMapper billMapper,
                                        ExpenseAllocationRuleMapper ruleMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.allocationMapper = allocationMapper;
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.ruleMapper = ruleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseAllocationVO> page(ExpenseAllocationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseAllocationSupport.requireCompany(query.getCompanyId());
        ExpenseAllocationSupport.checkOptionalId(query.getSourceExpenseId(), "来源费用单ID");
        ExpenseAllocationSupport.checkOptionalId(query.getRuleId(), "分摊规则ID");
        String status = StringUtils.hasText(query.getAllocationStatus())
                ? ExpenseAllocationSupport.normalizeOptionalOrNull(query.getAllocationStatus(),
                        ExpenseAllocationConstants.ALLOCATION_STATUSES, "分摊单状态") : null;
        if (query.getAllocationDateFrom() != null && query.getAllocationDateTo() != null
                && query.getAllocationDateFrom().isAfter(query.getAllocationDateTo())) {
            throw new ServiceException("分摊日期起始不能晚于结束日期");
        }
        long pageNum = ExpenseAllocationSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseAllocationSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseAllocation>lambdaQuery()
                .eq(ExpenseAllocation::getCompanyId, companyId)
                .eq(status != null, ExpenseAllocation::getAllocationStatus, status)
                .eq(query.getSourceExpenseId() != null, ExpenseAllocation::getSourceExpenseId,
                        query.getSourceExpenseId())
                .eq(query.getRuleId() != null, ExpenseAllocation::getRuleId, query.getRuleId())
                .ge(query.getAllocationDateFrom() != null, ExpenseAllocation::getAllocationDate,
                        query.getAllocationDateFrom())
                .le(query.getAllocationDateTo() != null, ExpenseAllocation::getAllocationDate,
                        query.getAllocationDateTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseAllocation::getAllocationNo, keyword)
                    .or().like(ExpenseAllocation::getAllocationRemark, keyword));
        }
        wrapper.orderByDesc(ExpenseAllocation::getAllocationDate)
                .orderByDesc(ExpenseAllocation::getId);
        Page<ExpenseAllocation> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseAllocation> source = allocationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseAllocationVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseAllocation> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseAllocationVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseAllocationSupport.requireCompany(companyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        return toVO(requireAccessible(resolvedCompanyId, allocationId));
    }

    @Override
    public String create(ExpenseAllocationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getAllocationNo())) {
            throw new ServiceException("分摊单号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_ALLOCATION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        Long sourceExpenseId = ValueFormats.requireId(request.getSourceExpenseId(), "来源费用单ID");
        LocalDate allocationDate = request.getAllocationDate();
        if (allocationDate == null) {
            throw new ServiceException("分摊日期不能为空");
        }
        String currency = ExpenseAllocationSupport.requireCurrency(request.getCurrencyCode(), "币种");
        BigDecimal totalAmount = ExpenseAllocationSupport.requirePositiveAmount(
                request.getTotalAmount(), "分摊总额");
        ExpenseBill bill = requireAllocatableBill(companyId, sourceExpenseId);
        if (!currency.equals(bill.getCurrencyCode())) {
            throw new ServiceException("分摊币种必须与来源费用单币种一致");
        }
        Long ruleId = ExpenseAllocationSupport.optionalId(request.getRuleId(), "分摊规则ID");
        Integer ruleVersion = null;
        if (ruleId != null) {
            ExpenseAllocationRule rule = ruleMapper.selectById(ruleId);
            if (rule == null || !companyId.equals(rule.getCompanyId())) {
                throw new ServiceException("费用分摊规则不存在或无权访问");
            }
            ruleVersion = rule.getRuleVersion();
        }
        String remark = ExpenseAllocationSupport.textOrNull(request.getAllocationRemark(),
                ExpenseAllocationConstants.REMARK_MAX_LEN, "分摊说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_CREATE,
                ExpenseAllocationSupport.str(companyId),
                ExpenseAllocationSupport.str(sourceExpenseId),
                ExpenseAllocationSupport.str(ruleId),
                ExpenseAllocationSupport.date(allocationDate),
                currency,
                ExpenseAllocationSupport.decimal(totalAmount),
                ExpenseAllocationSupport.str(remark),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseAllocation allocation = new ExpenseAllocation();
        allocation.setCompanyId(companyId);
        allocation.setSourceExpenseId(sourceExpenseId);
        allocation.setRuleId(ruleId);
        allocation.setRuleVersion(ruleVersion);
        allocation.setAllocationDate(allocationDate);
        allocation.setCurrencyCode(currency);
        allocation.setTotalAmount(totalAmount);
        allocation.setAllocatedAmount(BigDecimal.ZERO);
        allocation.setRemainingAmount(totalAmount);
        allocation.setAllocationRemark(remark);
        return String.valueOf(txService.create(allocation, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseAllocationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getAllocationNo())) {
            throw new ServiceException("分摊单号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_ALLOCATION_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_UPDATE,
                ExpenseAllocationSupport.str(companyId),
                ExpenseAllocationSupport.str(allocationId),
                ExpenseAllocationSupport.str(request.getSourceExpenseId()),
                ExpenseAllocationSupport.str(request.getRuleId()),
                ExpenseAllocationSupport.str(request.getAllocationDate()),
                ExpenseAllocationSupport.upperOrNull(request.getCurrencyCode()),
                ExpenseAllocationSupport.decimal(request.getTotalAmount()),
                ExpenseAllocationSupport.trimToNull(request.getAllocationRemark()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocation current = requireAccessible(companyId, allocationId);
        if (!ExpenseAllocationConstants.isAllocationEditable(current.getAllocationStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的分摊单允许修改，当前状态："
                    + current.getAllocationStatus());
        }
        Long sourceExpenseId = request.getSourceExpenseId() == null
                ? current.getSourceExpenseId() : request.getSourceExpenseId();
        if (!Objects.equals(sourceExpenseId, current.getSourceExpenseId())) {
            throw new ServiceException("来源费用单不允许修改");
        }
        ExpenseBill bill = requireAllocatableBill(companyId, current.getSourceExpenseId());
        String currency = ExpenseAllocationSupport.requireCurrency(request.getCurrencyCode(), "币种");
        if (!currency.equals(bill.getCurrencyCode())) {
            throw new ServiceException("分摊币种必须与来源费用单币种一致");
        }
        LocalDate allocationDate = request.getAllocationDate();
        if (allocationDate == null) {
            throw new ServiceException("分摊日期不能为空");
        }
        BigDecimal totalAmount = ExpenseAllocationSupport.requirePositiveAmount(
                request.getTotalAmount(), "分摊总额");
        Long ruleId = ExpenseAllocationSupport.optionalId(request.getRuleId(), "分摊规则ID");
        Integer ruleVersion = null;
        if (ruleId != null) {
            ExpenseAllocationRule rule = ruleMapper.selectById(ruleId);
            if (rule == null || !companyId.equals(rule.getCompanyId())) {
                throw new ServiceException("费用分摊规则不存在或无权访问");
            }
            ruleVersion = rule.getRuleVersion();
        }
        String remark = ExpenseAllocationSupport.textOrNull(request.getAllocationRemark(),
                ExpenseAllocationConstants.REMARK_MAX_LEN, "分摊说明");
        List<ExpenseAllocationLine> lines = loadLines(allocationId);
        BigDecimal linesTotal = sumLines(lines);
        if (linesTotal.compareTo(totalAmount) > 0) {
            throw new ServiceException("分摊总额不得小于已录入明细分摊金额合计("
                    + linesTotal.toPlainString() + ")");
        }
        ExpenseAllocation patch = new ExpenseAllocation();
        patch.setRuleId(ruleId);
        patch.setRuleVersion(ruleVersion);
        patch.setAllocationDate(allocationDate);
        patch.setCurrencyCode(currency);
        patch.setTotalAmount(totalAmount);
        patch.setAllocationRemark(remark);
        txService.update(current, patch, linesTotal, totalAmount.subtract(linesTotal), reason,
                operator, key, fingerprint);
    }

    @Override
    public ExpenseAllocationValidateVO validate(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseAllocationSupport.requireCompany(companyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        ExpenseAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        List<ExpenseAllocationLine> lines = loadLines(allocationId);
        BigDecimal linesTotal = sumLines(lines);
        BigDecimal totalAmount = current.getTotalAmount() == null
                ? BigDecimal.ZERO : current.getTotalAmount();
        boolean balanced = linesTotal.compareTo(totalAmount) == 0;
        boolean currencyMismatch = false;
        for (ExpenseAllocationLine line : lines) {
            if (!Objects.equals(current.getCurrencyCode(), line.getCurrencyCode())) {
                currencyMismatch = true;
                break;
            }
        }
        boolean valid = !lines.isEmpty() && balanced && !currencyMismatch;
        String message;
        if (lines.isEmpty()) {
            message = "分摊单至少需要 1 条分摊明细";
        } else if (currencyMismatch) {
            message = "分摊明细币种与分摊单币种不一致";
        } else if (!balanced) {
            message = "明细分摊金额合计(" + linesTotal.toPlainString() + ")与分摊总额("
                    + totalAmount.toPlainString() + ")不一致";
        } else {
            message = "校验通过";
        }
        ExpenseAllocationValidateVO vo = new ExpenseAllocationValidateVO();
        vo.setAllocationId(ValueFormats.id(current.getId()));
        vo.setAllocationNo(current.getAllocationNo());
        vo.setAllocationStatus(current.getAllocationStatus());
        vo.setCurrencyCode(current.getCurrencyCode());
        vo.setTotalAmount(ExpenseAllocationSupport.decimal(totalAmount));
        vo.setLineCount(lines.size());
        vo.setLinesTotal(ExpenseAllocationSupport.decimal(linesTotal));
        vo.setRemainingAmount(ExpenseAllocationSupport.decimal(
                totalAmount.subtract(linesTotal)));
        vo.setBalanced(balanced);
        vo.setValid(valid);
        vo.setMessage(message);
        return vo;
    }

    @Override
    public ExpenseAllocationVO recalc(Long companyId, Long id,
                                      ExpenseAllocationActionRequest request, String rawKey) {
        ExpenseAllocationActionRequest req = request == null
                ? new ExpenseAllocationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(req.getReason(),
                ExpenseAllocationConstants.DEFAULT_ALLOCATION_RECALC_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_RECALC,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(allocationId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return detail(resolvedCompanyId, allocationId);
        }
        ExpenseAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!ExpenseAllocationConstants.isAllocationEditable(current.getAllocationStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的分摊单允许重算，当前状态："
                    + current.getAllocationStatus());
        }
        BigDecimal linesTotal = sumLines(loadLines(allocationId));
        BigDecimal totalAmount = current.getTotalAmount() == null
                ? BigDecimal.ZERO : current.getTotalAmount();
        if (linesTotal.compareTo(totalAmount) > 0) {
            throw new ServiceException("明细分摊金额合计(" + linesTotal.toPlainString()
                    + ")不得超过分摊总额(" + totalAmount.toPlainString() + ")");
        }
        BigDecimal remaining = totalAmount.subtract(linesTotal);
        txService.recalc(current, linesTotal, remaining, reason, operator, key, fingerprint);
        return toVO(current, linesTotal, remaining);
    }

    @Override
    public void confirm(Long companyId, Long id, ExpenseAllocationActionRequest request,
                        String rawKey) {
        ExpenseAllocationActionRequest req = request == null
                ? new ExpenseAllocationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(req.getReason(),
                ExpenseAllocationConstants.DEFAULT_ALLOCATION_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_CONFIRM,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(allocationId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!ExpenseAllocationConstants.canAllocationTransit(current.getAllocationStatus(),
                ExpenseAllocationConstants.ALLOCATION_STATUS_CONFIRMED)) {
            throw new ServiceException("仅草稿(DRAFT)状态的分摊单允许确认，当前状态："
                    + current.getAllocationStatus());
        }
        if (Objects.equals(operator.getOperatorId(), current.getCreatedBy())) {
            throw new ServiceException("确认人不得为分摊单创建人本人");
        }
        List<ExpenseAllocationLine> lines = loadLines(allocationId);
        if (lines.isEmpty()) {
            throw new ServiceException("分摊单至少需要 1 条分摊明细才能确认");
        }
        for (ExpenseAllocationLine line : lines) {
            if (!Objects.equals(current.getCurrencyCode(), line.getCurrencyCode())) {
                throw new ServiceException("分摊明细币种与分摊单币种不一致");
            }
        }
        BigDecimal linesTotal = sumLines(lines);
        BigDecimal totalAmount = current.getTotalAmount() == null
                ? BigDecimal.ZERO : current.getTotalAmount();
        if (linesTotal.compareTo(totalAmount) != 0) {
            throw new ServiceException("明细分摊金额合计(" + linesTotal.toPlainString()
                    + ")必须等于分摊总额(" + totalAmount.toPlainString() + ")才能确认");
        }
        txService.confirm(current, linesTotal, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ExpenseAllocationActionRequest request,
                       String rawKey) {
        ExpenseAllocationActionRequest req = request == null
                ? new ExpenseAllocationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(req.getReason(),
                ExpenseAllocationConstants.DEFAULT_ALLOCATION_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_CANCEL,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(allocationId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!ExpenseAllocationConstants.canAllocationTransit(current.getAllocationStatus(),
                ExpenseAllocationConstants.ALLOCATION_STATUS_CANCELLED)) {
            throw new ServiceException("当前分摊单状态不允许取消：" + current.getAllocationStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseBill requireAllocatableBill(Long companyId, Long sourceExpenseId) {
        ExpenseBill bill = billMapper.selectById(sourceExpenseId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("来源费用单不存在或无权访问");
        }
        if (!ExpenseAllocationConstants.isSourceExpenseAllocatable(bill.getExpenseStatus())) {
            throw new ServiceException("来源费用单状态不允许分摊：" + bill.getExpenseStatus()
                    + "（仅 CONFIRMED/POSTED/CLOSED 允许）");
        }
        return bill;
    }

    private List<ExpenseAllocationLine> loadLines(Long allocationId) {
        List<ExpenseAllocationLine> lines = lineMapper.selectList(
                Wrappers.<ExpenseAllocationLine>lambdaQuery()
                        .eq(ExpenseAllocationLine::getAllocationId, allocationId)
                        .orderByAsc(ExpenseAllocationLine::getLineNo));
        return lines == null ? List.of() : lines;
    }

    private BigDecimal sumLines(List<ExpenseAllocationLine> lines) {
        BigDecimal sum = BigDecimal.ZERO;
        for (ExpenseAllocationLine line : lines) {
            if (line != null && line.getAllocatedAmount() != null) {
                sum = sum.add(line.getAllocatedAmount());
            }
        }
        return sum;
    }

    private ExpenseAllocation requireAccessible(Long companyId, Long allocationId) {
        ExpenseAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("费用分摊单不存在或无权访问");
        }
        return allocation;
    }

    private ExpenseAllocationVO toVO(ExpenseAllocation allocation) {
        return toVO(allocation, allocation.getAllocatedAmount(), allocation.getRemainingAmount());
    }

    private ExpenseAllocationVO toVO(ExpenseAllocation allocation, BigDecimal allocated,
                                     BigDecimal remaining) {
        ExpenseAllocationVO vo = new ExpenseAllocationVO();
        vo.setId(ValueFormats.id(allocation.getId()));
        vo.setCompanyId(ValueFormats.id(allocation.getCompanyId()));
        vo.setAllocationNo(allocation.getAllocationNo());
        vo.setSourceExpenseId(ValueFormats.id(allocation.getSourceExpenseId()));
        vo.setRuleId(ValueFormats.id(allocation.getRuleId()));
        vo.setRuleVersion(allocation.getRuleVersion());
        vo.setAllocationDate(ExpenseAllocationSupport.date(allocation.getAllocationDate()));
        vo.setCurrencyCode(allocation.getCurrencyCode());
        vo.setTotalAmount(ExpenseAllocationSupport.decimal(allocation.getTotalAmount()));
        vo.setAllocatedAmount(ExpenseAllocationSupport.decimal(allocated));
        vo.setRemainingAmount(ExpenseAllocationSupport.decimal(remaining));
        vo.setAllocationStatus(allocation.getAllocationStatus());
        vo.setAllocationRemark(allocation.getAllocationRemark());
        vo.setConfirmedBy(ValueFormats.id(allocation.getConfirmedBy()));
        vo.setConfirmedAt(ExpenseAllocationSupport.dateTime(allocation.getConfirmedAt()));
        vo.setCreatedBy(ValueFormats.id(allocation.getCreatedBy()));
        vo.setCreatedAt(ExpenseAllocationSupport.dateTime(allocation.getCreatedAt()));
        vo.setUpdatedAt(ExpenseAllocationSupport.dateTime(allocation.getUpdatedAt()));
        return vo;
    }
}
