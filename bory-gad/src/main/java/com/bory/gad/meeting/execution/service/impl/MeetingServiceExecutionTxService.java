package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.mapper.MeetingServiceExecutionMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会议服务执行记录写事务（gad_meeting_service_execution + 联动 gad_meeting_service_request）：
 * <ul>
 *   <li>创建执行记录：插入执行记录（PENDING）+ 申请 CAS 联动为 PROCESSING 并补齐 assigned_to；</li>
 *   <li>完成执行记录：执行记录 CAS（PENDING 且 completed_at 为空）+ 申请 CAS（PROCESSING → COMPLETED，回填结果）；</li>
 *   <li>验收：执行记录 CAS（PENDING → ACCEPTED/REJECTED），验收驳回时申请 CAS（COMPLETED → PROCESSING）重开并清空完成信息。</li>
 * </ul>
 * 执行记录表无 company_id 列，公司隔离由调用方通过所属申请校验后传入 companyId；
 * 所有 CAS 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT。
 */
@Service
public class MeetingServiceExecutionTxService {

    private static final String EXECUTION_LABEL = "GAD会议服务执行记录";

    private static final String REQUEST_LABEL = "GAD会议服务申请";

    private static final String BIZ_EXECUTION = MeetingExecutionConstants.BIZ_SERVICE_EXECUTION;

    private static final String BIZ_REQUEST = MeetingExecutionConstants.BIZ_SERVICE_REQUEST;

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingServiceExecutionMapper executionMapper;

