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
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseAdjustment;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentQuery;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentUpsertRequest;
import com.bory.gad.expense.bill.mapper.ExpenseAdjustmentMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.IExpenseAdjustmentService;
import com.bory.gad.expense.bill.vo.ExpenseAdjustmentVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 行政费用调整冲销编排（gad_expense_adjustment）。
 *
 * <p>关键规则：
 * <ul>
 *   <li>调整单号由 BusinessNumberGenerator 按 GAD_EXPENSE_ADJUSTMENT 规则发号（GAD-EADJ + 6 位），拒绝手工指定；</li>
 *   <li>原费用单必须同公司且处于 CONFIRMED/POSTED/CLOSED，已交财务费用不得直接修改原金额；</li>
 *   <li>adjustment_type 限 REVERSAL/INCREASE/DECREASE/CORRECTION，前三者金额必须 &gt; 0，CORRECTION 允许 0；</li>
 *   <li>调整币种必须与原费用单币种一致；调整日期、原因必填；</li>
 *   <li>状态机：DRAFT→(confirm) CONFIRMED→(post) POSTED；DRAFT/CONFIRMED→(cancel) CANCELLED；仅 DRAFT 可编辑；</li>
 *   <li>确认人不得为创建人本人；终态不可流转；不物理删除。</li>
 * </ul>
 */
@Service
public class ExpenseAdjustmentServiceImpl implements IExpenseAdjustmentService {

    private static final String BIZ = ExpenseBillConstants.BIZ_ADJUSTMENT;

    private final ExpenseAdjustmentTxService txService;

    private final ExpenseAdjustmentMapper adjustmentMapper;

