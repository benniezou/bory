package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLineRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLinesRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.service.IMeetingExpenseService;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseLineVO;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5E 会议费用登记编排（gad_meeting_expense / gad_meeting_expense_line）。
 *
 * <p>费用登记编号由 {@code BusinessNumberGenerator.next("GAD_MEETING_EXPENSE", null)} 自动发放（GAD-ME 前缀），
 * 手工传入 expenseNo 直接拒绝；费用金额为 BigDecimal（>= 0，允许 0 元），明细随主档整单替换。
 *
 * <p>状态机：DRAFT →(submit) SUBMITTED →(confirm，确认人不得为登记人) CONFIRMED / →(reject，必填原因) REJECTED；
 * DRAFT/REJECTED 可编辑主档与明细，驳回后可修改再提交；DRAFT/SUBMITTED/REJECTED →(cancel，必填原因) CANCELLED。
 * 仅 DRAFT/REJECTED 且 gad10_collect_status 非 SYNCED/REVERSED 可编辑/替换明细/流转；gad10_collect_status 为
 * SYNCED（已归集）或 REVERSED（已冲销）后主档冻结。
 * 明细 source_service_line_id 仅做同公司存在性只读校验，引用 5D 会议服务申请明细但不修改 5D 记录。
 */
@Service
public class MeetingExpenseServiceImpl implements IMeetingExpenseService {

    private static final String BIZ = MeetingMinutesConstants.BIZ_EXPENSE;

    private static final String EXPENSE_LABEL = "GAD会议费用登记";

    private final MeetingExpenseTxService txService;

    private final MeetingExpenseMapper expenseMapper;

    private final MeetingExpenseLineMapper lineMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final MeetingServiceRequestLineMapper serviceLineMapper;

    private final MeetingServiceRequestMapper serviceRequestMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingExpenseServiceImpl(MeetingExpenseTxService txService,
                                     MeetingExpenseMapper expenseMapper,
                                     MeetingExpenseLineMapper lineMapper,
                                     MeetingInfoMapper meetingInfoMapper,
                                     MeetingServiceRequestLineMapper serviceLineMapper,
                                     MeetingServiceRequestMapper serviceRequestMapper,
                                     BusinessNumberGenerator numberGenerator,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.expenseMapper = expenseMapper;
        this.lineMapper = lineMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.serviceLineMapper = serviceLineMapper;
        this.serviceRequestMapper = serviceRequestMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingExpenseVO> page(MeetingExpenseQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MinutesSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingExpense> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingExpense>lambdaQuery()
                .eq(MeetingExpense::getCompanyId, companyId)
                .eq(query.getMeetingId() != null, MeetingExpense::getMeetingId,
                        MinutesSupport.optionalId(query.getMeetingId(), "正式会议ID"))
                .eq(StringUtils.hasText(query.getExpenseType()), MeetingExpense::getExpenseType,
                        MinutesSupport.normalizeOptional(query.getExpenseType(),
                                MeetingMinutesConstants.EXPENSE_TYPES, "费用类型", null))
                .eq(StringUtils.hasText(query.getRegistrationStatus()), MeetingExpense::getRegistrationStatus,
                        MinutesSupport.normalizeOptional(query.getRegistrationStatus(),
                                MeetingMinutesConstants.EXPENSE_STATUSES, "登记状态", null))
                .eq(StringUtils.hasText(query.getGad10CollectStatus()), MeetingExpense::getGad10CollectStatus,
                        MinutesSupport.normalizeOptional(query.getGad10CollectStatus(),
                                MeetingMinutesConstants.COLLECT_STATUSES, "归集状态", null))
                .orderByDesc(MeetingExpense::getExpenseDate)
                .orderByDesc(MeetingExpense::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingExpense::getExpenseNo, kw)
                    .or().like(MeetingExpense::getExpenseDescription, kw));
        }
        IPage<MeetingExpense> source = expenseMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingExpenseVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingExpenseVO detail(Long companyId, Long id) {
        MeetingExpense current = requireAccessible(companyId, id);
        MeetingExpenseVO vo = toVO(current);
        List<MeetingExpenseLine> lines = lineMapper.selectList(
                Wrappers.<MeetingExpenseLine>lambdaQuery()
                        .eq(MeetingExpenseLine::getExpenseId, current.getId())
                        .orderByAsc(MeetingExpenseLine::getLineNo)
                        .orderByAsc(MeetingExpenseLine::getId));
        List<MeetingExpenseLineVO> lineVOs = new ArrayList<>();
        if (lines != null) {
            for (MeetingExpenseLine line : lines) {
                lineVOs.add(toLineVO(line));
            }
        }
        vo.setLines(lineVOs);
        return vo;
    }