    private final MeetingServiceRequestMapper requestMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingServiceExecutionTxService(MeetingServiceExecutionMapper executionMapper,
                                            MeetingServiceRequestMapper requestMapper,
                                            AuditTrail auditTrail,
                                            IdempotencyGuard idempotencyGuard) {
        this.executionMapper = executionMapper;
        this.requestMapper = requestMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建执行记录（申请联动为 PROCESSING）

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingServiceRequest request, MeetingServiceExecution execution,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        execution.setAcceptanceStatus(MeetingExecutionConstants.ACCEPTANCE_PENDING);
        if (execution.getStartedAt() == null) {
            execution.setStartedAt(now);
        }
        execution.setCreatedAt(now);
        try {
            executionMapper.insert(execution);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("服务执行记录编号已存在");
        }
        Long assignedTo = request.getAssignedTo() == null
                ? execution.getExecutorId() : request.getAssignedTo();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING)
                .set(MeetingServiceRequest::getAssignedTo, assignedTo)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, request.getId())
                .eq(MeetingServiceRequest::getCompanyId, request.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, request.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        String reason = "创建会议服务执行记录：" + execution.getExecutionNo();
        auditTrail.logStatus(request.getCompanyId(), BIZ_REQUEST, request.getId(), StatusLog.DIM_BUSINESS,
                request.getStatus(), MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_EXECUTE, operator, truncate(reason));
        auditTrail.logStatus(request.getCompanyId(), BIZ_EXECUTION, execution.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACTION_CREATE, operator, truncate(reason));
        idempotencyGuard.record(BIZ_EXECUTION, idempotencyKey, fingerprint, execution.getId(),
                request.getCompanyId(), operator.getOperatorId());
        return execution.getId();
    }

    // ------------------------------------------------------------ 完成执行记录（申请 PROCESSING → COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(MeetingServiceRequest request, MeetingServiceExecution execution,
                         String executionResult, BigDecimal actualCost, String currencyCode,
                         LocalDateTime completedAt, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = executionMapper.update(null, Wrappers.<MeetingServiceExecution>lambdaUpdate()
                .set(MeetingServiceExecution::getCompletedAt, completedAt)
                .set(MeetingServiceExecution::getExecutionResult, executionResult)
                .set(MeetingServiceExecution::getActualCost, actualCost)
                .set(MeetingServiceExecution::getCurrencyCode, currencyCode)
                .eq(MeetingServiceExecution::getId, execution.getId())
                .eq(MeetingServiceExecution::getRequestId, execution.getRequestId())
                .eq(MeetingServiceExecution::getAcceptanceStatus, MeetingExecutionConstants.ACCEPTANCE_PENDING)
                .isNull(MeetingServiceExecution::getCompletedAt));
        OptimisticLockUtils.checkUpdated(rows, EXECUTION_LABEL);
        int requestRows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_COMPLETED)
                .set(MeetingServiceRequest::getCompletedAt, completedAt)
                .set(MeetingServiceRequest::getResultDescription, executionResult)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, request.getId())
                .eq(MeetingServiceRequest::getCompanyId, request.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(requestRows, REQUEST_LABEL);
        auditTrail.logStatus(request.getCompanyId(), BIZ_REQUEST, request.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.SERVICE_STATUS_COMPLETED,
                MeetingExecutionConstants.ACTION_EXECUTE_COMPLETE, operator, truncate(executionResult));
        auditTrail.logStatus(request.getCompanyId(), BIZ_EXECUTION, execution.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACTION_EXECUTE_COMPLETE, operator, truncate(executionResult));
        idempotencyGuard.record(BIZ_EXECUTION, idempotencyKey, fingerprint, execution.getId(),
                request.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 验收（执行记录 PENDING → 决定；驳回时申请 COMPLETED → PROCESSING 重开）

    @Transactional(rollbackFor = Exception.class)
    public void accept(Long companyId, MeetingServiceRequest request, MeetingServiceExecution execution,
                       String decision, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = executionMapper.update(null, Wrappers.<MeetingServiceExecution>lambdaUpdate()
                .set(MeetingServiceExecution::getAcceptanceStatus, decision)
                .set(MeetingServiceExecution::getAcceptedBy, operator.getOperatorId())
                .set(MeetingServiceExecution::getAcceptedAt, now)
                .eq(MeetingServiceExecution::getId, execution.getId())
                .eq(MeetingServiceExecution::getRequestId, execution.getRequestId())
                .eq(MeetingServiceExecution::getAcceptanceStatus, MeetingExecutionConstants.ACCEPTANCE_PENDING)
                .eq(MeetingServiceExecution::getCompletedAt, execution.getCompletedAt()));
        OptimisticLockUtils.checkUpdated(rows, EXECUTION_LABEL);
        String defaultReason = MeetingExecutionConstants.ACCEPTANCE_REJECTED.equals(decision)
                ? MeetingExecutionConstants.DEFAULT_ACCEPT_REJECT_REASON
                : MeetingExecutionConstants.DEFAULT_ACCEPT_REASON;
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason, defaultReason,
                STATUS_REASON_MAX_LENGTH);
        auditTrail.logStatus(companyId, BIZ_EXECUTION, execution.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, decision,
                MeetingExecutionConstants.ACTION_ACCEPT, operator, effectiveReason);
        if (MeetingExecutionConstants.ACCEPTANCE_REJECTED.equals(decision)) {
            if (request == null) {
                throw new ServiceException("验收驳回缺少关联的会议服务申请");
            }
            int requestRows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                    .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING)
                    .set(MeetingServiceRequest::getCompletedAt, null)
                    .set(MeetingServiceRequest::getResultDescription, null)
                    .set(MeetingServiceRequest::getUpdatedAt, now)
                    .eq(MeetingServiceRequest::getId, request.getId())
                    .eq(MeetingServiceRequest::getCompanyId, request.getCompanyId())
                    .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_COMPLETED));
            OptimisticLockUtils.checkUpdated(requestRows, REQUEST_LABEL);
            auditTrail.logStatus(request.getCompanyId(), BIZ_REQUEST, request.getId(), StatusLog.DIM_BUSINESS,
                    MeetingExecutionConstants.SERVICE_STATUS_COMPLETED,
                    MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                    MeetingExecutionConstants.ACTION_ACCEPT_REJECT, operator, effectiveReason);
        }
        idempotencyGuard.record(BIZ_EXECUTION, idempotencyKey, fingerprint, execution.getId(),
                companyId, operator.getOperatorId());
    }

    private static String truncate(String value) {
        return MeetingExecutionSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
