package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.dto.CanteenExpenseActionRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseUpsertRequest;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.canteen.finance.service.ICanteenExpenseService;
import com.bory.gad.canteen.finance.vo.CanteenExpenseVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 餐厅日常费用编排（gad_canteen_expense，批次7C）。
 *
 * <p>关键规则：
 * <ul>
 *   <li>费用编号由发号规则 GAD_CANTEEN_EXPENSE 生成（GAD-CEX + 6 位序列），拒绝手工指定；</li>
 *   <li>餐厅必须存在且同公司；费用类型限定 UTILITY/CLEANING/EQUIPMENT/SERVICE/OTHER；</li>
 *   <li>费用说明/发生日期/币种必填；数量与单价可为空但不得为负；费用金额必须大于 0（2 位小数）；</li>
 *   <li>仅 DRAFT 可编辑/确认（确认后金额不可变）；确认人不能与费用创建人相同；</li>
 *   <li>DRAFT/CONFIRMED 可作废→CANCELLED；已归集(SYNCED)/已冲销(REVERSED)须先冲销归集，不允许作废；</li>
 *   <li>gad10_collect_status 默认 PENDING，仅由归集交接动作驱动（PENDING/SYNCED/FAILED/REVERSED）；不做物理删除。</li>
 * </ul>
 */
@Service
public class CanteenExpenseServiceImpl implements ICanteenExpenseService {

    private static final String BIZ = CanteenFinanceConstants.BIZ_EXPENSE;

    private final CanteenExpenseTxService txService;

    private final CanteenExpenseMapper expenseMapper;

    private final CanteenMapper canteenMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenExpenseServiceImpl(CanteenExpenseTxService txService,
                                     CanteenExpenseMapper expenseMapper,
                                     CanteenMapper canteenMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.expenseMapper = expenseMapper;
        this.canteenMapper = canteenMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<CanteenExpenseVO> page(CanteenExpenseQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenFinanceSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenFinanceSupport.pageNum(query.getPageNum());
        long pageSize = CanteenFinanceSupport.pageSize(query.getPageSize());
        CanteenFinanceSupport.checkOptionalId(query.getCanteenId(), "餐厅ID");
        String expenseType = StringUtils.hasText(query.getExpenseType())
                ? CanteenFinanceSupport.normalizeOptionalOrNull(query.getExpenseType(),
                        CanteenFinanceConstants.EXPENSE_TYPES, "费用类型") : null;
        String status = StringUtils.hasText(query.getStatus())
                ? CanteenFinanceSupport.normalizeOptionalOrNull(query.getStatus(),
                        CanteenFinanceConstants.EXPENSE_STATUSES, "费用状态") : null;
        String collectStatus = StringUtils.hasText(query.getGad10CollectStatus())
                ? CanteenFinanceSupport.normalizeOptionalOrNull(query.getGad10CollectStatus(),
                        CanteenFinanceConstants.COLLECT_STATUSES, "归集状态") : null;
        CanteenFinanceSupport.assertDateRange(query.getExpenseDateFrom(), query.getExpenseDateTo(),
                "费用日期结束不能早于开始日期");
        Page<CanteenExpense> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenExpense>lambdaQuery()
                .eq(CanteenExpense::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenExpense::getCanteenId, query.getCanteenId())
                .eq(expenseType != null, CanteenExpense::getExpenseType, expenseType)
                .eq(status != null, CanteenExpense::getStatus, status)
                .eq(collectStatus != null, CanteenExpense::getGad10CollectStatus, collectStatus)
                .ge(query.getExpenseDateFrom() != null, CanteenExpense::getExpenseDate,
                        query.getExpenseDateFrom())
                .le(query.getExpenseDateTo() != null, CanteenExpense::getExpenseDate,
                        query.getExpenseDateTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenExpense::getExpenseNo, keyword)
                    .or().like(CanteenExpense::getExpenseDescription, keyword));
        }
        wrapper.orderByDesc(CanteenExpense::getCreatedAt).orderByDesc(CanteenExpense::getId);
        IPage<CanteenExpense> source = expenseMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenExpenseVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<CanteenExpense> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenExpenseVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        Long expenseId = ValueFormats.requireId(id, "费用ID");
        return toVO(requireAccessible(resolvedCompanyId, expenseId));
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT，归集状态 PENDING）

