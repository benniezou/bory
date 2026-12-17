package com.bory.gad.expense.base.service.impl;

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
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodQuery;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodUpsertRequest;
import com.bory.gad.expense.base.mapper.ExpenseBudgetPeriodMapper;
import com.bory.gad.expense.base.service.IExpenseBudgetPeriodService;
import com.bory.gad.expense.base.vo.ExpenseBudgetPeriodVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用预算期间编排（gad_expense_budget_period）：period_code 公司内唯一且不可变；
 * period_type 限 MONTH/QUARTER/YEAR；start_date &lt;= end_date；同公司期间日期禁止重叠；
 * OPEN → CLOSED，关闭后不可编辑/删除，不提供物理删除。
 */
@Service
public class ExpenseBudgetPeriodServiceImpl implements IExpenseBudgetPeriodService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_BUDGET_PERIOD;

    private final ExpenseBudgetPeriodTxService txService;

    private final ExpenseBudgetPeriodMapper periodMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBudgetPeriodServiceImpl(ExpenseBudgetPeriodTxService txService,
                                          ExpenseBudgetPeriodMapper periodMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.periodMapper = periodMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseBudgetPeriodVO> page(ExpenseBudgetPeriodQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBaseSupport.requireCompany(query.getCompanyId());
        long pageNum = ExpenseBaseSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBaseSupport.pageSize(query.getPageSize());
        String periodType = StringUtils.hasText(query.getPeriodType())
                ? ExpenseBaseSupport.normalizeOptionalOrNull(query.getPeriodType(),
                        ExpenseBaseConstants.PERIOD_TYPES, "预算期间类型") : null;
        String status = StringUtils.hasText(query.getStatus())
                ? ExpenseBaseSupport.normalizeOptionalOrNull(query.getStatus(),
                        ExpenseBaseConstants.PERIOD_STATUSES, "预算期间状态") : null;
        var wrapper = Wrappers.<ExpenseBudgetPeriod>lambdaQuery()
                .eq(ExpenseBudgetPeriod::getCompanyId, companyId)
                .eq(periodType != null, ExpenseBudgetPeriod::getPeriodType, periodType)
                .eq(status != null, ExpenseBudgetPeriod::getPeriodStatus, status);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseBudgetPeriod::getPeriodCode, keyword)
                    .or().like(ExpenseBudgetPeriod::getPeriodName, keyword));
        }
        wrapper.orderByDesc(ExpenseBudgetPeriod::getStartDate)
                .orderByDesc(ExpenseBudgetPeriod::getId);
        Page<ExpenseBudgetPeriod> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBudgetPeriod> source = periodMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBudgetPeriodVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseBudgetPeriod> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBudgetPeriodVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBaseSupport.requireCompany(companyId);
        Long periodId = ValueFormats.requireId(id, "预算期间ID");
        return toVO(requireAccessible(resolvedCompanyId, periodId));
    }

    @Override
    public String create(ExpenseBudgetPeriodUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.status != null && !ExpenseBaseConstants.PERIOD_STATUS_OPEN.equals(fields.status)) {
            throw new ServiceException("新建预算期间仅支持 OPEN 状态");
        }
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_PERIOD_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.periodCode, null);
        assertNoOverlap(companyId, fields.startDate, fields.endDate, null);
        ExpenseBudgetPeriod period = new ExpenseBudgetPeriod();
        period.setCompanyId(companyId);
        period.setPeriodCode(fields.periodCode);
        period.setPeriodName(fields.periodName);
        period.setPeriodType(fields.periodType);
        period.setStartDate(fields.startDate);
        period.setEndDate(fields.endDate);
        period.setPeriodStatus(ExpenseBaseConstants.PERIOD_STATUS_OPEN);
        return String.valueOf(txService.create(period, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseBudgetPeriodUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long periodId = ValueFormats.requireId(id, "预算期间ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_PERIOD_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_UPDATE, companyId, periodId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudgetPeriod current = requireAccessible(companyId, periodId);
        if (!ExpenseBaseConstants.isPeriodEditable(current.getPeriodStatus())) {
            throw new ServiceException("预算期间已关闭(CLOSED)，不允许修改");
        }
        if (!fields.periodCode.equals(current.getPeriodCode())) {
            throw new ServiceException("预算期间编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getPeriodStatus())) {
            throw new ServiceException("预算期间状态请通过状态变更接口维护");
        }
        requireUniqueCode(companyId, fields.periodCode, current.getId());
        assertNoOverlap(companyId, fields.startDate, fields.endDate, current.getId());
        ExpenseBudgetPeriod patch = copy(current);
        patch.setPeriodName(fields.periodName);
        patch.setPeriodType(fields.periodType);
        patch.setStartDate(fields.startDate);
        patch.setEndDate(fields.endDate);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ExpenseBudgetPeriodStatusRequest request,
                             String rawKey) {
        ExpenseBudgetPeriodStatusRequest req = request == null
                ? new ExpenseBudgetPeriodStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBaseSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long periodId = ValueFormats.requireId(id, "预算期间ID");
        String targetStatus = ExpenseBaseSupport.normalizeRequired(req.getStatus(),
                ExpenseBaseConstants.PERIOD_STATUSES, "预算期间状态");
        String reason = ExpenseBaseSupport.reasonOrDefault(req.getReason(),
                ExpenseBaseConstants.DEFAULT_PERIOD_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ,
                ExpenseBaseConstants.ACTION_STATUS_CHANGE,
                ExpenseBaseSupport.str(resolvedCompanyId), ExpenseBaseSupport.str(periodId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudgetPeriod current = requireAccessible(resolvedCompanyId, periodId);
        if (targetStatus.equals(current.getPeriodStatus())) {
            throw new ServiceException("预算期间当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!ExpenseBaseConstants.canPeriodTransit(current.getPeriodStatus(), targetStatus)) {
            throw new ServiceException("预算期间状态不允许从 " + current.getPeriodStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseBudgetPeriod requireAccessible(Long companyId, Long periodId) {
        ExpenseBudgetPeriod period = periodMapper.selectById(periodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("预算期间不存在或无权访问");
        }
        return period;
    }

    private void requireUniqueCode(Long companyId, String periodCode, Long excludeId) {
        var wrapper = Wrappers.<ExpenseBudgetPeriod>lambdaQuery()
                .eq(ExpenseBudgetPeriod::getCompanyId, companyId)
                .eq(ExpenseBudgetPeriod::getPeriodCode, periodCode);
        if (excludeId != null) {
            wrapper.ne(ExpenseBudgetPeriod::getId, excludeId);
        }
        Long count = periodMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("预算期间编码已存在");
        }
    }

    private void assertNoOverlap(Long companyId, LocalDate startDate, LocalDate endDate,
                                 Long excludeId) {
        var wrapper = Wrappers.<ExpenseBudgetPeriod>lambdaQuery()
                .eq(ExpenseBudgetPeriod::getCompanyId, companyId)
                .le(ExpenseBudgetPeriod::getStartDate, endDate)
                .ge(ExpenseBudgetPeriod::getEndDate, startDate);
        if (excludeId != null) {
            wrapper.ne(ExpenseBudgetPeriod::getId, excludeId);
        }
        Long count = periodMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("预算期间日期与已有期间重叠");
        }
    }

    private static Fields normalizeFields(ExpenseBudgetPeriodUpsertRequest request) {
        Fields fields = new Fields();
        fields.periodCode = ExpenseBaseSupport.requireText(request.getPeriodCode(), "预算期间编码",
                ExpenseBaseConstants.PERIOD_CODE_MAX_LEN);
        fields.periodName = ExpenseBaseSupport.requireText(request.getPeriodName(), "预算期间名称",
                ExpenseBaseConstants.PERIOD_NAME_MAX_LEN);
        fields.periodType = ExpenseBaseSupport.normalizeRequired(request.getPeriodType(),
                ExpenseBaseConstants.PERIOD_TYPES, "预算期间类型");
        if (request.getStartDate() == null) {
            throw new ServiceException("预算期间开始日期不能为空");
        }
        if (request.getEndDate() == null) {
            throw new ServiceException("预算期间结束日期不能为空");
        }
        ExpenseBaseSupport.assertDateRange(request.getStartDate(), request.getEndDate(),
                "预算期间结束日期不能早于开始日期");
        fields.startDate = request.getStartDate();
        fields.endDate = request.getEndDate();
        fields.status = ExpenseBaseSupport.normalizeOptionalOrNull(request.getStatus(),
                ExpenseBaseConstants.PERIOD_STATUSES, "预算期间状态");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long periodId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, ExpenseBaseSupport.str(companyId),
                ExpenseBaseSupport.str(periodId), fields.periodCode, fields.periodName,
                fields.periodType, ExpenseBaseSupport.date(fields.startDate),
                ExpenseBaseSupport.date(fields.endDate), ExpenseBaseSupport.str(fields.status),
                reason));
    }

    private static ExpenseBudgetPeriod copy(ExpenseBudgetPeriod source) {
        ExpenseBudgetPeriod copy = new ExpenseBudgetPeriod();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setPeriodCode(source.getPeriodCode());
        copy.setPeriodName(source.getPeriodName());
        copy.setPeriodType(source.getPeriodType());
        copy.setStartDate(source.getStartDate());
        copy.setEndDate(source.getEndDate());
        copy.setPeriodStatus(source.getPeriodStatus());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private ExpenseBudgetPeriodVO toVO(ExpenseBudgetPeriod period) {
        ExpenseBudgetPeriodVO vo = new ExpenseBudgetPeriodVO();
        vo.setId(ValueFormats.id(period.getId()));
        vo.setCompanyId(ValueFormats.id(period.getCompanyId()));
        vo.setPeriodCode(period.getPeriodCode());
        vo.setPeriodName(period.getPeriodName());
        vo.setPeriodType(period.getPeriodType());
        vo.setStartDate(ExpenseBaseSupport.date(period.getStartDate()));
        vo.setEndDate(ExpenseBaseSupport.date(period.getEndDate()));
        vo.setPeriodStatus(period.getPeriodStatus());
        vo.setCreatedBy(ValueFormats.id(period.getCreatedBy()));
        vo.setCreatedAt(ExpenseBaseSupport.dateTime(period.getCreatedAt()));
        vo.setUpdatedAt(ExpenseBaseSupport.dateTime(period.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String periodCode;
        private String periodName;
        private String periodType;
        private LocalDate startDate;
        private LocalDate endDate;
        private String status;
    }
}
