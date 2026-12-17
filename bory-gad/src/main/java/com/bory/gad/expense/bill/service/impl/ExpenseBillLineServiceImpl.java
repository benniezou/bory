package com.bory.gad.expense.bill.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.domain.ExpenseBillLine;
import com.bory.gad.expense.bill.dto.ExpenseBillLineQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillLineReplaceRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillLineRequest;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.IExpenseBillLineService;
import com.bory.gad.expense.bill.vo.ExpenseBillLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 行政费用明细编排（gad_expense_line）：(expense_id, line_no) 唯一；仅 DRAFT 费用单可增改删/整体替换；
 * 行号可自动或指定；金额非负且 gross = net + tax；明细合计联动主单金额并走 version CAS。
 */
@Service
public class ExpenseBillLineServiceImpl implements IExpenseBillLineService {

    private final ExpenseBillLineTxService txService;

    private final ExpenseBillLineMapper lineMapper;

    private final ExpenseBillMapper billMapper;

    private final ExpenseCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBillLineServiceImpl(ExpenseBillLineTxService txService,
                                      ExpenseBillLineMapper lineMapper,
                                      ExpenseBillMapper billMapper,
                                      ExpenseCategoryMapper categoryMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ExpenseBillLineVO> page(ExpenseBillLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBillSupport.requireCompany(query.getCompanyId());
        Long expenseId = ValueFormats.requireId(query.getExpenseId(), "费用单ID");
        ExpenseBillSupport.checkOptionalId(query.getExpenseCategoryId(), "费用分类ID");
        requireBill(companyId, expenseId);
        long pageNum = ExpenseBillSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBillSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseBillLine>lambdaQuery()
                .eq(ExpenseBillLine::getExpenseId, expenseId)
                .eq(query.getExpenseCategoryId() != null, ExpenseBillLine::getExpenseCategoryId,
                        query.getExpenseCategoryId());
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(ExpenseBillLine::getLineDescription, query.getKeyword().trim());
        }
        wrapper.orderByAsc(ExpenseBillLine::getLineNo).orderByAsc(ExpenseBillLine::getId);
        Page<ExpenseBillLine> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBillLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBillLineVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<ExpenseBillLine> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBillLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        ExpenseBillLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        ExpenseBill bill = billMapper.selectById(line.getExpenseId());
        if (bill == null || !resolvedCompanyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        return toVO(line);
    }

    // ------------------------------------------------------------ 新增（仅 DRAFT，行号自动或指定）

    @Override
    public String add(ExpenseBillLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用单ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_LINE_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBillConstants.ACTION_ADD, companyId, expenseId, null,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(ExpenseBillConstants.BIZ_BILL_LINE, key,
                fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBill bill = requireEditableBill(companyId, expenseId);
        requireCategory(companyId, fields.expenseCategoryId, false);
        List<ExpenseBillLine> existing = loadLines(expenseId);
        if (fields.lineNo != null && lineNoExists(existing, fields.lineNo, null)) {
            throw new ServiceException("费用明细行号已存在");
        }
        int lineNo = fields.lineNo != null ? fields.lineNo : nextLineNo(existing);
        ExpenseBillLine line = buildLine(fields, lineNo);
        BigDecimal newNet = sumLines(existing, ExpenseBillLine::getNetAmount, null).add(fields.netAmount);
        BigDecimal newTax = sumLines(existing, ExpenseBillLine::getTaxAmount, null).add(fields.taxAmount);
        BigDecimal newGross = sumLines(existing, ExpenseBillLine::getGrossAmount, null).add(fields.grossAmount);
        return String.valueOf(txService.add(bill, line, newNet, newTax, newGross, reason, operator, key,
                fingerprint));
    }

    // ------------------------------------------------------------ 修改（仅 DRAFT，行号唯一）

    @Override
    public void update(Long id, ExpenseBillLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用单ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_LINE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBillConstants.ACTION_UPDATE, companyId, expenseId, lineId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(ExpenseBillConstants.BIZ_BILL_LINE, key,
                fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill bill = requireEditableBill(companyId, expenseId);
        ExpenseBillLine current = lineMapper.selectById(lineId);
        if (current == null || !expenseId.equals(current.getExpenseId())) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        boolean sameCategory = fields.expenseCategoryId.equals(current.getExpenseCategoryId());
        requireCategory(companyId, fields.expenseCategoryId, sameCategory);
        List<ExpenseBillLine> existing = loadLines(expenseId);
        int targetLineNo = fields.lineNo != null ? fields.lineNo : current.getLineNo();
        if (fields.lineNo != null && lineNoExists(existing, targetLineNo, lineId)) {
            throw new ServiceException("费用明细行号已存在");
        }
        ExpenseBillLine patch = buildLine(fields, targetLineNo);
        BigDecimal newNet = sumLines(existing, ExpenseBillLine::getNetAmount, lineId).add(fields.netAmount);
        BigDecimal newTax = sumLines(existing, ExpenseBillLine::getTaxAmount, lineId).add(fields.taxAmount);
        BigDecimal newGross = sumLines(existing, ExpenseBillLine::getGrossAmount, lineId)
                .add(fields.grossAmount);
        txService.update(bill, current, patch, newNet, newTax, newGross, reason, operator, key,
                fingerprint);
    }

    // ------------------------------------------------------------ 删除（仅 DRAFT，物理删除明细行但主单不删除）

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        String reason = ExpenseBillConstants.DEFAULT_LINE_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(ExpenseBillConstants.BIZ_BILL_LINE,
                ExpenseBillConstants.ACTION_DELETE, ExpenseBillSupport.str(resolvedCompanyId),
                ExpenseBillSupport.str(lineId), reason));
        Long replayed = idempotencyGuard.findReplayResult(ExpenseBillConstants.BIZ_BILL_LINE, key,
                fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBillLine current = lineMapper.selectById(lineId);
        if (current == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        ExpenseBill bill = requireEditableBill(resolvedCompanyId, current.getExpenseId());
        List<ExpenseBillLine> existing = loadLines(current.getExpenseId());
        BigDecimal newNet = sumLines(existing, ExpenseBillLine::getNetAmount, lineId);
        BigDecimal newTax = sumLines(existing, ExpenseBillLine::getTaxAmount, lineId);
        BigDecimal newGross = sumLines(existing, ExpenseBillLine::getGrossAmount, lineId);
        txService.delete(bill, current, newNet, newTax, newGross, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 整体替换（仅 DRAFT，重算合计）

    @Override
    public String replace(ExpenseBillLineReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用单ID");
        List<ExpenseBillLineRequest> items = request.getItems() == null ? List.of() : request.getItems();
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_LINE_REPLACE_REASON);
        List<Fields> normalized = new ArrayList<>();
        for (ExpenseBillLineRequest item : items) {
            if (item == null) {
                throw new ServiceException("明细项不能为空");
            }
            if (item.getCompanyId() != null && !companyId.equals(item.getCompanyId())) {
                throw new ServiceException("请求体公司ID与路径公司ID不一致");
            }
            if (item.getExpenseId() != null && !expenseId.equals(item.getExpenseId())) {
                throw new ServiceException("明细行费用单ID与替换目标不一致");
            }
            normalized.add(normalizeFields(item));
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = replaceFingerprint(companyId, expenseId, normalized, reason);
        Long replayed = idempotencyGuard.findReplayResult(ExpenseBillConstants.BIZ_BILL_LINE, key,
                fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBill bill = requireEditableBill(companyId, expenseId);
        Set<Integer> usedLineNos = new HashSet<>();
        List<ExpenseBillLine> lines = new ArrayList<>();
        BigDecimal sumNet = BigDecimal.ZERO;
        BigDecimal sumTax = BigDecimal.ZERO;
        BigDecimal sumGross = BigDecimal.ZERO;
        for (int i = 0; i < normalized.size(); i++) {
            Fields fields = normalized.get(i);
            int lineNo = fields.lineNo != null ? fields.lineNo : i + 1;
            if (!usedLineNos.add(lineNo)) {
                throw new ServiceException("费用明细行号已存在");
            }
            requireCategory(companyId, fields.expenseCategoryId, false);
            lines.add(buildLine(fields, lineNo));
            sumNet = sumNet.add(fields.netAmount);
            sumTax = sumTax.add(fields.taxAmount);
            sumGross = sumGross.add(fields.grossAmount);
        }
        return txService.replace(bill, lines, sumNet, sumTax, sumGross, reason, operator, key,
                fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseBill requireBill(Long companyId, Long expenseId) {
        ExpenseBill bill = billMapper.selectById(expenseId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用单不存在或无权访问");
        }
        return bill;
    }

    private ExpenseBill requireEditableBill(Long companyId, Long expenseId) {
        ExpenseBill bill = requireBill(companyId, expenseId);
        if (!ExpenseBillConstants.isBillEditable(bill.getExpenseStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用单允许维护明细，当前状态："
                    + bill.getExpenseStatus());
        }
        return bill;
    }

    private ExpenseCategory requireCategory(Long companyId, Long categoryId, boolean allowInactive) {
        ExpenseCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("费用分类不存在或无权访问");
        }
        if (!allowInactive && ExpenseBaseConstants.CATEGORY_STATUS_INACTIVE.equals(category.getStatus())) {
            throw new ServiceException("费用分类已停用，不允许使用");
        }
        return category;
    }

    private List<ExpenseBillLine> loadLines(Long expenseId) {
        List<ExpenseBillLine> lines = lineMapper.selectList(Wrappers.<ExpenseBillLine>lambdaQuery()
                .eq(ExpenseBillLine::getExpenseId, expenseId));
        return lines == null ? List.of() : lines;
    }

    private static boolean lineNoExists(List<ExpenseBillLine> existing, Integer lineNo,
                                        Long excludeLineId) {
        if (lineNo == null) {
            return false;
        }
        for (ExpenseBillLine line : existing) {
            if (excludeLineId != null && excludeLineId.equals(line.getId())) {
                continue;
            }
            if (lineNo.equals(line.getLineNo())) {
                return true;
            }
        }
        return false;
    }

    private static int nextLineNo(List<ExpenseBillLine> existing) {
        int max = 0;
        for (ExpenseBillLine line : existing) {
            if (line.getLineNo() != null && line.getLineNo() > max) {
                max = line.getLineNo();
            }
        }
        return max + 1;
    }

    private static BigDecimal sumLines(List<ExpenseBillLine> lines,
                                       Function<ExpenseBillLine, BigDecimal> getter, Long excludeLineId) {
        BigDecimal total = BigDecimal.ZERO;
        for (ExpenseBillLine line : lines) {
            if (excludeLineId != null && excludeLineId.equals(line.getId())) {
                continue;
            }
            BigDecimal value = getter.apply(line);
            if (value != null) {
                total = total.add(value);
            }
        }
        return total;
    }

    private static Fields normalizeFields(ExpenseBillLineRequest request) {
        Fields fields = new Fields();
        if (request.getLineNo() != null && request.getLineNo() <= 0) {
            throw new ServiceException("费用明细行号必须为正整数");
        }
        fields.lineNo = request.getLineNo();
        fields.sourceLineId = ExpenseBillSupport.optionalId(request.getSourceLineId(), "来源明细ID");
        fields.lineDescription = ExpenseBillSupport.requireText(request.getLineDescription(), "明细说明",
                ExpenseBillConstants.LINE_DESC_MAX_LEN);
        fields.expenseCategoryId = ValueFormats.requireId(request.getExpenseCategoryId(), "费用分类ID");
        fields.quantity = ExpenseBillSupport.optionalNonNegativeAmount(request.getQuantity(), "数量");
        fields.unitCode = ExpenseBillSupport.textOrNull(request.getUnitCode(),
                ExpenseBillConstants.UNIT_CODE_MAX_LEN, "单位编码");
        fields.unitPrice = ExpenseBillSupport.optionalNonNegativeAmount(request.getUnitPrice(), "单价");
        fields.netAmount = ExpenseBillSupport.amountOrZero(request.getNetAmount(), "不含税金额");
        fields.taxAmount = ExpenseBillSupport.amountOrZero(request.getTaxAmount(), "税额");
        fields.grossAmount = ExpenseBillSupport.amountOrZero(request.getGrossAmount(), "含税金额");
        ExpenseBillSupport.assertAmountBalance(fields.netAmount, fields.taxAmount, fields.grossAmount,
                "费用明细");
        fields.taxRate = ExpenseBillSupport.optionalTaxRate(request.getTaxRate(), "税率");
        fields.departmentId = ExpenseBillSupport.optionalId(request.getDepartmentId(), "部门ID");
        fields.costCenterCode = ExpenseBillSupport.textOrNull(request.getCostCenterCode(),
                ExpenseBillConstants.COST_CENTER_MAX_LEN, "成本中心编码");
        fields.projectCode = ExpenseBillSupport.textOrNull(request.getProjectCode(),
                ExpenseBillConstants.PROJECT_CODE_MAX_LEN, "项目编码");
        fields.remark = ExpenseBillSupport.textOrNull(request.getRemark(),
                ExpenseBillConstants.LINE_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static ExpenseBillLine buildLine(Fields fields, int lineNo) {
        ExpenseBillLine line = new ExpenseBillLine();
        line.setLineNo(lineNo);
        line.setSourceLineId(fields.sourceLineId);
        line.setLineDescription(fields.lineDescription);
        line.setExpenseCategoryId(fields.expenseCategoryId);
        line.setQuantity(fields.quantity);
        line.setUnitCode(fields.unitCode);
        line.setUnitPrice(fields.unitPrice);
        line.setNetAmount(fields.netAmount);
        line.setTaxRate(fields.taxRate);
        line.setTaxAmount(fields.taxAmount);
        line.setGrossAmount(fields.grossAmount);
        line.setDepartmentId(fields.departmentId);
        line.setCostCenterCode(fields.costCenterCode);
        line.setProjectCode(fields.projectCode);
        line.setRemark(fields.remark);
        return line;
    }

    private static String fingerprint(String action, Long companyId, Long expenseId, Long lineId,
                                      Fields fields, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(ExpenseBillConstants.BIZ_BILL_LINE);
        parts.add(action);
        parts.add(ExpenseBillSupport.str(companyId));
        parts.add(ExpenseBillSupport.str(expenseId));
        parts.add(ExpenseBillSupport.str(lineId));
        appendFields(parts, fields);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static String replaceFingerprint(Long companyId, Long expenseId, List<Fields> items,
                                             String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(ExpenseBillConstants.BIZ_BILL_LINE);
        parts.add(ExpenseBillConstants.ACTION_REPLACE);
        parts.add(ExpenseBillSupport.str(companyId));
        parts.add(ExpenseBillSupport.str(expenseId));
        parts.add(String.valueOf(items.size()));
        for (Fields fields : items) {
            appendFields(parts, fields);
        }
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static void appendFields(List<String> parts, Fields fields) {
        parts.add(ExpenseBillSupport.str(fields.lineNo));
        parts.add(ExpenseBillSupport.str(fields.sourceLineId));
        parts.add(fields.lineDescription);
        parts.add(ExpenseBillSupport.str(fields.expenseCategoryId));
        parts.add(ExpenseBillSupport.decimal(fields.quantity));
        parts.add(fields.unitCode);
        parts.add(ExpenseBillSupport.decimal(fields.unitPrice));
        parts.add(ExpenseBillSupport.decimal(fields.netAmount));
        parts.add(ExpenseBillSupport.decimal(fields.taxRate));
        parts.add(ExpenseBillSupport.decimal(fields.taxAmount));
        parts.add(ExpenseBillSupport.decimal(fields.grossAmount));
        parts.add(ExpenseBillSupport.str(fields.departmentId));
        parts.add(fields.costCenterCode);
        parts.add(fields.projectCode);
        parts.add(fields.remark);
    }

    private ExpenseBillLineVO toVO(ExpenseBillLine line) {
        ExpenseBillLineVO vo = new ExpenseBillLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setExpenseId(ValueFormats.id(line.getExpenseId()));
        vo.setLineNo(line.getLineNo());
        vo.setSourceLineId(ValueFormats.id(line.getSourceLineId()));
        vo.setLineDescription(line.getLineDescription());
        vo.setExpenseCategoryId(ValueFormats.id(line.getExpenseCategoryId()));
        vo.setQuantity(ExpenseBillSupport.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setUnitPrice(ExpenseBillSupport.decimal(line.getUnitPrice()));
        vo.setNetAmount(ExpenseBillSupport.decimal(line.getNetAmount()));
        vo.setTaxRate(ExpenseBillSupport.decimal(line.getTaxRate()));
        vo.setTaxAmount(ExpenseBillSupport.decimal(line.getTaxAmount()));
        vo.setGrossAmount(ExpenseBillSupport.decimal(line.getGrossAmount()));
        vo.setDepartmentId(ValueFormats.id(line.getDepartmentId()));
        vo.setCostCenterCode(line.getCostCenterCode());
        vo.setProjectCode(line.getProjectCode());
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ExpenseBillSupport.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ExpenseBillSupport.dateTime(line.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Integer lineNo;
        private Long sourceLineId;
        private String lineDescription;
        private Long expenseCategoryId;
        private BigDecimal quantity;
        private String unitCode;
        private BigDecimal unitPrice;
        private BigDecimal netAmount;
        private BigDecimal taxRate;
        private BigDecimal taxAmount;
        private BigDecimal grossAmount;
        private Long departmentId;
        private String costCenterCode;
        private String projectCode;
        private String remark;
    }
}