    @Override
    public String create(CanteenExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        CanteenFinanceSupport.rejectManualNumber(request.getExpenseNo(), "费用编号");
        Fields fields = normalizeFields(request);
        String reason = CanteenFinanceSupport.reasonOrDefault(
                firstNonBlank(request.getReason(), request.getChangeReason()),
                CanteenFinanceConstants.DEFAULT_EXPENSE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenFinanceConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCanteen(companyId, fields.canteenId);
        CanteenExpense expense = new CanteenExpense();
        expense.setCompanyId(companyId);
        applyFields(expense, fields);
        return String.valueOf(txService.create(expense, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT；expense_no 不可变，确认后金额不可变）

    @Override
    public void update(Long id, CanteenExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(id, "费用ID");
        CanteenFinanceSupport.rejectManualNumber(request.getExpenseNo(), "费用编号");
        Fields fields = normalizeFields(request);
        String reason = CanteenFinanceSupport.reasonOrDefault(
                firstNonBlank(request.getReason(), request.getChangeReason()),
                CanteenFinanceConstants.DEFAULT_EXPENSE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenFinanceConstants.ACTION_UPDATE, companyId, expenseId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpense current = requireAccessible(companyId, expenseId);
        if (!CanteenFinanceConstants.isExpenseEditable(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用可修改，当前状态：" + current.getStatus());
        }
        requireCanteen(companyId, fields.canteenId);
        CanteenExpense patch = CanteenFinanceSupport.copyExpense(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 确认（DRAFT→CONFIRMED，确认人≠创建人）

    @Override
    public void confirm(Long companyId, Long id, CanteenExpenseActionRequest request, String rawKey) {
        CanteenExpenseActionRequest req = request == null ? new CanteenExpenseActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenFinanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "费用ID");
        String reason = CanteenFinanceSupport.reasonOrDefault(
                firstNonBlank(req.getReason(), req.getChangeReason()),
                CanteenFinanceConstants.DEFAULT_EXPENSE_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, CanteenFinanceConstants.ACTION_CONFIRM,
                CanteenFinanceSupport.str(resolvedCompanyId), CanteenFinanceSupport.str(expenseId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpense current = requireAccessible(resolvedCompanyId, expenseId);
        if (!CanteenFinanceConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用可确认，当前状态：" + current.getStatus());
        }
        if (Objects.equals(operator.getOperatorId(), current.getCreatedBy())) {
            throw new ServiceException("确认人不能与费用创建人相同");
        }
        txService.confirm(current, operator.getOperatorId(), reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 作废（DRAFT/CONFIRMED→CANCELLED；已归集/已冲销不可作废）

    @Override
    public void cancel(Long companyId, Long id, CanteenExpenseActionRequest request, String rawKey) {
        CanteenExpenseActionRequest req = request == null ? new CanteenExpenseActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenFinanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "费用ID");
        String reason = CanteenFinanceSupport.requireText(
                firstNonBlank(req.getReason(), req.getChangeReason()), "作废原因",
                CanteenFinanceConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, CanteenFinanceConstants.ACTION_CANCEL,
                CanteenFinanceSupport.str(resolvedCompanyId), CanteenFinanceSupport.str(expenseId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpense current = requireAccessible(resolvedCompanyId, expenseId);
        String status = current.getStatus();
        if (CanteenFinanceConstants.STATUS_CANCELLED.equals(status)) {
            throw new ServiceException("费用已作废(CANCELLED)，不允许重复作废");
        }
        if (status == null || !CanteenFinanceConstants.CANCELLABLE_EXPENSE_STATUSES.contains(status)) {
            throw new ServiceException("当前费用状态不允许作废：" + status);
        }
        String collectStatus = current.getGad10CollectStatus();
        if (CanteenFinanceConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("费用已归集(GAD-10 SYNCED)，请先冲销归集后再作废");
        }
        if (CanteenFinanceConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("费用归集已冲销(GAD-10 REVERSED)，不允许作废");
        }
        if (collectStatus == null || !CanteenFinanceConstants.COLLECT_CANCELLABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("当前费用归集状态不允许作废：" + collectStatus);
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：校验与归一

    private Fields normalizeFields(CanteenExpenseUpsertRequest request) {
        Fields fields = new Fields();
        fields.canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        fields.expenseType = CanteenFinanceSupport.normalizeRequired(request.getExpenseType(),
                CanteenFinanceConstants.EXPENSE_TYPES, "费用类型");
        fields.expenseDate = request.getExpenseDate();
        if (fields.expenseDate == null) {
            throw new ServiceException("费用发生日期不能为空");
        }
        fields.expenseDescription = CanteenFinanceSupport.requireText(request.getExpenseDescription(),
                "费用说明", CanteenFinanceConstants.EXPENSE_DESCRIPTION_MAX_LEN);
        fields.supplierId = CanteenFinanceSupport.optionalId(request.getSupplierId(), "供应商ID");
        fields.quantity = CanteenFinanceSupport.optionalNotNegative(request.getQuantity(), "数量");
        fields.unitPrice = CanteenFinanceSupport.optionalNotNegative(request.getUnitPrice(), "单价");
        fields.expenseAmount = CanteenFinanceSupport.requireExpenseAmount(request.getExpenseAmount());
        fields.currencyCode = CanteenFinanceSupport.requireCurrency(request.getCurrencyCode());
        fields.remark = CanteenFinanceSupport.textOrNull(request.getRemark(),
                CanteenFinanceConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private void requireCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
    }

    private CanteenExpense requireAccessible(Long companyId, Long id) {
        CanteenExpense expense = expenseMapper.selectById(id);
        if (expense == null || !companyId.equals(expense.getCompanyId())) {
            throw new ServiceException("费用不存在或无权访问");
        }
        return expense;
    }

    private static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    private static void applyFields(CanteenExpense expense, Fields fields) {
        expense.setCanteenId(fields.canteenId);
        expense.setExpenseType(fields.expenseType);
        expense.setExpenseDate(fields.expenseDate);
        expense.setExpenseDescription(fields.expenseDescription);
        expense.setSupplierId(fields.supplierId);
        expense.setQuantity(fields.quantity);
        expense.setUnitPrice(fields.unitPrice);
        expense.setExpenseAmount(fields.expenseAmount);
        expense.setCurrencyCode(fields.currencyCode);
        expense.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long expenseId, Fields fields,
                                      String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(CanteenFinanceSupport.str(companyId));
        parts.add(CanteenFinanceSupport.str(expenseId));
        parts.add(CanteenFinanceSupport.str(fields.canteenId));
        parts.add(fields.expenseType);
        parts.add(CanteenFinanceSupport.date(fields.expenseDate));
        parts.add(fields.expenseDescription);
        parts.add(CanteenFinanceSupport.str(fields.supplierId));
        parts.add(CanteenFinanceSupport.decimal(fields.quantity));
        parts.add(CanteenFinanceSupport.decimal(fields.unitPrice));
        parts.add(CanteenFinanceSupport.decimal(fields.expenseAmount));
        parts.add(fields.currencyCode);
        parts.add(fields.remark);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private CanteenExpenseVO toVO(CanteenExpense entity) {
        CanteenExpenseVO vo = new CanteenExpenseVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setExpenseNo(entity.getExpenseNo());
        vo.setCanteenId(ValueFormats.id(entity.getCanteenId()));
        vo.setExpenseType(entity.getExpenseType());
        vo.setExpenseDate(CanteenFinanceSupport.date(entity.getExpenseDate()));
        vo.setExpenseDescription(entity.getExpenseDescription());
        vo.setSupplierId(ValueFormats.id(entity.getSupplierId()));
        vo.setQuantity(ValueFormats.decimal(entity.getQuantity()));
        vo.setUnitPrice(ValueFormats.decimal(entity.getUnitPrice()));
        vo.setExpenseAmount(ValueFormats.decimal(entity.getExpenseAmount()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setStatus(entity.getStatus());
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setGad10CollectStatus(entity.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(entity.getGad10ExpenseId()));
        vo.setGad10SyncedAt(ValueFormats.dateTime(entity.getGad10SyncedAt()));
        vo.setRemark(entity.getRemark());
        vo.setCreatedBy(ValueFormats.id(entity.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long canteenId;
        private String expenseType;
        private LocalDate expenseDate;
        private String expenseDescription;
        private Long supplierId;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal expenseAmount;
        private String currencyCode;
        private String remark;
    }
}
