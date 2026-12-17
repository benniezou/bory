package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseException;
import com.bory.gad.expense.finance.dto.ExpenseExceptionQuery;
import com.bory.gad.expense.finance.dto.ExpenseExceptionRequest;
import com.bory.gad.expense.finance.dto.ExpenseExceptionResolveRequest;
import com.bory.gad.expense.finance.mapper.ExpenseExceptionMapper;
import com.bory.gad.expense.finance.service.IExpenseExceptionService;
import com.bory.gad.expense.finance.vo.ExpenseExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用异常记录编排（gad_expense_exception）：
 * exception_no 仅由 GAD_EXPENSE_EXCEPTION 发号（前缀 GAD-EEX）拒绝手工指定；
 * exception_type/severity/business_type 取固定枚举，business_id 必填正整数，异常说明必填；
 * 状态机 OPEN →(handle) PROCESSING →(resolve) RESOLVED/IGNORED →(close) CLOSED，
 * IGNORED 与 CLOSED 为终态；resolve 必填处理结果并记录 resolved_by/resolved_at。
 *
 * <p>假设/缺口：gad_expense_exception 表无 created_by 字段，无法强制「处理人/解决人不得为创建人」，
 * 仅记录 resolved_by 处理人与 resolved_at 处理时间；如需职责分离需后续补建表字段。
 */
