package com.bory.gad.meeting.execution.service.impl;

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
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionAcceptRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCompleteRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCreateRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionQuery;
import com.bory.gad.meeting.execution.mapper.MeetingServiceExecutionMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.IMeetingServiceExecutionService;
import com.bory.gad.meeting.execution.vo.MeetingServiceExecutionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5D 会议服务执行记录编排（gad_meeting_service_execution）。
 *
 * <p>执行记录表无 company_id 列，公司隔离统一经所属申请 gad_meeting_service_request.company_id 判定：
 * 分页先取同公司申请 ID 集合再做 {@code request_id IN (...)}；详情/写操作经执行记录 → 所属申请双重校验。
 *
 * <p>链路约束：仅 CONFIRMED/PROCESSING 的申请可创建执行记录（申请联动为 PROCESSING 并补齐 assigned_to）；
 * 完成执行记录需申请为 PROCESSING 且执行记录未完成；验收仅 PENDING 且已完成，验收人不得为执行人；
 * 验收驳回时申请 COMPLETED → PROCESSING 重开并允许重新创建执行记录返工。
 */
@Service
public class MeetingServiceExecutionServiceImpl implements IMeetingServiceExecutionService {

    private static final String BIZ = MeetingExecutionConstants.BIZ_SERVICE_EXECUTION;

    private final MeetingServiceExecutionTxService txService;

    private final MeetingServiceExecutionMapper executionMapper;

