package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealRecordLine;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineReplaceRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordLineMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.service.ICanteenMealRecordLineService;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordLineVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 就餐记录菜品明细编排：仅 NORMAL 记录可维护；菜品编码/名称快照落库；
 * 明细金额与补贴/应付自洽，且全部明细合计须与主记录原始金额、补贴金额、应付金额一致。
 */
@Service
public class CanteenMealRecordLineServiceImpl implements ICanteenMealRecordLineService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_RECORD_LINE;

    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(CanteenMealConstants.AMOUNT_SCALE,
            RoundingMode.HALF_UP);

    private final CanteenMealRecordLineTxService txService;

    private final CanteenMealRecordLineMapper lineMapper;

    private final CanteenMealRecordMapper recordMapper;

    private final CanteenDishMapper dishMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealRecordLineServiceImpl(CanteenMealRecordLineTxService txService,
                                            CanteenMealRecordLineMapper lineMapper,
                                            CanteenMealRecordMapper recordMapper,
                                            CanteenDishMapper dishMapper,
                                            IdempotencyGuard idempotencyGuard,
                                            CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.recordMapper = recordMapper;
        this.dishMapper = dishMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealRecordLineVO> page(CanteenMealRecordLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        Long recordId = ValueFormats.requireId(query.getMealRecordId(), "就餐记录ID");
        requireAccessibleRecord(companyId, recordId);
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<CanteenMealRecordLine>lambdaQuery()
                .eq(CanteenMealRecordLine::getMealRecordId, recordId)
                .eq(query.getDishId() != null, CanteenMealRecordLine::getDishId, query.getDishId())
                .orderByAsc(CanteenMealRecordLine::getLineNo)
                .orderByAsc(CanteenMealRecordLine::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealRecordLine::getDishNameSnapshot, keyword)
                    .or().like(CanteenMealRecordLine::getDishCodeSnapshot, keyword));
        }
        IPage<CanteenMealRecordLine> source = lineMapper.selectPage(new Page<>(pageNum, pageSize),
                wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealRecordLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealRecordLine> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealRecordLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "就餐明细ID");
        CanteenMealRecordLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("就餐明细不存在或无权访问");
        }
        CanteenMealRecord record = recordMapper.selectById(line.getMealRecordId());
        if (record == null || !resolvedCompanyId.equals(record.getCompanyId())) {
            throw new ServiceException("就餐明细不存在或无权访问");
        }
        return toVO(line);
    }

    @Override
    public String add(Long companyId, Long mealRecordId, CanteenMealRecordLineRequest request,
                      String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recordId = ValueFormats.requireId(mealRecordId, "就餐记录ID");
        CanteenMealRecord record = requireAccessibleRecord(resolvedCompanyId, recordId);
        LineFields fields = normalizeLine(resolvedCompanyId, record, request);
        String reason = CanteenMealConstants.DEFAULT_CREATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_CREATE,
                CanteenMealSupport.str(resolvedCompanyId), CanteenMealSupport.str(recordId),
                lineFingerprintParts(fields), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireNormalRecord(record);
        List<CanteenMealRecordLine> existing = loadLines(recordId);
        int lineNo;
        if (fields.lineNo == null) {
            int max = 0;
            for (CanteenMealRecordLine line : existing) {
                if (line.getLineNo() != null && line.getLineNo() > max) {
                    max = line.getLineNo();
                }
            }
            lineNo = max + 1;
        } else {
            lineNo = fields.lineNo;
            for (CanteenMealRecordLine line : existing) {
                if (lineNo == line.getLineNo()) {
                    throw new ServiceException("明细行号已存在");
                }
            }
        }
        CanteenMealRecordLine line = new CanteenMealRecordLine();
        line.setMealRecordId(recordId);
        line.setLineNo(lineNo);
        applyFields(line, fields);
        List<CanteenMealRecordLine> afterCheck = new ArrayList<>(existing);
        afterCheck.add(line);
        checkTotals(record, afterCheck);
        String beforeJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, existing);
        return String.valueOf(txService.add(record, line, existing, beforeJson, reason, operator, key,
                fingerprint));
    }

    @Override
    public void update(Long companyId, Long id, CanteenMealRecordLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "就餐明细ID");
        CanteenMealRecordLine currentLine = lineMapper.selectById(lineId);
        if (currentLine == null) {
            throw new ServiceException("就餐明细不存在或无权访问");
        }
        CanteenMealRecord record = recordMapper.selectById(currentLine.getMealRecordId());
        if (record == null || !resolvedCompanyId.equals(record.getCompanyId())) {
            throw new ServiceException("就餐明细不存在或无权访问");
        }
        LineFields fields = normalizeLine(resolvedCompanyId, record, request);
        int lineNo = fields.lineNo == null ? currentLine.getLineNo() : fields.lineNo;
        String reason = CanteenMealConstants.DEFAULT_UPDATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_UPDATE, CanteenMealSupport.str(resolvedCompanyId),
                CanteenMealSupport.str(lineId), "lineNo=" + lineNo, lineFingerprintParts(fields),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        requireNormalRecord(record);
        List<CanteenMealRecordLine> existing = loadLines(record.getId());
        List<CanteenMealRecordLine> updatedList = new ArrayList<>();
        for (CanteenMealRecordLine line : existing) {
            if (!line.getId().equals(lineId) && line.getLineNo() != null
                    && line.getLineNo() == lineNo) {
                throw new ServiceException("明细行号已存在");
            }
        }
        CanteenMealRecordLine patch = new CanteenMealRecordLine();
        patch.setId(currentLine.getId());
        patch.setMealRecordId(currentLine.getMealRecordId());
        patch.setLineNo(lineNo);
        applyFields(patch, fields);
        patch.setCreatedAt(currentLine.getCreatedAt());
        for (CanteenMealRecordLine line : existing) {
            updatedList.add(line.getId().equals(lineId) ? patch : line);
        }
        checkTotals(record, updatedList);
        String beforeJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, existing);
        String afterJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, updatedList);
        txService.update(record, currentLine, patch, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public int replace(CanteenMealRecordLineReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long recordId = ValueFormats.requireId(request.getMealRecordId(), "就餐记录ID");
        List<CanteenMealRecordLineRequest> items = request.getItems();
        if (items == null || items.isEmpty()) {
            throw new ServiceException("明细行不能为空");
        }
        CanteenMealRecord record = requireAccessibleRecord(companyId, recordId);
        List<LineFields> normalized = new ArrayList<>();
        Set<Integer> usedLineNos = new HashSet<>();
        int maxLineNo = 0;
        for (CanteenMealRecordLineRequest item : items) {
            if (item == null) {
                throw new ServiceException("明细行不能为空");
            }
            LineFields fields = normalizeLine(companyId, record, item);
            if (fields.lineNo != null) {
                if (!usedLineNos.add(fields.lineNo)) {
                    throw new ServiceException("明细行号已存在");
                }
                if (fields.lineNo > maxLineNo) {
                    maxLineNo = fields.lineNo;
                }
            }
            normalized.add(fields);
        }
        int nextLineNo = maxLineNo + 1;
        for (LineFields fields : normalized) {
            if (fields.lineNo == null) {
                while (usedLineNos.contains(nextLineNo)) {
                    nextLineNo++;
                }
                fields.lineNo = nextLineNo;
                usedLineNos.add(nextLineNo);
                nextLineNo++;
            }
        }
        String rawReason = CanteenMealSupport.firstNonBlank(request.getReason(),
                request.getChangeReason());
        String reason = CanteenMealSupport.reasonOrDefault(rawReason,
                CanteenMealConstants.DEFAULT_REPLACE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(CanteenMealConstants.ACTION_REPLACE);
        parts.add(CanteenMealSupport.str(companyId));
        parts.add(CanteenMealSupport.str(recordId));
        for (LineFields fields : normalized) {
            parts.add("lineNo=" + fields.lineNo);
            parts.add(lineFingerprintParts(fields));
        }
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return replayed.intValue();
        }
        requireNormalRecord(record);
        List<CanteenMealRecordLine> newLines = new ArrayList<>();
        for (LineFields fields : normalized) {
            CanteenMealRecordLine line = new CanteenMealRecordLine();
            line.setMealRecordId(recordId);
            line.setLineNo(fields.lineNo);
            applyFields(line, fields);
            newLines.add(line);
        }
        checkTotals(record, newLines);
        List<CanteenMealRecordLine> beforeLines = loadLines(recordId);
        String beforeJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, beforeLines);
        return txService.replace(record, newLines, beforeJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenMealRecord requireAccessibleRecord(Long companyId, Long recordId) {
        CanteenMealRecord record = recordMapper.selectById(recordId);
        if (record == null || !companyId.equals(record.getCompanyId())) {
            throw new ServiceException("就餐记录不存在或无权访问");
        }
        return record;
    }

    private static void requireNormalRecord(CanteenMealRecord record) {
        if (!CanteenMealConstants.RECORD_STATUS_NORMAL.equals(record.getRecordStatus())) {
            throw new ServiceException("仅正常状态就餐记录允许维护菜品明细");
        }
    }

    private List<CanteenMealRecordLine> loadLines(Long recordId) {
        List<CanteenMealRecordLine> lines = lineMapper.selectList(
                Wrappers.<CanteenMealRecordLine>lambdaQuery()
                        .eq(CanteenMealRecordLine::getMealRecordId, recordId)
                        .orderByAsc(CanteenMealRecordLine::getLineNo)
                        .orderByAsc(CanteenMealRecordLine::getId));
        return lines == null ? new ArrayList<>() : new ArrayList<>(lines);
    }

    private LineFields normalizeLine(Long companyId, CanteenMealRecord record,
                                      CanteenMealRecordLineRequest request) {
        LineFields fields = new LineFields();
        fields.lineNo = request.getLineNo() == null ? null
                : CanteenMealSupport.requireLineNo(request.getLineNo(), "明细行号");
        CanteenMealSupport.checkOptionalId(request.getDishId(), "菜品ID");
        fields.dishId = request.getDishId();
        fields.quantity = CanteenMealSupport.requireQuantity(request.getQuantity(), "数量");
        BigDecimal unitPrice = CanteenMealSupport.optionalAmount(request.getUnitPrice(), "单价");
        fields.unitPrice = unitPrice == null ? ZERO_2 : unitPrice;
        fields.grossAmount = CanteenMealSupport.requireAmount(request.getGrossAmount(), "明细金额");
        BigDecimal subsidy = CanteenMealSupport.optionalAmount(request.getSubsidyAmount(),
                "明细补贴金额");
        fields.subsidyAmount = subsidy == null ? ZERO_2 : subsidy;
        if (fields.subsidyAmount.compareTo(fields.grossAmount) > 0) {
            throw new ServiceException("明细补贴金额不得超过明细金额");
        }
        BigDecimal payable = CanteenMealSupport.optionalAmount(request.getPayableAmount(),
                "明细应付金额");
        if (payable == null) {
            payable = fields.grossAmount.subtract(fields.subsidyAmount)
                    .setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
        }
        if (fields.grossAmount.compareTo(fields.subsidyAmount.add(payable)) != 0) {
            throw new ServiceException("明细原始金额必须等于补贴金额与应付金额之和");
        }
        fields.payableAmount = payable;
        if (StringUtils.hasText(request.getCurrencyCode())) {
            String currency = CanteenMealSupport.requireCurrency(request.getCurrencyCode());
            if (!currency.equals(record.getCurrencyCode())) {
                throw new ServiceException("明细币种必须与就餐记录一致");
            }
            fields.currencyCode = currency;
        } else {
            fields.currencyCode = record.getCurrencyCode();
        }
        String dishCode = ValueFormats.trimToNull(request.getDishCodeSnapshot(),
                CanteenMealConstants.CODE_MAX_LEN, "菜品编码快照");
        String dishName = ValueFormats.trimToNull(request.getDishNameSnapshot(),
                CanteenMealConstants.NAME_MAX_LEN, "菜品名称快照");
        if (fields.dishId != null) {
            CanteenDish dish = dishMapper.selectById(fields.dishId);
            if (dish == null || !companyId.equals(dish.getCompanyId())) {
                throw new ServiceException("菜品不存在或无权访问");
            }
            if (dishCode == null) {
                dishCode = dish.getDishCode();
            }
            if (dishName == null) {
                dishName = dish.getDishName();
            }
        }
        if (dishName == null) {
            throw new ServiceException("菜品名称快照不能为空");
        }
        fields.dishCodeSnapshot = dishCode;
        fields.dishNameSnapshot = dishName;
        return fields;
    }

    private static void applyFields(CanteenMealRecordLine line, LineFields fields) {
        line.setDishId(fields.dishId);
        line.setDishCodeSnapshot(fields.dishCodeSnapshot);
        line.setDishNameSnapshot(fields.dishNameSnapshot);
        line.setQuantity(fields.quantity);
        line.setUnitPrice(fields.unitPrice);
        line.setGrossAmount(fields.grossAmount);
        line.setSubsidyAmount(fields.subsidyAmount);
        line.setPayableAmount(fields.payableAmount);
        line.setCurrencyCode(fields.currencyCode);
    }

    private static String lineFingerprintParts(LineFields fields) {
        return RequestFingerprint.of(Arrays.asList(
                CanteenMealSupport.str(fields.dishId), fields.dishCodeSnapshot,
                fields.dishNameSnapshot, CanteenMealSupport.str(fields.quantity),
                CanteenMealSupport.str(fields.unitPrice), CanteenMealSupport.str(fields.grossAmount),
                CanteenMealSupport.str(fields.subsidyAmount),
                CanteenMealSupport.str(fields.payableAmount), fields.currencyCode));
    }

    private static void checkTotals(CanteenMealRecord record, List<CanteenMealRecordLine> lines) {
        BigDecimal gross = ZERO_2;
        BigDecimal subsidy = ZERO_2;
        BigDecimal payable = ZERO_2;
        for (CanteenMealRecordLine line : lines) {
            gross = gross.add(line.getGrossAmount() == null ? ZERO_2 : line.getGrossAmount());
            subsidy = subsidy.add(line.getSubsidyAmount() == null ? ZERO_2 : line.getSubsidyAmount());
            payable = payable.add(line.getPayableAmount() == null ? ZERO_2 : line.getPayableAmount());
        }
        BigDecimal recordGross = record.getGrossAmount() == null ? ZERO_2 : record.getGrossAmount();
        BigDecimal recordSubsidy = record.getSubsidyAmount() == null ? ZERO_2
                : record.getSubsidyAmount();
        BigDecimal recordPayable = record.getPayableAmount() == null ? ZERO_2
                : record.getPayableAmount();
        if (gross.compareTo(recordGross) != 0) {
            throw new ServiceException("明细原始金额合计必须等于就餐记录原始金额");
        }
        if (subsidy.compareTo(recordSubsidy) != 0) {
            throw new ServiceException("明细补贴金额合计必须等于就餐记录补贴金额");
        }
        if (payable.compareTo(recordPayable) != 0) {
            throw new ServiceException("明细应付金额合计必须等于就餐记录应付金额");
        }
    }

    private CanteenMealRecordLineVO toVO(CanteenMealRecordLine line) {
        CanteenMealRecordLineVO vo = new CanteenMealRecordLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setMealRecordId(ValueFormats.id(line.getMealRecordId()));
        vo.setLineNo(line.getLineNo() == null ? null : String.valueOf(line.getLineNo()));
        vo.setDishId(ValueFormats.id(line.getDishId()));
        vo.setDishCodeSnapshot(line.getDishCodeSnapshot());
        vo.setDishNameSnapshot(line.getDishNameSnapshot());
        vo.setQuantity(CanteenMealSupport.decimal(line.getQuantity()));
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setGrossAmount(ValueFormats.decimal(line.getGrossAmount()));
        vo.setSubsidyAmount(ValueFormats.decimal(line.getSubsidyAmount()));
        vo.setPayableAmount(ValueFormats.decimal(line.getPayableAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    private static final class LineFields {
        private Integer lineNo;
        private Long dishId;
        private String dishCodeSnapshot;
        private String dishNameSnapshot;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal grossAmount;
        private BigDecimal subsidyAmount;
        private BigDecimal payableAmount;
        private String currencyCode;
    }
}
