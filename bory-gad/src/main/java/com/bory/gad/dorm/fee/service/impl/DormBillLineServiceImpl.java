package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.fee.dto.DormBillLineQuery;
import com.bory.gad.dorm.fee.dto.DormBillLineReplaceRequest;
import com.bory.gad.dorm.fee.dto.DormBillLineRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.mapper.DormFeeRuleMapper;
import com.bory.gad.dorm.fee.service.IDormBillLineService;
import com.bory.gad.dorm.fee.vo.DormBillLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 宿舍费用账单明细编排（gad_dormitory_bill_line）。
 *
 * <p>关键规则：
 * <ul>
 *   <li>明细表无 company_id，归属由所属账单校验；仅 DRAFT 账单允许新增/修改/删除/整体替换明细；</li>
 *   <li>line_no 账单内唯一（新增默认最大+1，整体替换默认按序号编号）；</li>
 *   <li>fee_rule_id 传入须为同公司存在的收费规则（不强制 ACTIVE）；</li>
 *   <li>数量 &gt; 0（默认 1）、单价 ≥ 0（默认 0）、金额 ≥ 0 必填、币种必填且与账单币种一致；使用日期结束 ≥ 开始；</li>
 *   <li>calculation_snapshot 固化收费规则版本与计算依据（历史账单不随新标准生效变化），确认后不可再改（因仅 DRAFT 可维护）；</li>
 *   <li>每次明细变更同事务重算账单 total/outstanding（见 TxService）。</li>
 * </ul>
 */
@Service
public class DormBillLineServiceImpl implements IDormBillLineService {

    private static final String LINE_BIZ = DormFeeConstants.BIZ_BILL_LINE;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final DormBillLineTxService txService;

    private final DormBillLineMapper lineMapper;

    private final DormBillMapper billMapper;

