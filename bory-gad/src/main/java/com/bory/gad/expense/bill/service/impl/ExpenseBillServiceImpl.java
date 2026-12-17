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
import com.bory.gad.expense.bill.dto.ExpenseBillActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillSourceQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillUpsertRequest;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.IExpenseBillService;
import com.bory.gad.expense.bill.vo.ExpenseBillSourceCheckVO;
import com.bory.gad.expense.bill.vo.ExpenseBillVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 行政费用单编排（gad_expense）。
 *
 * <p>关键规则：
 * <ul>
 *   <li>费用单号必须由 BusinessNumberGenerator 按 GAD_EXPENSE 规则发号，拒绝手工编号；</li>
 *   <li>来源幂等：同公司 + source_domain + source_business_type + source_business_id + source_line_id（空值/NULL 安全）
 *       重复登记拒绝；提供 source_event_id 时同公司 + source_event_id 重复登记拒绝；</li>
 *   <li>金额：net/tax/gross 非负且 gross = net + tax；币种 3 位大写字母；本位币金额如填非负；</li>
 *   <li>状态机：DRAFT→SUBMITTED→CONFIRMED/REJECTED/DRAFT；DRAFT/SUBMITTED/REJECTED→CANCELLED；
 *       CONFIRMED→POSTED→CLOSED；审核/确认人不得为创建人本人；驳回/退回必须填写审核意见；</li>
 *   <li>仅 DRAFT 可编辑且 expense_no/company_id 不可变；已提交后金额不可直接修改，调整冲销走 adjustment。</li>
 * </ul>
 */
@Service
public class ExpenseBillServiceImpl implements IExpenseBillService {

    private static final String BIZ = ExpenseBillConstants.BIZ_BILL;

    private static final BigDecimal ZERO = ExpenseBillSupport.ZERO;

    private final ExpenseBillTxService txService;

    private final ExpenseBillMapper billMapper;

    private final ExpenseBillLineMapper lineMapper;