    private final ExpenseBillMapper billMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseAdjustmentServiceImpl(ExpenseAdjustmentTxService txService,
                                        ExpenseAdjustmentMapper adjustmentMapper,
                                        ExpenseBillMapper billMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.adjustmentMapper = adjustmentMapper;
        this.billMapper = billMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ExpenseAdjustmentVO> page(ExpenseAdjustmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBillSupport.requireCompany(query.getCompanyId());
        ExpenseBillSupport.checkOptionalId(query.getOriginalExpenseId(), "原费用单ID");
        String adjustmentType = StringUtils.hasText(query.getAdjustmentType())
                ? ExpenseBillSupport.normalizeOptionalOrNull(query.getAdjustmentType(),
                        ExpenseBillConstants.ADJUSTMENT_TYPES, "调整类型") : null;
        String adjustmentStatus = StringUtils.hasText(query.getAdjustmentStatus())
                ? ExpenseBillSupport.normalizeOptionalOrNull(query.getAdjustmentStatus(),
                        ExpenseBillConstants.ADJUSTMENT_STATUSES, "调整单状态") : null;
        long pageNum = ExpenseBillSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBillSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseAdjustment>lambdaQuery()
                .eq(ExpenseAdjustment::getCompanyId, companyId)
                .eq(query.getOriginalExpenseId() != null, ExpenseAdjustment::getOriginalExpenseId,
                        query.getOriginalExpenseId())
                .eq(adjustmentType != null, ExpenseAdjustment::getAdjustmentType, adjustmentType)
                .eq(adjustmentStatus != null, ExpenseAdjustment::getAdjustmentStatus, adjustmentStatus);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseAdjustment::getAdjustmentNo, keyword)
                    .or().like(ExpenseAdjustment::getAdjustmentReason, keyword));
        }
        wrapper.orderByDesc(ExpenseAdjustment::getCreatedAt).orderByDesc(ExpenseAdjustment::getId);
        Page<ExpenseAdjustment> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseAdjustment> source = adjustmentMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseAdjustmentVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseAdjustment> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseAdjustmentVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        Long adjustmentId = ValueFormats.requireId(id, "费用调整单ID");
        return toVO(requireAccessible(resolvedCompanyId, adjustmentId));
    }

    // ------------------------------------------------------------ 新建（仅 DRAFT）

    @Override
    public String create(ExpenseAdjustmentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        validateRequestedStatus(request.getAdjustmentStatus());
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_ADJ_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBillConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBill original = requireOriginal(companyId, fields.originalExpenseId);
        validateOriginalBill(original);
        validateCurrency(fields.currencyCode, original);
        ExpenseAdjustment adjustment = new ExpenseAdjustment();
        adjustment.setCompanyId(companyId);
        adjustment.setOriginalExpenseId(fields.originalExpenseId);
        adjustment.setAdjustmentType(fields.adjustmentType);
        adjustment.setAdjustmentReason(fields.adjustmentReason);
        adjustment.setAdjustmentAmount(fields.adjustmentAmount);
        adjustment.setCurrencyCode(fields.currencyCode);
        adjustment.setAdjustmentDate(fields.adjustmentDate);
        adjustment.setAdjustmentStatus(ExpenseBillConstants.ADJ_STATUS_DRAFT);
        return String.valueOf(txService.create(adjustment, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 修改（仅 DRAFT，原费用单与编号不可变）

    @Override
    public void update(Long id, ExpenseAdjustmentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long adjustmentId = ValueFormats.requireId(id, "费用调整单ID");
        Fields fields = normalizeFields(request);
        validateRequestedStatus(request.getAdjustmentStatus());
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_ADJ_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBillConstants.ACTION_UPDATE, companyId, adjustmentId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAdjustment current = requireAccessible(companyId, adjustmentId);
        if (!ExpenseBillConstants.isAdjustmentEditable(current.getAdjustmentStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用调整单允许修改，当前状态："
                    + current.getAdjustmentStatus());
        }
        if (!fields.originalExpenseId.equals(current.getOriginalExpenseId())) {
            throw new ServiceException("费用调整单原费用单不允许修改");
        }
        ExpenseBill original = requireOriginal(companyId, current.getOriginalExpenseId());
        validateOriginalBill(original);
        validateCurrency(fields.currencyCode, original);
        ExpenseAdjustment patch = copy(current);
        patch.setAdjustmentType(fields.adjustmentType);
        patch.setAdjustmentReason(fields.adjustmentReason);
        patch.setAdjustmentAmount(fields.adjustmentAmount);
        patch.setCurrencyCode(fields.currencyCode);
        patch.setAdjustmentDate(fields.adjustmentDate);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void confirm(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey) {
        ExpenseAdjustmentActionRequest req = request == null
                ? new ExpenseAdjustmentActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long adjustmentId = ValueFormats.requireId(id, "费用调整单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_ADJ_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_CONFIRM,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(adjustmentId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAdjustment current = requireAccessible(resolvedCompanyId, adjustmentId);
        if (!ExpenseBillConstants.canAdjustmentTransit(current.getAdjustmentStatus(),
                ExpenseBillConstants.ADJ_STATUS_CONFIRMED)) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用调整单允许确认，当前状态："
                    + current.getAdjustmentStatus());
        }
        if (Objects.equals(operator.getOperatorId(), current.getCreatedBy())) {
            throw new ServiceException("复核确认人不得为调整单创建人本人");
        }
        txService.confirm(current, reason, operator, key, fingerprint);
    }

    @Override
    public void post(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey) {
        ExpenseAdjustmentActionRequest req = request == null
                ? new ExpenseAdjustmentActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long adjustmentId = ValueFormats.requireId(id, "费用调整单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_ADJ_POST_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_POST,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(adjustmentId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAdjustment current = requireAccessible(resolvedCompanyId, adjustmentId);
        if (!ExpenseBillConstants.canAdjustmentTransit(current.getAdjustmentStatus(),
                ExpenseBillConstants.ADJ_STATUS_POSTED)) {
            throw new ServiceException("仅已确认(CONFIRMED)状态的费用调整单允许过账，当前状态："
                    + current.getAdjustmentStatus());
        }
        txService.post(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey) {
        ExpenseAdjustmentActionRequest req = request == null
                ? new ExpenseAdjustmentActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long adjustmentId = ValueFormats.requireId(id, "费用调整单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_ADJ_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_CANCEL,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(adjustmentId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAdjustment current = requireAccessible(resolvedCompanyId, adjustmentId);
        if (!ExpenseBillConstants.canAdjustmentTransit(current.getAdjustmentStatus(),
                ExpenseBillConstants.ADJ_STATUS_CANCELLED)) {
            throw new ServiceException("费用调整单当前状态不允许取消：" + current.getAdjustmentStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseAdjustment requireAccessible(Long companyId, Long adjustmentId) {
        ExpenseAdjustment adjustment = adjustmentMapper.selectById(adjustmentId);
        if (adjustment == null || !companyId.equals(adjustment.getCompanyId())) {
            throw new ServiceException("费用调整单不存在或无权访问");
        }
        return adjustment;
    }

    private ExpenseBill requireOriginal(Long companyId, Long expenseId) {
        ExpenseBill bill = billMapper.selectById(expenseId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("原费用单不存在或无权访问");
        }
        return bill;
    }

    private static void validateOriginalBill(ExpenseBill original) {
        if (!ExpenseBillConstants.isAdjustableBillStatus(original.getExpenseStatus())) {
            throw new ServiceException("仅已确认/已过账/已关闭的费用单允许登记调整或冲销，当前状态："
                    + original.getExpenseStatus());
        }
    }

    private static void validateCurrency(String adjustmentCurrency, ExpenseBill original) {
        String billCurrency = ExpenseBillSupport.upperOrNull(original.getCurrencyCode());
        if (!adjustmentCurrency.equals(billCurrency)) {
            throw new ServiceException("调整币种必须与原费用单币种一致");
        }
    }

    private static void validateRequestedStatus(String rawStatus) {
        if (!StringUtils.hasText(rawStatus)) {
            return;
        }
        String normalized = ExpenseBillSupport.normalizeOptionalOrNull(rawStatus,
                ExpenseBillConstants.ADJUSTMENT_STATUSES, "调整单状态");
        if (!ExpenseBillConstants.ADJ_STATUS_DRAFT.equals(normalized)) {
            throw new ServiceException("费用调整单状态请通过确认/过账/取消接口维护");
        }
    }

    private static Fields normalizeFields(ExpenseAdjustmentUpsertRequest request) {
        if (ExpenseBillSupport.trimToNull(request.getAdjustmentNo()) != null) {
            throw new ServiceException("调整单号由系统生成，不允许手工指定");
        }
        Fields fields = new Fields();
        fields.originalExpenseId = ValueFormats.requireId(request.getOriginalExpenseId(), "原费用单ID");
        fields.adjustmentType = ExpenseBillSupport.normalizeRequired(request.getAdjustmentType(),
                ExpenseBillConstants.ADJUSTMENT_TYPES, "调整类型");
        if (request.getAdjustmentAmount() == null) {
            throw new ServiceException("调整金额不能为空");
        }
        if (ExpenseBillConstants.ADJ_TYPE_CORRECTION.equals(fields.adjustmentType)) {
            fields.adjustmentAmount = ExpenseBillSupport.requireNonNegativeAmount(
                    request.getAdjustmentAmount(), "调整金额");
        } else {
            fields.adjustmentAmount = ExpenseBillSupport.requirePositiveAmount(
                    request.getAdjustmentAmount(), "调整金额");
        }
        fields.currencyCode = ExpenseBillSupport.requireCurrency(request.getCurrencyCode(), "调整币种");
        if (request.getAdjustmentDate() == null) {
            throw new ServiceException("调整日期不能为空");
        }
        fields.adjustmentDate = request.getAdjustmentDate();
        fields.adjustmentReason = ExpenseBillSupport.requireText(request.getAdjustmentReason(),
                "调整原因", ExpenseBillConstants.ADJUSTMENT_REASON_MAX_LEN);
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long adjustmentId, Fields fields,
                                      String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(ExpenseBillSupport.str(companyId));
        parts.add(ExpenseBillSupport.str(adjustmentId));
        parts.add(ExpenseBillSupport.str(fields.originalExpenseId));
        parts.add(fields.adjustmentType);
        parts.add(ExpenseBillSupport.decimal(fields.adjustmentAmount));
        parts.add(fields.currencyCode);
        parts.add(ExpenseBillSupport.date(fields.adjustmentDate));
        parts.add(fields.adjustmentReason);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static ExpenseAdjustment copy(ExpenseAdjustment source) {
        ExpenseAdjustment copy = new ExpenseAdjustment();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setAdjustmentNo(source.getAdjustmentNo());
        copy.setOriginalExpenseId(source.getOriginalExpenseId());
        copy.setAdjustmentType(source.getAdjustmentType());
        copy.setAdjustmentReason(source.getAdjustmentReason());
        copy.setAdjustmentAmount(source.getAdjustmentAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setAdjustmentDate(source.getAdjustmentDate());
        copy.setAdjustmentStatus(source.getAdjustmentStatus());
        copy.setReviewedBy(source.getReviewedBy());
        copy.setReviewedAt(source.getReviewedAt());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    private ExpenseAdjustmentVO toVO(ExpenseAdjustment adjustment) {
        ExpenseAdjustmentVO vo = new ExpenseAdjustmentVO();
        vo.setId(ValueFormats.id(adjustment.getId()));
        vo.setCompanyId(ValueFormats.id(adjustment.getCompanyId()));
        vo.setAdjustmentNo(adjustment.getAdjustmentNo());
        vo.setOriginalExpenseId(ValueFormats.id(adjustment.getOriginalExpenseId()));
        vo.setAdjustmentType(adjustment.getAdjustmentType());
        vo.setAdjustmentReason(adjustment.getAdjustmentReason());
        vo.setAdjustmentAmount(ExpenseBillSupport.decimal(adjustment.getAdjustmentAmount()));
        vo.setCurrencyCode(adjustment.getCurrencyCode());
        vo.setAdjustmentDate(ExpenseBillSupport.date(adjustment.getAdjustmentDate()));
        vo.setAdjustmentStatus(adjustment.getAdjustmentStatus());
        vo.setReviewedBy(ValueFormats.id(adjustment.getReviewedBy()));
        vo.setReviewedAt(ExpenseBillSupport.dateTime(adjustment.getReviewedAt()));
        vo.setCreatedBy(ValueFormats.id(adjustment.getCreatedBy()));
        vo.setCreatedAt(ExpenseBillSupport.dateTime(adjustment.getCreatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long originalExpenseId;
        private String adjustmentType;
        private String adjustmentReason;
        private BigDecimal adjustmentAmount;
        private String currencyCode;
        private LocalDate adjustmentDate;
    }
}