    private final DormFeeRuleMapper feeRuleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormBillLineServiceImpl(DormBillLineTxService txService,
                                   DormBillLineMapper lineMapper,
                                   DormBillMapper billMapper,
                                   DormFeeRuleMapper feeRuleMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.feeRuleMapper = feeRuleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DormBillLineVO> page(DormBillLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormFeeSupport.requireCompany(query.getCompanyId());
        Long billId = ValueFormats.requireId(query.getBillId(), "账单ID");
        requireBill(companyId, billId);
        DormFeeSupport.checkOptionalId(query.getFeeRuleId(), "收费规则ID");
        long pageNum = DormFeeSupport.pageNum(query.getPageNum());
        long pageSize = DormFeeSupport.pageSize(query.getPageSize());
        String feeType = StringUtils.hasText(query.getFeeType())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getFeeType(),
                        DormFeeConstants.FEE_TYPES, "收费类型") : null;
        Page<DormBillLine> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, billId)
                .eq(feeType != null, DormBillLine::getFeeType, feeType)
                .eq(query.getFeeRuleId() != null, DormBillLine::getFeeRuleId, query.getFeeRuleId());
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormBillLine::getFeeDescription, query.getKeyword().trim());
        }
        wrapper.orderByAsc(DormBillLine::getLineNo).orderByAsc(DormBillLine::getId);
        IPage<DormBillLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormBillLineVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormBillLine> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormBillLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        DormBillLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        DormBill bill = billMapper.selectById(line.getBillId());
        if (bill == null || !resolvedCompanyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        return toVO(line);
    }

    // ------------------------------------------------------------ 新增明细

    @Override
    public String add(DormBillLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long billId = ValueFormats.requireId(request.getBillId(), "账单ID");
        Fields fields = normalizeFields(request, null);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_LINE_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_ADD, companyId, billId, List.of(fields), reason);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormBill bill = requireBill(companyId, billId);
        assertEditable(bill);
        DormFeeRule rule = resolveFeeRule(companyId, fields.feeRuleId);
        assertCurrencyMatchesBill(fields, bill);
        Integer lineNo = fields.lineNo;
        if (lineNo == null) {
            lineNo = nextLineNo(bill.getId());
        } else {
            Long count = lineMapper.selectCount(Wrappers.<DormBillLine>lambdaQuery()
                    .eq(DormBillLine::getBillId, bill.getId())
                    .eq(DormBillLine::getLineNo, lineNo));
            if (count != null && count > 0L) {
                throw new ServiceException("费用明细行号已存在：" + lineNo);
            }
        }
        DormBillLine line = buildLine(fields, rule, lineNo, LocalDateTime.now());
        Long id = txService.add(bill, line, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    // ------------------------------------------------------------ 修改明细

    @Override
    public void update(Long id, DormBillLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        Fields fields = normalizeFields(request, null);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_LINE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormFeeConstants.ACTION_UPDATE, companyId, lineId, List.of(fields), reason);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBillLine current = lineMapper.selectById(lineId);
        if (current == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        if (request.getBillId() != null && !request.getBillId().equals(current.getBillId())) {
            throw new ServiceException("费用明细所属账单不允许修改");
        }
        DormBill bill = billMapper.selectById(current.getBillId());
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        assertEditable(bill);
        DormFeeRule rule = resolveFeeRule(companyId, fields.feeRuleId);
        assertCurrencyMatchesBill(fields, bill);
        Integer lineNo = fields.lineNo == null ? current.getLineNo() : fields.lineNo;
        Long count = lineMapper.selectCount(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, bill.getId())
                .eq(DormBillLine::getLineNo, lineNo)
                .ne(DormBillLine::getId, current.getId()));
        if (count != null && count > 0L) {
            throw new ServiceException("费用明细行号已存在：" + lineNo);
        }
        DormBillLine built = buildLine(fields, rule, lineNo, LocalDateTime.now());
        DormBillLine patch = DormFeeSupport.copyLine(current);
        patch.setLineNo(built.getLineNo());
        patch.setFeeType(built.getFeeType());
        patch.setFeeRuleId(built.getFeeRuleId());
        patch.setFeeDescription(built.getFeeDescription());
        patch.setQuantity(built.getQuantity());
        patch.setUnitCode(built.getUnitCode());
        patch.setUnitPrice(built.getUnitPrice());
        patch.setAmount(built.getAmount());
        patch.setCurrencyCode(built.getCurrencyCode());
        patch.setUsageStartDate(built.getUsageStartDate());
        patch.setUsageEndDate(built.getUsageEndDate());
        patch.setCalculationSnapshot(built.getCalculationSnapshot());
        txService.update(bill, current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 删除明细

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        String reason = DormFeeConstants.DEFAULT_LINE_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(LINE_BIZ,
                DormFeeConstants.ACTION_DELETE, DormFeeSupport.str(resolvedCompanyId),
                DormFeeSupport.str(lineId), reason));
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormBillLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        DormBill bill = billMapper.selectById(line.getBillId());
        if (bill == null || !resolvedCompanyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        assertEditable(bill);
        txService.delete(bill, line, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 整体替换明细

    @Override
    public int replace(DormBillLineReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long billId = ValueFormats.requireId(request.getBillId(), "账单ID");
        List<Fields> items = normalizeItems(request.getItems(), billId);
        String reason = DormFeeSupport.reasonOrDefault(request.getReason(),
                DormFeeConstants.DEFAULT_LINE_REPLACE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(LINE_BIZ);
        parts.add(DormFeeConstants.ACTION_REPLACE);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(billId));
        parts.add(DormFeeSupport.str(items.size()));
        for (Fields item : items) {
            appendFields(parts, item);
        }
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            Long count = lineMapper.selectCount(Wrappers.<DormBillLine>lambdaQuery()
                    .eq(DormBillLine::getBillId, billId));
            return count == null ? 0 : count.intValue();
        }
        DormBill bill = requireBill(companyId, billId);
        assertEditable(bill);
        LocalDateTime now = LocalDateTime.now();
        List<DormBillLine> lines = new ArrayList<>();
        for (Fields item : items) {
            DormFeeRule rule = resolveFeeRule(companyId, item.feeRuleId);
            assertCurrencyMatchesBill(item, bill);
            lines.add(buildLine(item, rule, item.lineNo, now));
        }
        return txService.replace(bill, lines, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：校验与归一

    private DormBill requireBill(Long companyId, Long billId) {
        DormBill bill = billMapper.selectById(billId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("账单不存在或无权访问");
        }
        return bill;
    }

    private static void assertEditable(DormBill bill) {
        if (!DormFeeConstants.isBillEditable(bill.getBillStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态："
                    + bill.getBillStatus());
        }
    }

    private DormFeeRule resolveFeeRule(Long companyId, Long feeRuleId) {
        if (feeRuleId == null) {
            return null;
        }
        DormFeeRule rule = feeRuleMapper.selectById(feeRuleId);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("收费规则不存在或无权访问");
        }
        return rule;
    }

    private static void assertCurrencyMatchesBill(Fields fields, DormBill bill) {
        if (!fields.currencyCode.equals(bill.getCurrencyCode())) {
            throw new ServiceException("费用明细币种必须与账单币种一致");
        }
    }

    private Integer nextLineNo(Long billId) {
        List<DormBillLine> existing = lineMapper.selectList(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, billId));
        int max = 0;
        if (existing != null) {
            for (DormBillLine item : existing) {
                if (item.getLineNo() != null && item.getLineNo() > max) {
                    max = item.getLineNo();
                }
            }
        }
        return max + 1;
    }

    private static List<Fields> normalizeItems(List<DormBillLineRequest> requests, Long billId) {
        List<Fields> items = new ArrayList<>();
        if (requests == null) {
            return items;
        }
        Set<Integer> lineNos = new HashSet<>();
        int index = 0;
        for (DormBillLineRequest request : requests) {
            if (request == null) {
                throw new ServiceException("费用明细不能为空");
            }
            if (request.getBillId() != null && !request.getBillId().equals(billId)) {
                throw new ServiceException("费用明细所属账单不允许修改");
            }
            index++;
            Fields fields = normalizeFields(request, index);
            if (!lineNos.add(fields.lineNo)) {
                throw new ServiceException("费用明细行号重复：" + fields.lineNo);
            }
            items.add(fields);
        }
        return items;
    }

    private static Fields normalizeFields(DormBillLineRequest request, Integer defaultLineNo) {
        Fields fields = new Fields();
        Integer lineNo = request.getLineNo() != null ? request.getLineNo() : defaultLineNo;
        if (lineNo != null && lineNo <= 0) {
            throw new ServiceException("费用明细行号必须大于 0");
        }
        fields.lineNo = lineNo;
        fields.feeType = DormFeeSupport.normalizeRequired(request.getFeeType(),
                DormFeeConstants.FEE_TYPES, "收费类型");
        fields.feeRuleId = DormFeeSupport.optionalId(request.getFeeRuleId(), "收费规则ID");
        fields.feeDescription = DormFeeSupport.textOrNull(request.getFeeDescription(),
                DormFeeConstants.FEE_DESC_MAX_LEN, "费用说明");
        BigDecimal quantity = request.getQuantity() == null
                ? BigDecimal.ONE : ValueFormats.requirePositive(request.getQuantity(), "计费数量");
        fields.quantity = quantity;
        fields.unitCode = DormFeeSupport.textOrNull(request.getUnitCode(),
                DormFeeConstants.UNIT_CODE_MAX_LEN, "计费单位编码");
        fields.unitPrice = request.getUnitPrice() == null
                ? ZERO : DormFeeSupport.requireAmount(request.getUnitPrice(), "单价");
        fields.amount = DormFeeSupport.requireAmount(request.getAmount(), "金额");
        fields.currencyCode = DormFeeSupport.requireCurrency(request.getCurrencyCode());
        fields.usageStartDate = request.getUsageStartDate();
        fields.usageEndDate = request.getUsageEndDate();
        DormFeeSupport.assertDateRange(fields.usageStartDate, fields.usageEndDate,
                "使用结束日期不能早于使用开始日期");
        fields.calculationSnapshot = DormFeeSupport.normalizeJsonOrNull(
                request.getCalculationSnapshot(), "计算依据快照");
        return fields;
    }

    private static DormBillLine buildLine(Fields fields, DormFeeRule rule, Integer lineNo, LocalDateTime now) {
        DormBillLine line = new DormBillLine();
        line.setLineNo(lineNo);
        line.setFeeType(fields.feeType);
        line.setFeeRuleId(fields.feeRuleId);
        line.setFeeDescription(fields.feeDescription);
        line.setQuantity(fields.quantity);
        line.setUnitCode(fields.unitCode);
        line.setUnitPrice(fields.unitPrice);
        line.setAmount(fields.amount);
        line.setCurrencyCode(fields.currencyCode);
        line.setUsageStartDate(fields.usageStartDate);
        line.setUsageEndDate(fields.usageEndDate);
        line.setCalculationSnapshot(fields.calculationSnapshot != null
                ? fields.calculationSnapshot
                : DormFeeSupport.calculationSnapshot(rule, line, now));
        return line;
    }

    private static String fingerprint(String action, Long companyId, Long secondId,
                                      List<Fields> items, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(LINE_BIZ);
        parts.add(action);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(secondId));
        parts.add(DormFeeSupport.str(items.size()));
        for (Fields item : items) {
            appendFields(parts, item);
        }
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static void appendFields(List<String> parts, Fields fields) {
        parts.add(DormFeeSupport.str(fields.lineNo));
        parts.add(fields.feeType);
        parts.add(DormFeeSupport.str(fields.feeRuleId));
        parts.add(fields.feeDescription);
        parts.add(DormFeeSupport.decimal(fields.quantity));
        parts.add(fields.unitCode);
        parts.add(DormFeeSupport.decimal(fields.unitPrice));
        parts.add(DormFeeSupport.decimal(fields.amount));
        parts.add(fields.currencyCode);
        parts.add(DormFeeSupport.date(fields.usageStartDate));
        parts.add(DormFeeSupport.date(fields.usageEndDate));
        parts.add(fields.calculationSnapshot);
    }

    private DormBillLineVO toVO(DormBillLine line) {
        DormBillLineVO vo = new DormBillLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setBillId(ValueFormats.id(line.getBillId()));
        vo.setLineNo(line.getLineNo());
        vo.setFeeType(line.getFeeType());
        vo.setFeeRuleId(ValueFormats.id(line.getFeeRuleId()));
        vo.setFeeDescription(line.getFeeDescription());
        vo.setQuantity(ValueFormats.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setAmount(ValueFormats.decimal(line.getAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setUsageStartDate(DormFeeSupport.date(line.getUsageStartDate()));
        vo.setUsageEndDate(DormFeeSupport.date(line.getUsageEndDate()));
        vo.setCalculationSnapshot(line.getCalculationSnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    private static final class Fields {
        private Integer lineNo;
        private String feeType;
        private Long feeRuleId;
        private String feeDescription;
        private BigDecimal quantity;
        private String unitCode;
        private BigDecimal unitPrice;
        private BigDecimal amount;
        private String currencyCode;
        private LocalDate usageStartDate;
        private LocalDate usageEndDate;
        private String calculationSnapshot;
    }
}