    private final ExpenseCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBillServiceImpl(ExpenseBillTxService txService,
                                  ExpenseBillMapper billMapper,
                                  ExpenseBillLineMapper lineMapper,
                                  ExpenseCategoryMapper categoryMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.billMapper = billMapper;
        this.lineMapper = lineMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ExpenseBillVO> page(ExpenseBillQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBillSupport.requireCompany(query.getCompanyId());
        ExpenseBillSupport.checkOptionalId(query.getExpenseCategoryId(), "费用分类ID");
        ExpenseBillSupport.checkOptionalId(query.getSourceBusinessId(), "来源业务ID");
        ExpenseBillSupport.checkOptionalId(query.getDepartmentId(), "部门ID");
        if (query.getExpenseDateFrom() != null && query.getExpenseDateTo() != null
                && query.getExpenseDateFrom().isAfter(query.getExpenseDateTo())) {
            throw new ServiceException("费用日期起止范围不正确");
        }
        String expenseType = StringUtils.hasText(query.getExpenseType())
                ? ExpenseBillSupport.normalizeOptionalOrNull(query.getExpenseType(),
                        ExpenseBillConstants.EXPENSE_TYPES, "费用类型") : null;
        String expenseStatus = StringUtils.hasText(query.getExpenseStatus())
                ? ExpenseBillSupport.normalizeOptionalOrNull(query.getExpenseStatus(),
                        ExpenseBillConstants.BILL_STATUSES, "费用单状态") : null;
        String financeStatus = StringUtils.hasText(query.getFinanceStatus())
                ? ExpenseBillSupport.normalizeOptionalOrNull(query.getFinanceStatus(),
                        ExpenseBillConstants.FINANCE_STATUSES, "财务状态") : null;
        String sourceDomain = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.textOrNull(query.getSourceDomain(),
                        ExpenseBillConstants.SOURCE_DOMAIN_MAX_LEN, "来源域"));
        String sourceBusinessType = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.textOrNull(query.getSourceBusinessType(),
                        ExpenseBillConstants.SOURCE_TYPE_MAX_LEN, "来源业务类型"));
        String sourceEventId = ExpenseBillSupport.textOrNull(query.getSourceEventId(),
                ExpenseBillConstants.SOURCE_EVENT_MAX_LEN, "来源事件ID");
        long pageNum = ExpenseBillSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBillSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseBill>lambdaQuery()
                .eq(ExpenseBill::getCompanyId, companyId)
                .eq(expenseType != null, ExpenseBill::getExpenseType, expenseType)
                .eq(expenseStatus != null, ExpenseBill::getExpenseStatus, expenseStatus)
                .eq(financeStatus != null, ExpenseBill::getFinanceStatus, financeStatus)
                .eq(query.getExpenseCategoryId() != null, ExpenseBill::getExpenseCategoryId,
                        query.getExpenseCategoryId())
                .eq(sourceDomain != null, ExpenseBill::getSourceDomain, sourceDomain)
                .eq(sourceBusinessType != null, ExpenseBill::getSourceBusinessType, sourceBusinessType)
                .eq(query.getSourceBusinessId() != null, ExpenseBill::getSourceBusinessId,
                        query.getSourceBusinessId())
                .eq(sourceEventId != null, ExpenseBill::getSourceEventId, sourceEventId)
                .eq(query.getDepartmentId() != null, ExpenseBill::getDepartmentId, query.getDepartmentId())
                .ge(query.getExpenseDateFrom() != null, ExpenseBill::getExpenseDate,
                        query.getExpenseDateFrom())
                .le(query.getExpenseDateTo() != null, ExpenseBill::getExpenseDate,
                        query.getExpenseDateTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseBill::getExpenseNo, keyword)
                    .or().like(ExpenseBill::getExpenseTitle, keyword));
        }
        wrapper.orderByDesc(ExpenseBill::getCreatedAt).orderByDesc(ExpenseBill::getId);
        Page<ExpenseBill> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBill> source = billMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBillVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<ExpenseBill> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBillVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        return toVO(requireAccessible(resolvedCompanyId, billId));
    }

    // ------------------------------------------------------------ 来源幂等能力（供 8B/8C 及外部模块调用）

    @Override
    public ExpenseBillSourceCheckVO checkSource(ExpenseBillSourceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBillSupport.requireCompany(query.getCompanyId());
        String sourceDomain = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.textOrNull(query.getSourceDomain(),
                        ExpenseBillConstants.SOURCE_DOMAIN_MAX_LEN, "来源域"));
        String sourceBusinessType = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.textOrNull(query.getSourceBusinessType(),
                        ExpenseBillConstants.SOURCE_TYPE_MAX_LEN, "来源业务类型"));
        Long sourceBusinessId = ExpenseBillSupport.optionalId(query.getSourceBusinessId(), "来源业务ID");
        Long sourceLineId = ExpenseBillSupport.optionalId(query.getSourceLineId(), "来源明细ID");
        String sourceEventId = ExpenseBillSupport.textOrNull(query.getSourceEventId(),
                ExpenseBillConstants.SOURCE_EVENT_MAX_LEN, "来源事件ID");
        boolean hasSourceKey = sourceDomain != null && sourceBusinessType != null;
        if (!hasSourceKey && sourceEventId == null) {
            throw new ServiceException("来源校验条件不完整，需提供来源域与来源业务类型或来源事件ID");
        }
        boolean sourceKeyDuplicate = hasSourceKey
                && countBySourceKey(companyId, sourceDomain, sourceBusinessType, sourceBusinessId,
                sourceLineId, null) > 0L;
        boolean sourceEventDuplicate = sourceEventId != null
                && countBySourceEvent(companyId, sourceEventId, null) > 0L;
        ExpenseBillSourceCheckVO vo = new ExpenseBillSourceCheckVO();
        vo.setCompanyId(ValueFormats.id(companyId));
        vo.setSourceDomain(sourceDomain);
        vo.setSourceBusinessType(sourceBusinessType);
        vo.setSourceBusinessId(ValueFormats.id(sourceBusinessId));
        vo.setSourceLineId(ValueFormats.id(sourceLineId));
        vo.setSourceEventId(sourceEventId);
        vo.setSourceKeyDuplicate(sourceKeyDuplicate);
        vo.setSourceEventDuplicate(sourceEventDuplicate);
        vo.setDuplicate(sourceKeyDuplicate || sourceEventDuplicate);
        return vo;
    }

    @Override
    public Long findExpenseIdBySource(Long companyId, String sourceDomain, String sourceBusinessType,
                                      Long sourceBusinessId, Long sourceLineId) {
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        String domain = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.requireText(sourceDomain, "来源域",
                        ExpenseBillConstants.SOURCE_DOMAIN_MAX_LEN));
        String businessType = ExpenseBillSupport.upperOrNull(
                ExpenseBillSupport.requireText(sourceBusinessType, "来源业务类型",
                        ExpenseBillConstants.SOURCE_TYPE_MAX_LEN));
        Long businessId = ExpenseBillSupport.optionalId(sourceBusinessId, "来源业务ID");
        Long lineId = ExpenseBillSupport.optionalId(sourceLineId, "来源明细ID");
        var wrapper = Wrappers.<ExpenseBill>lambdaQuery()
                .eq(ExpenseBill::getCompanyId, resolvedCompanyId)
                .eq(ExpenseBill::getSourceDomain, domain)
                .eq(ExpenseBill::getSourceBusinessType, businessType);
        if (businessId == null) {
            wrapper.isNull(ExpenseBill::getSourceBusinessId);
        } else {
            wrapper.eq(ExpenseBill::getSourceBusinessId, businessId);
        }
        if (lineId == null) {
            wrapper.isNull(ExpenseBill::getSourceLineId);
        } else {
            wrapper.eq(ExpenseBill::getSourceLineId, lineId);
        }
        wrapper.orderByAsc(ExpenseBill::getId);
        return firstId(billMapper.selectList(wrapper));
    }

    @Override
    public Long findExpenseIdBySourceEvent(Long companyId, String sourceEventId) {
        Long resolvedCompanyId = ExpenseBillSupport.requireCompany(companyId);
        String eventId = ExpenseBillSupport.requireText(sourceEventId, "来源事件ID",
                ExpenseBillConstants.SOURCE_EVENT_MAX_LEN);
        var wrapper = Wrappers.<ExpenseBill>lambdaQuery()
                .eq(ExpenseBill::getCompanyId, resolvedCompanyId)
                .eq(ExpenseBill::getSourceEventId, eventId)
                .orderByAsc(ExpenseBill::getId);
        return firstId(billMapper.selectList(wrapper));
    }

    // ------------------------------------------------------------ 新建（直接/来源归集，均带幂等守卫）

    @Override
    public String create(ExpenseBillUpsertRequest request, String rawKey) {
        return doCreate(request, rawKey, false);
    }

    @Override
    public String createFromSource(ExpenseBillUpsertRequest request, String rawKey) {
        return doCreate(request, rawKey, true);
    }

    private String doCreate(ExpenseBillUpsertRequest request, String rawKey, boolean fromSource) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fromSource && fields.sourceBusinessId == null) {
            throw new ServiceException("来源归集创建必须提供来源业务ID");
        }
        String actionCode = fromSource
                ? ExpenseBillConstants.ACTION_CREATE_SOURCE : ExpenseBillConstants.ACTION_CREATE;
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(), fromSource
                ? ExpenseBillConstants.DEFAULT_BILL_SOURCE_CREATE_REASON
                : ExpenseBillConstants.DEFAULT_BILL_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(actionCode, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseCategory category = requireCategory(companyId, fields.expenseCategoryId, false);
        assertSourceUnique(companyId, fields.sourceDomain, fields.sourceBusinessType,
                fields.sourceBusinessId, fields.sourceLineId, fields.sourceEventId, null);
        ExpenseBill bill = new ExpenseBill();
        applyFields(bill, companyId, fields);
        bill.setExpenseCategorySnapshot(category.getCategoryName());
        bill.setExpenseStatus(ExpenseBillConstants.BILL_STATUS_DRAFT);
        bill.setFinanceStatus(ExpenseBillConstants.FINANCE_NOT_SENT);
        bill.setVersion(0);
        return String.valueOf(txService.create(bill, actionCode, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 修改（仅 DRAFT，expense_no/company 不可变）

    @Override
    public void update(Long id, ExpenseBillUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBillSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBillSupport.reasonOrDefault(request.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBillConstants.ACTION_UPDATE, companyId, billId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(companyId, billId);
        if (!ExpenseBillConstants.isBillEditable(current.getExpenseStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用单允许修改，当前状态：" + current.getExpenseStatus());
        }
        boolean sameCategory = fields.expenseCategoryId.equals(current.getExpenseCategoryId());
        ExpenseCategory category = requireCategory(companyId, fields.expenseCategoryId, sameCategory);
        assertSourceUnique(companyId, fields.sourceDomain, fields.sourceBusinessType,
                fields.sourceBusinessId, fields.sourceLineId, fields.sourceEventId, billId);
        List<ExpenseBillLine> lines = loadLines(billId);
        if (!lines.isEmpty()) {
            assertLineTotalsMatch(lines, fields.netAmount, fields.taxAmount, fields.grossAmount,
                    "费用单金额与明细合计不一致，请先调整明细金额");
        }
        ExpenseBill patch = copy(current);
        applyFields(patch, companyId, fields);
        patch.setExpenseCategorySnapshot(category.getCategoryName());
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void submit(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_SUBMIT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_SUBMIT,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_SUBMITTED)) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用单允许提交，当前状态：" + current.getExpenseStatus());
        }
        List<ExpenseBillLine> lines = loadLines(billId);
        assertLineTotalsMatch(lines, zeroIfNull(current.getNetAmount()),
                zeroIfNull(current.getTaxAmount()), zeroIfNull(current.getGrossAmount()),
                "费用单金额与明细合计不一致，不允许提交");
        txService.submit(current, reason, operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String reviewComment = ExpenseBillSupport.textOrNull(req.getReviewComment(),
                ExpenseBillConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_APPROVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExpenseBillConstants.ACTION_APPROVE,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId),
                ExpenseBillSupport.str(reviewComment), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_CONFIRMED)) {
            throw new ServiceException("仅已提交(SUBMITTED)状态的费用单允许审核确认，当前状态："
                    + current.getExpenseStatus());
        }
        assertNotCreator(operator, current, "审核确认人不得为费用单创建人本人");
        txService.approve(current, reviewComment, reason, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String commentRaw = ExpenseBillSupport.firstNonBlank(req.getReviewComment(), req.getReason());
        if (commentRaw == null) {
            throw new ServiceException("驳回必须填写审核意见");
        }
        String reviewComment = ExpenseBillSupport.textOrNull(commentRaw,
                ExpenseBillConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_REJECT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExpenseBillConstants.ACTION_REJECT,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId),
                ExpenseBillSupport.str(reviewComment), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_REJECTED)) {
            throw new ServiceException("仅已提交(SUBMITTED)状态的费用单允许驳回，当前状态："
                    + current.getExpenseStatus());
        }
        assertNotCreator(operator, current, "驳回人不得为费用单创建人本人");
        txService.reject(current, reviewComment, reason, operator, key, fingerprint);
    }

    @Override
    public void returnForRevision(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String commentRaw = ExpenseBillSupport.firstNonBlank(req.getReviewComment(), req.getReason());
        if (commentRaw == null) {
            throw new ServiceException("退回必须填写审核意见");
        }
        String reviewComment = ExpenseBillSupport.textOrNull(commentRaw,
                ExpenseBillConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_RETURN_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExpenseBillConstants.ACTION_RETURN,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId),
                ExpenseBillSupport.str(reviewComment), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_DRAFT)) {
            throw new ServiceException("仅已提交(SUBMITTED)状态的费用单允许退回修改，当前状态："
                    + current.getExpenseStatus());
        }
        assertNotCreator(operator, current, "退回人不得为费用单创建人本人");
        txService.returnToDraft(current, reviewComment, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_CANCEL,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_CANCELLED)) {
            throw new ServiceException("费用单当前状态不允许作废：" + current.getExpenseStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void post(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String financeStatus = StringUtils.hasText(req.getFinanceStatus())
                ? ExpenseBillSupport.normalizeOptionalOrNull(req.getFinanceStatus(),
                        ExpenseBillConstants.FINANCE_STATUSES, "财务状态") : null;
        String financeDocumentNo = ExpenseBillSupport.textOrNull(req.getFinanceDocumentNo(),
                ExpenseBillConstants.FINANCE_DOC_NO_MAX_LEN, "财务凭证号");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_POST_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExpenseBillConstants.ACTION_POST,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId),
                ExpenseBillSupport.str(financeStatus), ExpenseBillSupport.str(financeDocumentNo), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_POSTED)) {
            throw new ServiceException("仅已确认(CONFIRMED)状态的费用单允许过账，当前状态："
                    + current.getExpenseStatus());
        }
        String targetFinanceStatus = financeStatus != null ? financeStatus
                : (current.getFinanceStatus() == null
                ? ExpenseBillConstants.FINANCE_NOT_SENT : current.getFinanceStatus());
        String targetDocumentNo = financeDocumentNo != null ? financeDocumentNo
                : current.getFinanceDocumentNo();
        txService.post(current, targetFinanceStatus, targetDocumentNo, reason, operator, key, fingerprint);
    }

    @Override
    public void close(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey) {
        ExpenseBillActionRequest req = request == null ? new ExpenseBillActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBillSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long billId = ValueFormats.requireId(id, "费用单ID");
        String reason = ExpenseBillSupport.reasonOrDefault(req.getReason(),
                ExpenseBillConstants.DEFAULT_BILL_CLOSE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ, ExpenseBillConstants.ACTION_CLOSE,
                ExpenseBillSupport.str(resolvedCompanyId), ExpenseBillSupport.str(billId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBill current = requireAccessible(resolvedCompanyId, billId);
        if (!ExpenseBillConstants.canBillTransit(current.getExpenseStatus(),
                ExpenseBillConstants.BILL_STATUS_CLOSED)) {
            throw new ServiceException("仅已过账(POSTED)状态的费用单允许关闭，当前状态："
                    + current.getExpenseStatus());
        }
        txService.close(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseBill requireAccessible(Long companyId, Long billId) {
        ExpenseBill bill = billMapper.selectById(billId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用单不存在或无权访问");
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

    private void assertNotCreator(OperatorContext operator, ExpenseBill bill, String message) {
        if (Objects.equals(operator.getOperatorId(), bill.getCreatedBy())) {
            throw new ServiceException(message);
        }
    }

    private void assertSourceUnique(Long companyId, String sourceDomain, String sourceBusinessType,
                                    Long sourceBusinessId, Long sourceLineId, String sourceEventId,
                                    Long excludeId) {
        if (countBySourceKey(companyId, sourceDomain, sourceBusinessType, sourceBusinessId, sourceLineId,
                excludeId) > 0L) {
            throw new ServiceException("来源业务已登记费用单，禁止重复登记");
        }
        if (sourceEventId != null && countBySourceEvent(companyId, sourceEventId, excludeId) > 0L) {
            throw new ServiceException("来源事件已登记费用单，禁止重复登记");
        }
    }

    private long countBySourceKey(Long companyId, String sourceDomain, String sourceBusinessType,
                                  Long sourceBusinessId, Long sourceLineId, Long excludeId) {
        var wrapper = Wrappers.<ExpenseBill>lambdaQuery()
                .eq(ExpenseBill::getCompanyId, companyId)
                .eq(ExpenseBill::getSourceDomain, sourceDomain)
                .eq(ExpenseBill::getSourceBusinessType, sourceBusinessType);
        if (sourceBusinessId == null) {
            wrapper.isNull(ExpenseBill::getSourceBusinessId);
        } else {
            wrapper.eq(ExpenseBill::getSourceBusinessId, sourceBusinessId);
        }
        if (sourceLineId == null) {
            wrapper.isNull(ExpenseBill::getSourceLineId);
        } else {
            wrapper.eq(ExpenseBill::getSourceLineId, sourceLineId);
        }
        if (excludeId != null) {
            wrapper.ne(ExpenseBill::getId, excludeId);
        }
        Long count = billMapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    private long countBySourceEvent(Long companyId, String sourceEventId, Long excludeId) {
        var wrapper = Wrappers.<ExpenseBill>lambdaQuery()
                .eq(ExpenseBill::getCompanyId, companyId)
                .eq(ExpenseBill::getSourceEventId, sourceEventId);
        if (excludeId != null) {
            wrapper.ne(ExpenseBill::getId, excludeId);
        }
        Long count = billMapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    private List<ExpenseBillLine> loadLines(Long billId) {
        List<ExpenseBillLine> lines = lineMapper.selectList(Wrappers.<ExpenseBillLine>lambdaQuery()
                .eq(ExpenseBillLine::getExpenseId, billId));
        return lines == null ? List.of() : lines;
    }

    private static void assertLineTotalsMatch(List<ExpenseBillLine> lines, BigDecimal net,
                                              BigDecimal tax, BigDecimal gross, String message) {
        BigDecimal sumNet = ZERO;
        BigDecimal sumTax = ZERO;
        BigDecimal sumGross = ZERO;
        for (ExpenseBillLine line : lines) {
            if (line.getNetAmount() != null) {
                sumNet = sumNet.add(line.getNetAmount());
            }
            if (line.getTaxAmount() != null) {
                sumTax = sumTax.add(line.getTaxAmount());
            }
            if (line.getGrossAmount() != null) {
                sumGross = sumGross.add(line.getGrossAmount());
            }
        }
        if (sumNet.compareTo(zeroIfNull(net)) != 0 || sumTax.compareTo(zeroIfNull(tax)) != 0
                || sumGross.compareTo(zeroIfNull(gross)) != 0) {
            throw new ServiceException(message);
        }
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    private static Long firstId(List<ExpenseBill> bills) {
        if (bills == null || bills.isEmpty()) {
            return null;
        }
        return bills.get(0).getId();
    }

    private static Fields normalizeFields(ExpenseBillUpsertRequest request) {
        if (ExpenseBillSupport.trimToNull(request.getExpenseNo()) != null) {
            throw new ServiceException("费用单号由系统生成，不允许手工指定");
        }
        Fields fields = new Fields();
        fields.expenseTitle = ExpenseBillSupport.requireText(request.getExpenseTitle(), "费用标题",
                ExpenseBillConstants.TITLE_MAX_LEN);
        fields.expenseType = ExpenseBillSupport.normalizeRequired(request.getExpenseType(),
                ExpenseBillConstants.EXPENSE_TYPES, "费用类型");
        fields.sourceDomain = ExpenseBillSupport.upperOrNull(ExpenseBillSupport.requireText(
                request.getSourceDomain(), "来源域", ExpenseBillConstants.SOURCE_DOMAIN_MAX_LEN));
        fields.sourceBusinessType = ExpenseBillSupport.upperOrNull(ExpenseBillSupport.requireText(
                request.getSourceBusinessType(), "来源业务类型", ExpenseBillConstants.SOURCE_TYPE_MAX_LEN));
        fields.sourceBusinessId = ExpenseBillSupport.optionalId(request.getSourceBusinessId(), "来源业务ID");
        fields.sourceBusinessNo = ExpenseBillSupport.textOrNull(request.getSourceBusinessNo(),
                ExpenseBillConstants.SOURCE_NO_MAX_LEN, "来源业务单号");
        fields.sourceLineId = ExpenseBillSupport.optionalId(request.getSourceLineId(), "来源明细ID");
        fields.sourceEventId = ExpenseBillSupport.textOrNull(request.getSourceEventId(),
                ExpenseBillConstants.SOURCE_EVENT_MAX_LEN, "来源事件ID");
        fields.expenseCategoryId = ValueFormats.requireId(request.getExpenseCategoryId(), "费用分类ID");
        if (request.getExpenseDate() == null) {
            throw new ServiceException("费用日期不能为空");
        }
        fields.expenseDate = request.getExpenseDate();
        fields.accountingDate = request.getAccountingDate();
        fields.siteId = ExpenseBillSupport.optionalId(request.getSiteId(), "站点ID");
        fields.departmentId = ExpenseBillSupport.optionalId(request.getDepartmentId(), "部门ID");
        fields.departmentName = ExpenseBillSupport.textOrNull(request.getDepartmentName(),
                ExpenseBillConstants.NAME_MAX_LEN, "部门名称");
        fields.responsibleEmployeeId = ExpenseBillSupport.optionalId(request.getResponsibleEmployeeId(),
                "责任人ID");
        fields.responsibleName = ExpenseBillSupport.textOrNull(request.getResponsibleName(),
                ExpenseBillConstants.NAME_MAX_LEN, "责任人名称");
        fields.supplierId = ExpenseBillSupport.optionalId(request.getSupplierId(), "供应商ID");
        fields.supplierName = ExpenseBillSupport.textOrNull(request.getSupplierName(),
                ExpenseBillConstants.SUPPLIER_NAME_MAX_LEN, "供应商名称");
        fields.invoiceNo = ExpenseBillSupport.textOrNull(request.getInvoiceNo(),
                ExpenseBillConstants.INVOICE_NO_MAX_LEN, "发票号");
        fields.invoiceDate = request.getInvoiceDate();
        fields.invoiceType = ExpenseBillSupport.textOrNull(request.getInvoiceType(),
                ExpenseBillConstants.INVOICE_TYPE_MAX_LEN, "发票类型");
        fields.currencyCode = ExpenseBillSupport.requireCurrency(request.getCurrencyCode(), "币种");
        fields.exchangeRate = ExpenseBillSupport.optionalExchangeRate(request.getExchangeRate(), "汇率");
        fields.netAmount = ExpenseBillSupport.amountOrZero(request.getNetAmount(), "不含税金额");
        fields.taxAmount = ExpenseBillSupport.amountOrZero(request.getTaxAmount(), "税额");
        fields.grossAmount = ExpenseBillSupport.amountOrZero(request.getGrossAmount(), "含税金额");
        ExpenseBillSupport.assertAmountBalance(fields.netAmount, fields.taxAmount, fields.grossAmount,
                "费用单");
        fields.baseCurrencyCode = ExpenseBillSupport.optionalCurrency(request.getBaseCurrencyCode(),
                "本位币种");
        fields.baseNetAmount = ExpenseBillSupport.optionalNonNegativeAmount(request.getBaseNetAmount(),
                "本位币不含税金额");
        fields.baseTaxAmount = ExpenseBillSupport.optionalNonNegativeAmount(request.getBaseTaxAmount(),
                "本位币税额");
        fields.baseGrossAmount = ExpenseBillSupport.optionalNonNegativeAmount(request.getBaseGrossAmount(),
                "本位币含税金额");
        fields.expenseDescription = ExpenseBillSupport.textOrNull(request.getExpenseDescription(),
                ExpenseBillConstants.DESCRIPTION_MAX_LEN, "费用说明");
        return fields;
    }

    private static void applyFields(ExpenseBill bill, Long companyId, Fields fields) {
        bill.setCompanyId(companyId);
        bill.setSiteId(fields.siteId);
        bill.setExpenseTitle(fields.expenseTitle);
        bill.setExpenseType(fields.expenseType);
        bill.setSourceDomain(fields.sourceDomain);
        bill.setSourceBusinessType(fields.sourceBusinessType);
        bill.setSourceBusinessId(fields.sourceBusinessId);
        bill.setSourceBusinessNo(fields.sourceBusinessNo);
        bill.setSourceLineId(fields.sourceLineId);
        bill.setSourceEventId(fields.sourceEventId);
        bill.setExpenseCategoryId(fields.expenseCategoryId);
        bill.setExpenseDate(fields.expenseDate);
        bill.setAccountingDate(fields.accountingDate);
        bill.setDepartmentId(fields.departmentId);
        bill.setDepartmentName(fields.departmentName);
        bill.setResponsibleEmployeeId(fields.responsibleEmployeeId);
        bill.setResponsibleName(fields.responsibleName);
        bill.setSupplierId(fields.supplierId);
        bill.setSupplierName(fields.supplierName);
        bill.setInvoiceNo(fields.invoiceNo);
        bill.setInvoiceDate(fields.invoiceDate);
        bill.setInvoiceType(fields.invoiceType);
        bill.setCurrencyCode(fields.currencyCode);
        bill.setExchangeRate(fields.exchangeRate);
        bill.setNetAmount(fields.netAmount);
        bill.setTaxAmount(fields.taxAmount);
        bill.setGrossAmount(fields.grossAmount);
        bill.setBaseCurrencyCode(fields.baseCurrencyCode);
        bill.setBaseNetAmount(fields.baseNetAmount);
        bill.setBaseTaxAmount(fields.baseTaxAmount);
        bill.setBaseGrossAmount(fields.baseGrossAmount);
        bill.setExpenseDescription(fields.expenseDescription);
    }

    private static String fingerprint(String action, Long companyId, Long billId, Fields fields,
                                      String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(ExpenseBillSupport.str(companyId));
        parts.add(ExpenseBillSupport.str(billId));
        parts.add(ExpenseBillSupport.str(fields.siteId));
        parts.add(fields.expenseTitle);
        parts.add(fields.expenseType);
        parts.add(fields.sourceDomain);
        parts.add(fields.sourceBusinessType);
        parts.add(ExpenseBillSupport.str(fields.sourceBusinessId));
        parts.add(fields.sourceBusinessNo);
        parts.add(ExpenseBillSupport.str(fields.sourceLineId));
        parts.add(fields.sourceEventId);
        parts.add(ExpenseBillSupport.str(fields.expenseCategoryId));
        parts.add(ExpenseBillSupport.date(fields.expenseDate));
        parts.add(ExpenseBillSupport.date(fields.accountingDate));
        parts.add(ExpenseBillSupport.str(fields.departmentId));
        parts.add(fields.departmentName);
        parts.add(ExpenseBillSupport.str(fields.responsibleEmployeeId));
        parts.add(fields.responsibleName);
        parts.add(ExpenseBillSupport.str(fields.supplierId));
        parts.add(fields.supplierName);
        parts.add(fields.invoiceNo);
        parts.add(ExpenseBillSupport.date(fields.invoiceDate));
        parts.add(fields.invoiceType);
        parts.add(fields.currencyCode);
        parts.add(ExpenseBillSupport.decimal(fields.exchangeRate));
        parts.add(ExpenseBillSupport.decimal(fields.netAmount));
        parts.add(ExpenseBillSupport.decimal(fields.taxAmount));
        parts.add(ExpenseBillSupport.decimal(fields.grossAmount));
        parts.add(fields.baseCurrencyCode);
        parts.add(ExpenseBillSupport.decimal(fields.baseNetAmount));
        parts.add(ExpenseBillSupport.decimal(fields.baseTaxAmount));
        parts.add(ExpenseBillSupport.decimal(fields.baseGrossAmount));
        parts.add(fields.expenseDescription);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static ExpenseBill copy(ExpenseBill source) {
        ExpenseBill copy = new ExpenseBill();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setSiteId(source.getSiteId());
        copy.setExpenseNo(source.getExpenseNo());
        copy.setExpenseTitle(source.getExpenseTitle());
        copy.setExpenseType(source.getExpenseType());
        copy.setSourceDomain(source.getSourceDomain());
        copy.setSourceBusinessType(source.getSourceBusinessType());
        copy.setSourceBusinessId(source.getSourceBusinessId());
        copy.setSourceBusinessNo(source.getSourceBusinessNo());
        copy.setSourceLineId(source.getSourceLineId());
        copy.setSourceEventId(source.getSourceEventId());
        copy.setExpenseCategoryId(source.getExpenseCategoryId());
        copy.setExpenseCategorySnapshot(source.getExpenseCategorySnapshot());
        copy.setExpenseDate(source.getExpenseDate());
        copy.setAccountingDate(source.getAccountingDate());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setDepartmentName(source.getDepartmentName());
        copy.setResponsibleEmployeeId(source.getResponsibleEmployeeId());
        copy.setResponsibleName(source.getResponsibleName());
        copy.setSupplierId(source.getSupplierId());
        copy.setSupplierName(source.getSupplierName());
        copy.setInvoiceNo(source.getInvoiceNo());
        copy.setInvoiceDate(source.getInvoiceDate());
        copy.setInvoiceType(source.getInvoiceType());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setExchangeRate(source.getExchangeRate());
        copy.setNetAmount(source.getNetAmount());
        copy.setTaxAmount(source.getTaxAmount());
        copy.setGrossAmount(source.getGrossAmount());
        copy.setBaseCurrencyCode(source.getBaseCurrencyCode());
        copy.setBaseNetAmount(source.getBaseNetAmount());
        copy.setBaseTaxAmount(source.getBaseTaxAmount());
        copy.setBaseGrossAmount(source.getBaseGrossAmount());
        copy.setExpenseDescription(source.getExpenseDescription());
        copy.setExpenseStatus(source.getExpenseStatus());
        copy.setReviewResult(source.getReviewResult());
        copy.setReviewComment(source.getReviewComment());
        copy.setReviewedBy(source.getReviewedBy());
        copy.setReviewedAt(source.getReviewedAt());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setFinanceStatus(source.getFinanceStatus());
        copy.setFinanceDocumentNo(source.getFinanceDocumentNo());
        copy.setFinancePostedAt(source.getFinancePostedAt());
        copy.setVersion(source.getVersion());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private ExpenseBillVO toVO(ExpenseBill bill) {
        ExpenseBillVO vo = new ExpenseBillVO();
        vo.setId(ValueFormats.id(bill.getId()));
        vo.setCompanyId(ValueFormats.id(bill.getCompanyId()));
        vo.setSiteId(ValueFormats.id(bill.getSiteId()));
        vo.setExpenseNo(bill.getExpenseNo());
        vo.setExpenseTitle(bill.getExpenseTitle());
        vo.setExpenseType(bill.getExpenseType());
        vo.setSourceDomain(bill.getSourceDomain());
        vo.setSourceBusinessType(bill.getSourceBusinessType());
        vo.setSourceBusinessId(ValueFormats.id(bill.getSourceBusinessId()));
        vo.setSourceBusinessNo(bill.getSourceBusinessNo());
        vo.setSourceLineId(ValueFormats.id(bill.getSourceLineId()));
        vo.setSourceEventId(bill.getSourceEventId());
        vo.setExpenseCategoryId(ValueFormats.id(bill.getExpenseCategoryId()));
        vo.setExpenseCategorySnapshot(bill.getExpenseCategorySnapshot());
        vo.setExpenseDate(ExpenseBillSupport.date(bill.getExpenseDate()));
        vo.setAccountingDate(ExpenseBillSupport.date(bill.getAccountingDate()));
        vo.setDepartmentId(ValueFormats.id(bill.getDepartmentId()));
        vo.setDepartmentName(bill.getDepartmentName());
        vo.setResponsibleEmployeeId(ValueFormats.id(bill.getResponsibleEmployeeId()));
        vo.setResponsibleName(bill.getResponsibleName());
        vo.setSupplierId(ValueFormats.id(bill.getSupplierId()));
        vo.setSupplierName(bill.getSupplierName());
        vo.setInvoiceNo(bill.getInvoiceNo());
        vo.setInvoiceDate(ExpenseBillSupport.date(bill.getInvoiceDate()));
        vo.setInvoiceType(bill.getInvoiceType());
        vo.setCurrencyCode(bill.getCurrencyCode());
        vo.setExchangeRate(ExpenseBillSupport.decimal(bill.getExchangeRate()));
        vo.setNetAmount(ExpenseBillSupport.decimal(bill.getNetAmount()));
        vo.setTaxAmount(ExpenseBillSupport.decimal(bill.getTaxAmount()));
        vo.setGrossAmount(ExpenseBillSupport.decimal(bill.getGrossAmount()));
        vo.setBaseCurrencyCode(bill.getBaseCurrencyCode());
        vo.setBaseNetAmount(ExpenseBillSupport.decimal(bill.getBaseNetAmount()));
        vo.setBaseTaxAmount(ExpenseBillSupport.decimal(bill.getBaseTaxAmount()));
        vo.setBaseGrossAmount(ExpenseBillSupport.decimal(bill.getBaseGrossAmount()));
        vo.setExpenseDescription(bill.getExpenseDescription());
        vo.setExpenseStatus(bill.getExpenseStatus());
        vo.setReviewResult(bill.getReviewResult());
        vo.setReviewComment(bill.getReviewComment());
        vo.setReviewedBy(ValueFormats.id(bill.getReviewedBy()));
        vo.setReviewedAt(ExpenseBillSupport.dateTime(bill.getReviewedAt()));
        vo.setConfirmedBy(ValueFormats.id(bill.getConfirmedBy()));
        vo.setConfirmedAt(ExpenseBillSupport.dateTime(bill.getConfirmedAt()));
        vo.setFinanceStatus(bill.getFinanceStatus());
        vo.setFinanceDocumentNo(bill.getFinanceDocumentNo());
        vo.setFinancePostedAt(ExpenseBillSupport.dateTime(bill.getFinancePostedAt()));
        vo.setVersion(bill.getVersion());
        vo.setCreatedBy(ValueFormats.id(bill.getCreatedBy()));
        vo.setCreatedAt(ExpenseBillSupport.dateTime(bill.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(bill.getUpdatedBy()));
        vo.setUpdatedAt(ExpenseBillSupport.dateTime(bill.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long siteId;
        private String expenseTitle;
        private String expenseType;
        private String sourceDomain;
        private String sourceBusinessType;
        private Long sourceBusinessId;
        private String sourceBusinessNo;
        private Long sourceLineId;
        private String sourceEventId;
        private Long expenseCategoryId;
        private LocalDate expenseDate;
        private LocalDate accountingDate;
        private Long departmentId;
        private String departmentName;
        private Long responsibleEmployeeId;
        private String responsibleName;
        private Long supplierId;
        private String supplierName;
        private String invoiceNo;
        private LocalDate invoiceDate;
        private String invoiceType;
        private String currencyCode;
        private BigDecimal exchangeRate;
        private BigDecimal netAmount;
        private BigDecimal taxAmount;
        private BigDecimal grossAmount;
        private String baseCurrencyCode;
        private BigDecimal baseNetAmount;
        private BigDecimal baseTaxAmount;
        private BigDecimal baseGrossAmount;
        private String expenseDescription;
    }
}