    // ------------------------------------------------------------ 新建 / 编辑 / 明细替换

    @Override
    public String create(MeetingExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MinutesSupport.rejectManualNumber(request.getExpenseNo(), "费用登记编号");
        ExpenseFields fields = normalizeFields(request);
        List<MeetingExpenseLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_CREATE, companyId, null,
                fields, lines);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMeeting(companyId, fields.meetingId);
        validateSourceServiceLines(companyId, lines);
        String expenseNo = numberGenerator.next(MeetingMinutesConstants.NUMBER_EXPENSE, null);
        if (!StringUtils.hasText(expenseNo)) {
            throw new ServiceException("费用登记编号生成失败");
        }
        MeetingExpense entity = new MeetingExpense();
        entity.setCompanyId(companyId);
        entity.setExpenseNo(expenseNo.trim());
        applyFields(entity, fields);
        entity.setRegisteredBy(operator.getOperatorId());
        return String.valueOf(txService.create(entity, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        MinutesSupport.rejectManualNumber(request.getExpenseNo(), "费用登记编号");
        ExpenseFields fields = normalizeFields(request);
        List<MeetingExpenseLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingMinutesConstants.ACTION_UPDATE, companyId, expenseId,
                fields, lines);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(companyId, expenseId);
        if (!fields.meetingId.equals(current.getMeetingId())) {
            throw new ServiceException("会议费用不允许变更所属会议");
        }
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_EDITABLE_STATUSES, "编辑");
        requireCollectEditable(current, "编辑");
        validateSourceServiceLines(companyId, lines);
        MeetingExpense patch = new MeetingExpense();
        applyFields(patch, fields);
        txService.update(current, patch, lines, operator, key, fingerprint);
    }

    @Override
    public void replaceLines(Long id, MeetingExpenseLinesRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        List<MeetingExpenseLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = linesFingerprint(companyId, expenseId, lines);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(companyId, expenseId);
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_EDITABLE_STATUSES, "维护明细");
        requireCollectEditable(current, "维护明细");
        validateSourceServiceLines(companyId, lines);
        txService.replaceLines(current, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_SUBMIT,
                resolvedCompanyId, expenseId, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(resolvedCompanyId, expenseId);
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_SUBMITTABLE_FROM, "提交");
        requireCollectEditable(current, "提交");
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey) {
        MeetingExpenseActionRequest req = request == null ? new MeetingExpenseActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        String reason = MinutesSupport.textOrNull(
                MinutesSupport.firstNonBlank(req.getReason(), req.getChangeReason()),
                MeetingMinutesConstants.REASON_MAX_LEN, "确认说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_CONFIRM,
                resolvedCompanyId, expenseId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(resolvedCompanyId, expenseId);
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_CONFIRMABLE_FROM, "确认");
        requireCollectEditable(current, "确认");
        if (operator.getOperatorId().equals(current.getRegisteredBy())) {
            throw new ServiceException("确认人不得为登记人");
        }
        txService.confirm(current, reason, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey) {
        MeetingExpenseActionRequest req = request == null ? new MeetingExpenseActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        String reason = MinutesSupport.requireReason(
                MinutesSupport.firstNonBlank(req.getReason(), req.getChangeReason()), "驳回原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_REJECT,
                resolvedCompanyId, expenseId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(resolvedCompanyId, expenseId);
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_REJECTABLE_FROM, "驳回");
        requireCollectEditable(current, "驳回");
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey) {
        MeetingExpenseActionRequest req = request == null ? new MeetingExpenseActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        String reason = MinutesSupport.requireReason(
                MinutesSupport.firstNonBlank(req.getReason(), req.getChangeReason()), "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingMinutesConstants.ACTION_CANCEL,
                resolvedCompanyId, expenseId, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpense current = requireAccessible(resolvedCompanyId, expenseId);
        requireStatus(current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_CANCELLABLE_FROM, "取消");
        requireCollectEditable(current, "取消");
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingExpense requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        Long expenseId = ValueFormats.requireId(id, "会议费用ID");
        MeetingExpense expense = expenseMapper.selectById(expenseId);
        if (expense == null || !resolvedCompanyId.equals(expense.getCompanyId())) {
            throw new ServiceException("会议费用不存在或无权访问");
        }
        return expense;
    }

    private void requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = MinutesSupport.requireId(meetingId, "正式会议");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException(EXPENSE_LABEL + "当前状态不允许" + action + "：" + status);
        }
    }

    private static void requireCollectEditable(MeetingExpense expense, String action) {
        String collectStatus = expense.getGad10CollectStatus();
        if (collectStatus != null
                && MeetingMinutesConstants.COLLECT_LOCKED_STATUSES.contains(collectStatus)) {
            throw new ServiceException("会议费用已归集或已冲销，不允许" + action);
        }
    }

    /** 仅只读校验来源服务明细存在且同公司（引用 5D 会议服务申请明细，不修改 5D 记录）。 */
    private void validateSourceServiceLines(Long companyId, List<MeetingExpenseLine> lines) {
        for (MeetingExpenseLine line : lines) {
            Long sourceLineId = line.getSourceServiceLineId();
            if (sourceLineId == null) {
                continue;
            }
            MeetingServiceRequestLine sourceLine = serviceLineMapper.selectById(sourceLineId);
            if (sourceLine == null) {
                throw new ServiceException("会议服务申请明细不存在或无权访问");
            }
            Long requestId = sourceLine.getRequestId();
            MeetingServiceRequest sourceRequest = requestId == null ? null
                    : serviceRequestMapper.selectById(requestId);
            if (sourceRequest == null || !companyId.equals(sourceRequest.getCompanyId())) {
                throw new ServiceException("会议服务申请明细不存在或无权访问");
            }
        }
    }

    // ------------------------------------------------------------ 内部：字段归一

    private static ExpenseFields normalizeFields(MeetingExpenseUpsertRequest request) {
        ExpenseFields fields = new ExpenseFields();
        fields.meetingId = MinutesSupport.requireId(request.getMeetingId(), "正式会议");
        fields.expenseType = MinutesSupport.normalizeRequired(request.getExpenseType(),
                MeetingMinutesConstants.EXPENSE_TYPES, "费用类型");
        if (request.getExpenseDate() == null) {
            throw new ServiceException("费用发生日期不能为空");
        }
        fields.expenseDate = request.getExpenseDate();
        fields.expenseDescription = MinutesSupport.textOrNull(request.getExpenseDescription(),
                MeetingMinutesConstants.EXPENSE_DESCRIPTION_MAX_LEN, "费用说明");
        fields.supplierId = MinutesSupport.optionalId(request.getSupplierId(), "供应商ID");
        fields.quantity = MinutesSupport.optionalNotNegative(request.getQuantity(), "数量");
        fields.unitPrice = MinutesSupport.optionalNotNegative(request.getUnitPrice(), "单价");
        fields.amount = MinutesSupport.requireAmount(request.getAmount(), "费用金额");
        fields.taxAmount = MinutesSupport.optionalNotNegative(request.getTaxAmount(), "税额");
        fields.currencyCode = MinutesSupport.requireCurrency(request.getCurrencyCode());
        fields.exchangeRate = MinutesSupport.optionalNotNegative(request.getExchangeRate(), "汇率");
        fields.baseCurrencyAmount = MinutesSupport.optionalNotNegative(
                request.getBaseCurrencyAmount(), "本位币金额");
        fields.costCenterId = MinutesSupport.optionalId(request.getCostCenterId(), "成本中心ID");
        fields.expenseCategoryId = MinutesSupport.optionalId(request.getExpenseCategoryId(), "费用类别ID");
        fields.remark = MinutesSupport.textOrNull(request.getRemark(),
                MeetingMinutesConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(MeetingExpense entity, ExpenseFields fields) {
        entity.setMeetingId(fields.meetingId);
        entity.setExpenseType(fields.expenseType);
        entity.setExpenseDate(fields.expenseDate);
        entity.setExpenseDescription(fields.expenseDescription);
        entity.setSupplierId(fields.supplierId);
        entity.setQuantity(fields.quantity);
        entity.setUnitPrice(fields.unitPrice);
        entity.setAmount(fields.amount);
        entity.setTaxAmount(fields.taxAmount);
        entity.setCurrencyCode(fields.currencyCode);
        entity.setExchangeRate(fields.exchangeRate);
        entity.setBaseCurrencyAmount(fields.baseCurrencyAmount);
        entity.setCostCenterId(fields.costCenterId);
        entity.setExpenseCategoryId(fields.expenseCategoryId);
        entity.setRemark(fields.remark);
    }

    private static List<MeetingExpenseLine> normalizeLines(List<MeetingExpenseLineRequest> rawLines) {
        List<MeetingExpenseLine> result = new ArrayList<>();
        if (rawLines == null) {
            return result;
        }
        Set<Integer> usedLineNos = new HashSet<>();
        int position = 1;
        for (MeetingExpenseLineRequest raw : rawLines) {
            if (raw == null) {
                throw new ServiceException("会议费用明细不能为空行");
            }
            Integer lineNo = raw.getLineNo();
            if (lineNo == null) {
                lineNo = position;
                while (usedLineNos.contains(lineNo)) {
                    lineNo++;
                }
            } else if (lineNo <= 0) {
                throw new ServiceException("会议费用明细行号必须大于 0");
            }
            if (!usedLineNos.add(lineNo)) {
                throw new ServiceException("会议费用明细行号重复：" + lineNo);
            }
            MeetingExpenseLine line = new MeetingExpenseLine();
            line.setLineNo(lineNo);
            line.setExpenseItem(MinutesSupport.requireText(raw.getExpenseItem(), "费用项目",
                    MeetingMinutesConstants.LINE_ITEM_MAX_LEN));
            line.setExpenseDescription(MinutesSupport.textOrNull(raw.getExpenseDescription(),
                    MeetingMinutesConstants.LINE_DESCRIPTION_MAX_LEN, "项目说明"));
            line.setQuantity(MinutesSupport.optionalNotNegative(raw.getQuantity(), "数量"));
            line.setUnitCode(MinutesSupport.textOrNull(raw.getUnitCode(),
                    MeetingMinutesConstants.UNIT_CODE_MAX_LEN, "单位"));
            line.setUnitPrice(MinutesSupport.optionalNotNegative(raw.getUnitPrice(), "单价"));
            line.setAmount(MinutesSupport.requireAmount(raw.getAmount(), "明细金额"));
            line.setTaxAmount(MinutesSupport.optionalNotNegative(raw.getTaxAmount(), "税额"));
            line.setCurrencyCode(MinutesSupport.requireCurrency(raw.getCurrencyCode()));
            line.setSourceServiceLineId(MinutesSupport.optionalId(raw.getSourceServiceLineId(),
                    "会议服务明细ID"));
            result.add(line);
            position++;
        }
        return result;
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long expenseId,
                                        ExpenseFields fields, List<MeetingExpenseLine> lines) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(expenseId));
        parts.add(MinutesSupport.str(fields.meetingId));
        parts.add(fields.expenseType);
        parts.add(MinutesSupport.fp(fields.expenseDate));
        parts.add(fields.expenseDescription);
        parts.add(MinutesSupport.str(fields.supplierId));
        parts.add(MinutesSupport.fp(fields.quantity));
        parts.add(MinutesSupport.fp(fields.unitPrice));
        parts.add(MinutesSupport.fp(fields.amount));
        parts.add(MinutesSupport.fp(fields.taxAmount));
        parts.add(fields.currencyCode);
        parts.add(MinutesSupport.fp(fields.exchangeRate));
        parts.add(MinutesSupport.fp(fields.baseCurrencyAmount));
        parts.add(MinutesSupport.str(fields.costCenterId));
        parts.add(MinutesSupport.str(fields.expenseCategoryId));
        parts.add(fields.remark);
        appendLines(parts, lines);
        return RequestFingerprint.of(parts);
    }

    private static String linesFingerprint(Long companyId, Long expenseId, List<MeetingExpenseLine> lines) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(MeetingMinutesConstants.ACTION_LINE);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(expenseId));
        appendLines(parts, lines);
        return RequestFingerprint.of(parts);
    }

    private static void appendLines(List<String> parts, List<MeetingExpenseLine> lines) {
        parts.add("LINES:" + lines.size());
        for (MeetingExpenseLine line : lines) {
            parts.add("L");
            parts.add(MinutesSupport.str(line.getLineNo()));
            parts.add(line.getExpenseItem());
            parts.add(line.getExpenseDescription());
            parts.add(MinutesSupport.fp(line.getQuantity()));
            parts.add(line.getUnitCode());
            parts.add(MinutesSupport.fp(line.getUnitPrice()));
            parts.add(MinutesSupport.fp(line.getAmount()));
            parts.add(MinutesSupport.fp(line.getTaxAmount()));
            parts.add(line.getCurrencyCode());
            parts.add(MinutesSupport.str(line.getSourceServiceLineId()));
        }
    }

    private static String actionFingerprint(String action, Long companyId, Long expenseId, String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(expenseId));
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private MeetingExpenseVO toVO(MeetingExpense entity) {
        MeetingExpenseVO vo = new MeetingExpenseVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setExpenseNo(entity.getExpenseNo());
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setExpenseType(entity.getExpenseType());
        vo.setExpenseDate(MinutesSupport.date(entity.getExpenseDate()));
        vo.setExpenseDescription(entity.getExpenseDescription());
        vo.setSupplierId(ValueFormats.id(entity.getSupplierId()));
        vo.setQuantity(ValueFormats.decimal(entity.getQuantity()));
        vo.setUnitPrice(ValueFormats.decimal(entity.getUnitPrice()));
        vo.setAmount(ValueFormats.decimal(entity.getAmount()));
        vo.setTaxAmount(ValueFormats.decimal(entity.getTaxAmount()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setExchangeRate(ValueFormats.decimal(entity.getExchangeRate()));
        vo.setBaseCurrencyAmount(ValueFormats.decimal(entity.getBaseCurrencyAmount()));
        vo.setCostCenterId(ValueFormats.id(entity.getCostCenterId()));
        vo.setExpenseCategoryId(ValueFormats.id(entity.getExpenseCategoryId()));
        vo.setRegistrationStatus(entity.getRegistrationStatus());
        vo.setRegisteredBy(ValueFormats.id(entity.getRegisteredBy()));
        vo.setRegisteredAt(ValueFormats.dateTime(entity.getRegisteredAt()));
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setGad10CollectStatus(entity.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(entity.getGad10ExpenseId()));
        vo.setGad10SyncedAt(ValueFormats.dateTime(entity.getGad10SyncedAt()));
        vo.setRemark(entity.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static MeetingExpenseLineVO toLineVO(MeetingExpenseLine line) {
        MeetingExpenseLineVO vo = new MeetingExpenseLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setExpenseId(ValueFormats.id(line.getExpenseId()));
        vo.setLineNo(line.getLineNo());
        vo.setExpenseItem(line.getExpenseItem());
        vo.setExpenseDescription(line.getExpenseDescription());
        vo.setQuantity(ValueFormats.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setAmount(ValueFormats.decimal(line.getAmount()));
        vo.setTaxAmount(ValueFormats.decimal(line.getTaxAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setSourceServiceLineId(ValueFormats.id(line.getSourceServiceLineId()));
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    /** 主档归一字段载体（与幂等指纹共用同一组值）。 */
    private static final class ExpenseFields {
        private Long meetingId;
        private String expenseType;
        private LocalDate expenseDate;
        private String expenseDescription;
        private Long supplierId;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal amount;
        private BigDecimal taxAmount;
        private String currencyCode;
        private BigDecimal exchangeRate;
        private BigDecimal baseCurrencyAmount;
        private Long costCenterId;
        private Long expenseCategoryId;
        private String remark;
    }
}
