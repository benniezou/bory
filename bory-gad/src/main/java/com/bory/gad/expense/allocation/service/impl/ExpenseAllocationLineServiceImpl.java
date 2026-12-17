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
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineReplaceRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationLineMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import com.bory.gad.expense.allocation.service.IExpenseAllocationLineService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 费用分摊明细编排（gad_expense_allocation_line）：(allocation_id, line_no) 唯一；
 * 仅所属分摊单 DRAFT 可新增/修改/删除/整体替换；目标公司必填（允许跨公司承担）；
 * 承担部门/成本中心/项目为可选快照，比例 0~1 且最多 8 位小数，金额 &gt; 0 且币种与分摊单一致；
 * 草稿阶段明细金额合计不得超过分摊单总额，确认时必须相等；每次明细变动同步重算分摊单已分摊/未分摊金额。
 */
@Service
public class ExpenseAllocationLineServiceImpl implements IExpenseAllocationLineService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION_LINE;

    private final ExpenseAllocationLineTxService txService;

    private final ExpenseAllocationLineMapper lineMapper;

    private final ExpenseAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseAllocationLineServiceImpl(ExpenseAllocationLineTxService txService,
                                            ExpenseAllocationLineMapper lineMapper,
                                            ExpenseAllocationMapper allocationMapper,
                                            IdempotencyGuard idempotencyGuard,
                                            CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseAllocationLineVO> page(ExpenseAllocationLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseAllocationSupport.requireCompany(query.getCompanyId());
        Long allocationId = ValueFormats.requireId(query.getAllocationId(), "分摊单ID");
        requireAccessible(companyId, allocationId);
        ExpenseAllocationSupport.checkOptionalId(query.getTargetCompanyId(), "承担公司ID");
        long pageNum = ExpenseAllocationSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseAllocationSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseAllocationLine>lambdaQuery()
                .eq(ExpenseAllocationLine::getAllocationId, allocationId)
                .eq(query.getTargetCompanyId() != null,
                        ExpenseAllocationLine::getTargetCompanyId, query.getTargetCompanyId());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseAllocationLine::getTargetCostCenter, keyword)
                    .or().like(ExpenseAllocationLine::getTargetProjectCode, keyword)
                    .or().like(ExpenseAllocationLine::getLineRemark, keyword));
        }
        wrapper.orderByAsc(ExpenseAllocationLine::getLineNo);
        Page<ExpenseAllocationLine> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseAllocationLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseAllocationLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseAllocationLine> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseAllocationLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseAllocationSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "分摊明细ID");
        ExpenseAllocationLine line = requireLineAccessible(resolvedCompanyId, lineId);
        return toVO(line);
    }

    @Override
    public String add(ExpenseAllocationLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long allocationId = ValueFormats.requireId(request.getAllocationId(), "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_LINE_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_ADD,
                ExpenseAllocationSupport.str(companyId),
                ExpenseAllocationSupport.str(allocationId),
                ExpenseAllocationSupport.str(request.getLineNo()),
                ExpenseAllocationSupport.str(request.getTargetCompanyId()),
                ExpenseAllocationSupport.str(request.getTargetDepartmentId()),
                ExpenseAllocationSupport.trimToNull(request.getTargetCostCenter()),
                ExpenseAllocationSupport.trimToNull(request.getTargetProjectCode()),
                ExpenseAllocationSupport.decimal(request.getAllocationRatio()),
                ExpenseAllocationSupport.decimal(request.getAllocationBasisValue()),
                ExpenseAllocationSupport.decimal(request.getAllocatedAmount()),
                ExpenseAllocationSupport.upperOrNull(request.getCurrencyCode()),
                ExpenseAllocationSupport.trimToNull(request.getLineRemark()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseAllocation allocation = requireDraftAccessible(companyId, allocationId);
        ExpenseAllocationLine line = new ExpenseAllocationLine();
        fillFields(allocation, request, line);
        List<ExpenseAllocationLine> existing = loadLines(allocationId);
        Integer lineNo = request.getLineNo();
        if (lineNo != null) {
            if (lineNo <= 0) {
                throw new ServiceException("行号必须为正整数");
            }
            for (ExpenseAllocationLine item : existing) {
                if (Objects.equals(lineNo, item.getLineNo())) {
                    throw new ServiceException("分摊明细行号已存在：" + lineNo);
                }
            }
        } else {
            int max = 0;
            for (ExpenseAllocationLine item : existing) {
                if (item.getLineNo() != null && item.getLineNo() > max) {
                    max = item.getLineNo();
                }
            }
            lineNo = max + 1;
        }
        line.setLineNo(lineNo);
        BigDecimal newSum = sumLines(existing).add(line.getAllocatedAmount());
        BigDecimal totalAmount = allocation.getTotalAmount() == null
                ? BigDecimal.ZERO : allocation.getTotalAmount();
        if (newSum.compareTo(totalAmount) > 0) {
            throw new ServiceException("明细分摊金额合计(" + newSum.toPlainString()
                    + ")不得超过分摊总额(" + totalAmount.toPlainString() + ")");
        }
        return String.valueOf(txService.add(allocation, line, newSum,
                totalAmount.subtract(newSum), reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseAllocationLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(id, "分摊明细ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_LINE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_UPDATE,
                ExpenseAllocationSupport.str(companyId),
                ExpenseAllocationSupport.str(lineId),
                ExpenseAllocationSupport.str(request.getAllocationId()),
                ExpenseAllocationSupport.str(request.getLineNo()),
                ExpenseAllocationSupport.str(request.getTargetCompanyId()),
                ExpenseAllocationSupport.str(request.getTargetDepartmentId()),
                ExpenseAllocationSupport.trimToNull(request.getTargetCostCenter()),
                ExpenseAllocationSupport.trimToNull(request.getTargetProjectCode()),
                ExpenseAllocationSupport.decimal(request.getAllocationRatio()),
                ExpenseAllocationSupport.decimal(request.getAllocationBasisValue()),
                ExpenseAllocationSupport.decimal(request.getAllocatedAmount()),
                ExpenseAllocationSupport.upperOrNull(request.getCurrencyCode()),
                ExpenseAllocationSupport.trimToNull(request.getLineRemark()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocationLine current = requireLineAccessible(companyId, lineId);
        if (request.getAllocationId() != null
                && !Objects.equals(request.getAllocationId(), current.getAllocationId())) {
            throw new ServiceException("分摊明细所属分摊单不允许修改");
        }
        if (request.getLineNo() != null && !Objects.equals(request.getLineNo(), current.getLineNo())) {
            throw new ServiceException("分摊明细行号不允许修改");
        }
        ExpenseAllocation allocation = requireDraftAccessible(companyId, current.getAllocationId());
        ExpenseAllocationLine patch = new ExpenseAllocationLine();
        fillFields(allocation, request, patch);
        List<ExpenseAllocationLine> existing = loadLines(allocation.getId());
        BigDecimal newSum = BigDecimal.ZERO;
        boolean found = false;
        for (ExpenseAllocationLine item : existing) {
            if (Objects.equals(item.getId(), current.getId())) {
                found = true;
                continue;
            }
            if (item.getAllocatedAmount() != null) {
                newSum = newSum.add(item.getAllocatedAmount());
            }
        }
        if (!found) {
            BigDecimal base = sumLines(existing);
            newSum = base.subtract(current.getAllocatedAmount() == null
                    ? BigDecimal.ZERO : current.getAllocatedAmount());
        }
        newSum = newSum.add(patch.getAllocatedAmount());
        BigDecimal totalAmount = allocation.getTotalAmount() == null
                ? BigDecimal.ZERO : allocation.getTotalAmount();
        if (newSum.compareTo(totalAmount) > 0) {
            throw new ServiceException("明细分摊金额合计(" + newSum.toPlainString()
                    + ")不得超过分摊总额(" + totalAmount.toPlainString() + ")");
        }
        txService.update(allocation, current, patch, newSum, totalAmount.subtract(newSum),
                reason, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "分摊明细ID");
        String reason = ExpenseAllocationConstants.DEFAULT_LINE_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_DELETE,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(lineId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocationLine current = requireLineAccessible(resolvedCompanyId, lineId);
        ExpenseAllocation allocation = requireDraftAccessible(resolvedCompanyId,
                current.getAllocationId());
        List<ExpenseAllocationLine> existing = loadLines(allocation.getId());
        BigDecimal newSum = BigDecimal.ZERO;
        for (ExpenseAllocationLine item : existing) {
            if (Objects.equals(item.getId(), current.getId())) {
                continue;
            }
            if (item.getAllocatedAmount() != null) {
                newSum = newSum.add(item.getAllocatedAmount());
            }
        }
        BigDecimal totalAmount = allocation.getTotalAmount() == null
                ? BigDecimal.ZERO : allocation.getTotalAmount();
        txService.delete(allocation, current, newSum, totalAmount.subtract(newSum), reason,
                operator, key, fingerprint);
    }

    @Override
    public int replace(ExpenseAllocationLineReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long allocationId = ValueFormats.requireId(request.getAllocationId(), "分摊单ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_LINE_REPLACE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<ExpenseAllocationLineRequest> items = request.getItems() == null
                ? List.of() : request.getItems();
        if (items.size() > ExpenseAllocationConstants.MAX_PAGE_SIZE) {
            throw new ServiceException("分摊明细行过多，最多 "
                    + ExpenseAllocationConstants.MAX_PAGE_SIZE + " 行");
        }
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(ExpenseAllocationConstants.ACTION_REPLACE);
        parts.add(ExpenseAllocationSupport.str(companyId));
        parts.add(ExpenseAllocationSupport.str(allocationId));
        parts.add(reason);
        for (ExpenseAllocationLineRequest item : items) {
            if (item == null) {
                throw new ServiceException("分摊明细行不能为空");
            }
            parts.add(ExpenseAllocationSupport.str(item.getTargetCompanyId()));
            parts.add(ExpenseAllocationSupport.str(item.getTargetDepartmentId()));
            parts.add(ExpenseAllocationSupport.trimToNull(item.getTargetCostCenter()));
            parts.add(ExpenseAllocationSupport.trimToNull(item.getTargetProjectCode()));
            parts.add(ExpenseAllocationSupport.decimal(item.getAllocationRatio()));
            parts.add(ExpenseAllocationSupport.decimal(item.getAllocationBasisValue()));
            parts.add(ExpenseAllocationSupport.decimal(item.getAllocatedAmount()));
            parts.add(ExpenseAllocationSupport.upperOrNull(item.getCurrencyCode()));
            parts.add(ExpenseAllocationSupport.trimToNull(item.getLineRemark()));
        }
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return items.size();
        }
        ExpenseAllocation allocation = requireDraftAccessible(companyId, allocationId);
        List<ExpenseAllocationLine> lines = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        int lineNo = 1;
        for (ExpenseAllocationLineRequest item : items) {
            ExpenseAllocationLine line = new ExpenseAllocationLine();
            fillFields(allocation, item, line);
            line.setLineNo(lineNo++);
            lines.add(line);
            sum = sum.add(line.getAllocatedAmount());
        }
        BigDecimal totalAmount = allocation.getTotalAmount() == null
                ? BigDecimal.ZERO : allocation.getTotalAmount();
        if (sum.compareTo(totalAmount) > 0) {
            throw new ServiceException("明细分摊金额合计(" + sum.toPlainString()
                    + ")不得超过分摊总额(" + totalAmount.toPlainString() + ")");
        }
        txService.replace(allocation, lines, sum, totalAmount.subtract(sum), reason, operator, key,
                fingerprint);
        return lines.size();
    }

    // ------------------------------------------------------------ 内部

    private void fillFields(ExpenseAllocation allocation, ExpenseAllocationLineRequest request,
                            ExpenseAllocationLine line) {
        line.setTargetCompanyId(ValueFormats.requireId(request.getTargetCompanyId(), "承担公司ID"));
        line.setTargetDepartmentId(ExpenseAllocationSupport.optionalId(
                request.getTargetDepartmentId(), "承担部门ID"));
        line.setTargetCostCenter(ExpenseAllocationSupport.textOrNull(request.getTargetCostCenter(),
                ExpenseAllocationConstants.COST_CENTER_MAX_LEN, "承担成本中心编码"));
        line.setTargetProjectCode(ExpenseAllocationSupport.textOrNull(request.getTargetProjectCode(),
                ExpenseAllocationConstants.PROJECT_CODE_MAX_LEN, "承担项目编码"));
        line.setAllocationRatio(ExpenseAllocationSupport.optionalRatio(request.getAllocationRatio(),
                "分摊比例"));
        line.setAllocationBasisValue(ExpenseAllocationSupport.optionalNonNegativeAmount(
                request.getAllocationBasisValue(), "分摊依据数值"));
        line.setAllocatedAmount(ExpenseAllocationSupport.requirePositiveAmount(
                request.getAllocatedAmount(), "分摊金额"));
        String currency = ExpenseAllocationSupport.requireCurrency(request.getCurrencyCode(), "币种");
        if (!Objects.equals(allocation.getCurrencyCode(), currency)) {
            throw new ServiceException("分摊明细币种必须与分摊单币种一致");
        }
        line.setCurrencyCode(currency);
        line.setLineRemark(ExpenseAllocationSupport.textOrNull(request.getLineRemark(),
                ExpenseAllocationConstants.LINE_REMARK_MAX_LEN, "明细备注"));
    }

    private ExpenseAllocation requireDraftAccessible(Long companyId, Long allocationId) {
        ExpenseAllocation allocation = requireAccessible(companyId, allocationId);
        if (!ExpenseAllocationConstants.isAllocationEditable(allocation.getAllocationStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的分摊单允许维护明细，当前状态："
                    + allocation.getAllocationStatus());
        }
        return allocation;
    }

    private ExpenseAllocation requireAccessible(Long companyId, Long allocationId) {
        ExpenseAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("费用分摊单不存在或无权访问");
        }
        return allocation;
    }

    private ExpenseAllocationLine requireLineAccessible(Long companyId, Long lineId) {
        ExpenseAllocationLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用分摊明细不存在或无权访问");
        }
        requireAccessible(companyId, line.getAllocationId());
        return line;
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

    private ExpenseAllocationLineVO toVO(ExpenseAllocationLine line) {
        ExpenseAllocationLineVO vo = new ExpenseAllocationLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setAllocationId(ValueFormats.id(line.getAllocationId()));
        vo.setLineNo(line.getLineNo());
        vo.setTargetCompanyId(ValueFormats.id(line.getTargetCompanyId()));
        vo.setTargetDepartmentId(ValueFormats.id(line.getTargetDepartmentId()));
        vo.setTargetCostCenter(line.getTargetCostCenter());
        vo.setTargetProjectCode(line.getTargetProjectCode());
        vo.setAllocationRatio(ExpenseAllocationSupport.decimal(line.getAllocationRatio()));
        vo.setAllocationBasisValue(ExpenseAllocationSupport.decimal(line.getAllocationBasisValue()));
        vo.setAllocatedAmount(ExpenseAllocationSupport.decimal(line.getAllocatedAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setLineRemark(line.getLineRemark());
        vo.setCreatedAt(ExpenseAllocationSupport.dateTime(line.getCreatedAt()));
        return vo;
    }
}