    private final MeetingServiceRequestMapper requestMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingServiceExecutionServiceImpl(MeetingServiceExecutionTxService txService,
                                              MeetingServiceExecutionMapper executionMapper,
                                              MeetingServiceRequestMapper requestMapper,
                                              BusinessNumberGenerator numberGenerator,
                                              IdempotencyGuard idempotencyGuard,
                                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.executionMapper = executionMapper;
        this.requestMapper = requestMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingServiceExecutionVO> page(MeetingServiceExecutionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingExecutionSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Long requestId = MeetingExecutionSupport.optionalId(query.getRequestId(), "服务申请ID");
        Long executorId = MeetingExecutionSupport.optionalId(query.getExecutorId(), "执行人ID");
        String acceptanceStatus = MeetingExecutionSupport.normalizeOptional(query.getAcceptanceStatus(),
                MeetingExecutionConstants.ACCEPTANCE_STATUSES, "验收状态", null);
        String executionNo = MeetingExecutionSupport.textOrNull(query.getExecutionNo(),
                MeetingExecutionConstants.NUMBER_MAX_LEN, "执行记录编号");
        List<MeetingServiceRequest> companyRequests = requestMapper.selectList(
                Wrappers.<MeetingServiceRequest>lambdaQuery()
                        .select(MeetingServiceRequest::getId)
                        .eq(MeetingServiceRequest::getCompanyId, companyId));
        List<Long> requestIds = companyRequests == null ? new ArrayList<>()
                : companyRequests.stream().map(MeetingServiceRequest::getId).collect(Collectors.toList());
        if (requestIds.isEmpty() || (requestId != null && !requestIds.contains(requestId))) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingServiceExecution> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingServiceExecution>lambdaQuery()
                .in(MeetingServiceExecution::getRequestId, requestIds)
                .eq(requestId != null, MeetingServiceExecution::getRequestId, requestId)
                .eq(executionNo != null, MeetingServiceExecution::getExecutionNo, executionNo)
                .eq(executorId != null, MeetingServiceExecution::getExecutorId, executorId)
                .eq(acceptanceStatus != null, MeetingServiceExecution::getAcceptanceStatus, acceptanceStatus)
                .orderByDesc(MeetingServiceExecution::getCreatedAt)
                .orderByDesc(MeetingServiceExecution::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(MeetingServiceExecution::getExecutionNo, query.getKeyword().trim());
        }
        IPage<MeetingServiceExecution> source = executionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingServiceExecutionVO> result =
                new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingServiceExecutionVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 创建执行记录

    @Override
    public String create(MeetingServiceExecutionCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingExecutionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long requestId = MeetingExecutionSupport.requireId(request.getRequestId(), "服务申请ID");
        MeetingExecutionSupport.rejectManualNumber(request.getExecutionNo(), "执行记录编号");
        Long executorId = request.getExecutorId() == null
                ? operator.getOperatorId()
                : MeetingExecutionSupport.requireId(request.getExecutorId(), "执行人");
        LocalDateTime startedAt = request.getStartedAt();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_CREATE, companyId, requestId,
                MeetingExecutionSupport.str(executorId), MeetingExecutionSupport.fp(startedAt),
                null, null, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingServiceRequest serviceRequest = requireAccessibleRequest(companyId, requestId);
        requireRequestStatus(serviceRequest.getStatus(),
                MeetingExecutionConstants.EXECUTION_CREATABLE_REQUEST_STATUSES, "创建执行记录");
        String executionNo = numberGenerator.next(
                MeetingExecutionConstants.NUMBER_SERVICE_EXECUTION, null);
        if (!StringUtils.hasText(executionNo)) {
            throw new ServiceException("服务执行记录编号生成失败");
        }
        MeetingServiceExecution execution = new MeetingServiceExecution();
        execution.setRequestId(serviceRequest.getId());
        execution.setExecutionNo(executionNo.trim());
        execution.setExecutorId(executorId);
        execution.setStartedAt(startedAt);
        return String.valueOf(txService.create(serviceRequest, execution, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 完成执行记录

    @Override
    public void complete(Long companyId, Long id, MeetingServiceExecutionCompleteRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long executionId = ValueFormats.requireId(id, "服务执行记录ID");
        String executionResult = MeetingExecutionSupport.requireText(
                MeetingExecutionSupport.firstNonBlank(request.getExecutionResult(), request.getResultDescription()),
                "执行结果", MeetingExecutionConstants.RESULT_MAX_LEN);
        BigDecimal actualCost = MeetingExecutionSupport.optionalNotNegative(request.getActualCost(), "实际费用");
        String currencyCode = MeetingExecutionSupport.textOrNull(request.getCurrencyCode(),
                MeetingExecutionConstants.CURRENCY_MAX_LEN, "币种");
        LocalDateTime completedAt = request.getCompletedAt();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_EXECUTE_COMPLETE,
                resolvedCompanyId, executionId, null, MeetingExecutionSupport.fp(completedAt),
                executionResult, ValueFormats.decimal(actualCost), currencyCode, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceExecution execution = requireAccessible(resolvedCompanyId, executionId);
        MeetingServiceRequest serviceRequest = requireAccessibleRequest(resolvedCompanyId,
                execution.getRequestId());
        if (execution.getCompletedAt() != null) {
            throw new ServiceException("执行记录已完成，不允许重复完成");
        }
        requireRequestStatus(serviceRequest.getStatus(),
                MeetingExecutionConstants.EXECUTION_COMPLETABLE_REQUEST_STATUSES, "完成执行记录");
        LocalDateTime effectiveCompletedAt = completedAt == null ? LocalDateTime.now() : completedAt;
        txService.complete(serviceRequest, execution, executionResult, actualCost, currencyCode,
                effectiveCompletedAt, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 验收（通过 / 驳回重开）

    @Override
    public void accept(Long companyId, Long id, MeetingServiceExecutionAcceptRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(
                companyId != null ? companyId : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long executionId = ValueFormats.requireId(id, "服务执行记录ID");
        String decision = MeetingExecutionSupport.normalizeRequired(request.getAcceptanceStatus(),
                MeetingExecutionConstants.ACCEPTANCE_DECISIONS, "验收结论");
        String reason = MeetingExecutionSupport.textOrNull(request.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "验收说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_ACCEPT,
                resolvedCompanyId, executionId, null, null, null, null, null, decision + "|" + reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceExecution execution = requireAccessible(resolvedCompanyId, executionId);
        if (!MeetingExecutionConstants.EXECUTION_ACCEPTABLE_ACCEPTANCE_STATUSES
                .contains(execution.getAcceptanceStatus())) {
            throw new ServiceException("仅待验收状态的执行记录允许验收，当前状态："
                    + execution.getAcceptanceStatus());
        }
        if (execution.getCompletedAt() == null) {
            throw new ServiceException("执行记录尚未完成，不允许验收");
        }
        if (operator.getOperatorId().equals(execution.getExecutorId())) {
            throw new ServiceException("验收人不得为执行人");
        }
        MeetingServiceRequest serviceRequest = requireAccessibleRequest(resolvedCompanyId,
                execution.getRequestId());
        if (MeetingExecutionConstants.ACCEPTANCE_REJECTED.equals(decision)
                && !MeetingExecutionConstants.SERVICE_STATUS_COMPLETED.equals(serviceRequest.getStatus())) {
            throw new ServiceException("会议服务申请当前状态不允许验收驳回重开："
                    + serviceRequest.getStatus());
        }
        txService.accept(resolvedCompanyId, serviceRequest, execution, decision, reason, operator,
                key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingServiceExecution requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        Long executionId = ValueFormats.requireId(id, "服务执行记录ID");
        MeetingServiceExecution execution = executionMapper.selectById(executionId);
        if (execution == null) {
            throw new ServiceException("服务执行记录不存在或无权访问");
        }
        MeetingServiceRequest request = requestMapper.selectById(execution.getRequestId());
        if (request == null || !resolvedCompanyId.equals(request.getCompanyId())) {
            throw new ServiceException("服务执行记录不存在或无权访问");
        }
        return execution;
    }

    private MeetingServiceRequest requireAccessibleRequest(Long companyId, Long requestId) {
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        Long resolvedRequestId = ValueFormats.requireId(requestId, "服务申请ID");
        MeetingServiceRequest request = requestMapper.selectById(resolvedRequestId);
        if (request == null || !resolvedCompanyId.equals(request.getCompanyId())) {
            throw new ServiceException("会议服务申请不存在或无权访问");
        }
        return request;
    }

    private static void requireRequestStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议服务申请当前状态不允许" + action + "：" + status);
        }
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long targetId,
                                        String executorId, String startedAt, String executionResult,
                                        String actualCost, String currencyCode, String extra) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(targetId));
        parts.add(executorId);
        parts.add(startedAt);
        parts.add(executionResult);
        parts.add(actualCost);
        parts.add(currencyCode);
        parts.add(extra);
        return RequestFingerprint.of(parts);
    }

    private MeetingServiceExecutionVO toVO(MeetingServiceExecution entity) {
        MeetingServiceExecutionVO vo = new MeetingServiceExecutionVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setRequestId(ValueFormats.id(entity.getRequestId()));
        vo.setExecutionNo(entity.getExecutionNo());
        vo.setExecutorId(ValueFormats.id(entity.getExecutorId()));
        vo.setStartedAt(ValueFormats.dateTime(entity.getStartedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(entity.getCompletedAt()));
        vo.setExecutionResult(entity.getExecutionResult());
        vo.setAcceptanceStatus(entity.getAcceptanceStatus());
        vo.setAcceptedBy(ValueFormats.id(entity.getAcceptedBy()));
        vo.setAcceptedAt(ValueFormats.dateTime(entity.getAcceptedAt()));
        vo.setActualCost(ValueFormats.decimal(entity.getActualCost()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        return vo;
    }
}