@Service
public class ExpenseExceptionServiceImpl implements IExpenseExceptionService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_EXCEPTION;

    private final ExpenseExceptionTxService txService;

    private final ExpenseExceptionMapper exceptionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseExceptionServiceImpl(ExpenseExceptionTxService txService,
                                       ExpenseExceptionMapper exceptionMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.exceptionMapper = exceptionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseExceptionVO> page(ExpenseExceptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseFinanceSupport.requireCompany(query.getCompanyId());
        String type = StringUtils.hasText(query.getExceptionType())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getExceptionType(),
                        ExpenseFinanceConstants.EXCEPTION_TYPES, "异常类型") : null;
        String severity = StringUtils.hasText(query.getSeverity())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getSeverity(),
                        ExpenseFinanceConstants.SEVERITIES, "严重程度") : null;
        String businessType = StringUtils.hasText(query.getBusinessType())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getBusinessType(),
                        ExpenseFinanceConstants.EXCEPTION_BUSINESS_TYPES, "关联业务类型") : null;
        String status = StringUtils.hasText(query.getExceptionStatus())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getExceptionStatus(),
                        ExpenseFinanceConstants.EXCEPTION_STATUSES, "异常状态") : null;
        ExpenseFinanceSupport.optionalId(query.getAssignedEmployeeId(), "处理责任人HRM员工ID");
        long pageNum = ExpenseFinanceSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseFinanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseException>lambdaQuery()
                .eq(ExpenseException::getCompanyId, companyId)
                .eq(type != null, ExpenseException::getExceptionType, type)
                .eq(severity != null, ExpenseException::getSeverity, severity)
                .eq(businessType != null, ExpenseException::getBusinessType, businessType)
                .eq(status != null, ExpenseException::getExceptionStatus, status)
                .eq(query.getAssignedEmployeeId() != null,
                        ExpenseException::getAssignedEmployeeId, query.getAssignedEmployeeId());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseException::getExceptionNo, keyword)
                    .or().like(ExpenseException::getExceptionDescription, keyword));
        }
        wrapper.orderByDesc(ExpenseException::getCreatedAt)
                .orderByDesc(ExpenseException::getId);
        Page<ExpenseException> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseException> source = exceptionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseExceptionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseException> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseExceptionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        return toVO(requireAccessible(resolvedCompanyId, exceptionId));
    }

    @Override
    public String create(ExpenseExceptionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getExceptionNo())) {
            throw new ServiceException("异常编号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_EXCEPTION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String exceptionType = ExpenseFinanceSupport.normalizeRequired(request.getExceptionType(),
                ExpenseFinanceConstants.EXCEPTION_TYPES, "异常类型");
        String severity = ExpenseFinanceSupport.normalizeOptionalOrNull(request.getSeverity(),
                ExpenseFinanceConstants.SEVERITIES, "严重程度");
        if (severity == null) {
            severity = ExpenseFinanceConstants.SEVERITY_NORMAL;
        }
        String businessType = ExpenseFinanceSupport.normalizeRequired(request.getBusinessType(),
                ExpenseFinanceConstants.EXCEPTION_BUSINESS_TYPES, "关联业务类型");
        Long businessId = ValueFormats.requireId(request.getBusinessId(), "关联业务ID");
        String description = ExpenseFinanceSupport.requireText(request.getExceptionDescription(),
                "异常说明", ExpenseFinanceConstants.EXCEPTION_DESCRIPTION_MAX_LEN);
        Long assignedEmployeeId = ExpenseFinanceSupport.optionalId(
                request.getAssignedEmployeeId(), "处理责任人HRM员工ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CREATE,
                ExpenseFinanceSupport.str(companyId),
                exceptionType,
                severity,
                businessType,
                ExpenseFinanceSupport.str(businessId),
                description,
                ExpenseFinanceSupport.str(assignedEmployeeId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseException exception = new ExpenseException();
        exception.setCompanyId(companyId);
        exception.setExceptionType(exceptionType);
        exception.setSeverity(severity);
        exception.setBusinessType(businessType);
        exception.setBusinessId(businessId);
        exception.setExceptionDescription(description);
        exception.setAssignedEmployeeId(assignedEmployeeId);
        return String.valueOf(txService.create(exception, reason, operator, key, fingerprint));
    }

    @Override
    public ExpenseExceptionVO handle(Long companyId, Long id, Long assignedEmployeeId,
                                      String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        Long assignee = ExpenseFinanceSupport.optionalId(assignedEmployeeId, "处理责任人HRM员工ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_EXCEPTION_HANDLE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_HANDLE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(exceptionId),
                ExpenseFinanceSupport.str(assignee),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (!ExpenseFinanceConstants.canExceptionTransit(current.getExceptionStatus(),
                ExpenseFinanceConstants.EXCEPTION_STATUS_PROCESSING)) {
            throw new ServiceException("当前异常状态不允许开始处理：" + current.getExceptionStatus());
        }
        ExpenseException updated = txService.handle(current, assignee, reason, operator, key,
                fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseExceptionVO resolve(Long companyId, Long id,
                                       ExpenseExceptionResolveRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String targetStatus = ExpenseFinanceSupport.normalizeRequired(
                request.getExceptionStatus(), ExpenseFinanceConstants.EXCEPTION_RESOLVE_TARGETS,
                "异常处理结果状态");
        String resolution = ExpenseFinanceSupport.requireText(request.getResolution(),
                "处理结果", ExpenseFinanceConstants.RESOLUTION_MAX_LEN);
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_EXCEPTION_RESOLVE_REASON);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_RESOLVE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(exceptionId),
                targetStatus,
                resolution,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (!ExpenseFinanceConstants.canExceptionTransit(current.getExceptionStatus(),
                targetStatus)) {
            throw new ServiceException("异常状态不允许从 " + current.getExceptionStatus()
                    + " 流转到 " + targetStatus);
        }
        ExpenseException updated = txService.resolve(current, targetStatus, resolution, reason,
                operator, key, fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseExceptionVO close(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_EXCEPTION_CLOSE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CLOSE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(exceptionId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (!ExpenseFinanceConstants.canExceptionTransit(current.getExceptionStatus(),
                ExpenseFinanceConstants.EXCEPTION_STATUS_CLOSED)) {
            throw new ServiceException("仅 RESOLVED 状态异常记录允许关闭："
                    + current.getExceptionStatus());
        }
        ExpenseException updated = txService.close(current, reason, operator, key, fingerprint);
        return toVO(updated);
    }

    private ExpenseException requireAccessible(Long companyId, Long exceptionId) {
        ExpenseException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null || companyId == null || !companyId.equals(exception.getCompanyId())) {
            throw new ServiceException("异常记录不存在");
        }
        return exception;
    }

    private ExpenseExceptionVO toVO(ExpenseException exception) {
        ExpenseExceptionVO vo = new ExpenseExceptionVO();
        vo.setId(ExpenseFinanceSupport.id(exception.getId()));
        vo.setCompanyId(ExpenseFinanceSupport.id(exception.getCompanyId()));
        vo.setExceptionNo(exception.getExceptionNo());
        vo.setExceptionType(exception.getExceptionType());
        vo.setSeverity(exception.getSeverity());
        vo.setBusinessType(exception.getBusinessType());
        vo.setBusinessId(ExpenseFinanceSupport.id(exception.getBusinessId()));
        vo.setExceptionDescription(exception.getExceptionDescription());
        vo.setExceptionStatus(exception.getExceptionStatus());
        vo.setAssignedEmployeeId(ExpenseFinanceSupport.id(exception.getAssignedEmployeeId()));
        vo.setResolution(exception.getResolution());
        vo.setResolvedBy(ExpenseFinanceSupport.id(exception.getResolvedBy()));
        vo.setResolvedAt(ExpenseFinanceSupport.dateTime(exception.getResolvedAt()));
        vo.setCreatedAt(ExpenseFinanceSupport.dateTime(exception.getCreatedAt()));
        vo.setUpdatedAt(ExpenseFinanceSupport.dateTime(exception.getUpdatedAt()));
        return vo;
    }
}
