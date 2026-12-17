package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会议服务申请写事务（gad_meeting_service_request / gad_meeting_service_request_line）：
 * 主档写 + 明细整单替换 + 状态机 CAS + 状态审计 + 幂等键同事务。
 *
 * <p>表无 data_version 列，状态流转与编辑使用 {@code id + company_id + status = 当前状态} 作为 CAS 条件，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT；
 * 驳回/取消原因 DDL 无独立列，仅写入状态审计日志（gad_status_log）。
 */
@Service
public class MeetingServiceRequestTxService {

    static final String BIZ = MeetingExecutionConstants.BIZ_SERVICE_REQUEST;

    private static final String REQUEST_LABEL = "GAD会议服务申请";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingServiceRequestMapper requestMapper;

    private final MeetingServiceRequestLineMapper lineMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingServiceRequestTxService(MeetingServiceRequestMapper requestMapper,
                                          MeetingServiceRequestLineMapper lineMapper,
                                          AuditTrail auditTrail,
                                          IdempotencyGuard idempotencyGuard) {
        this.requestMapper = requestMapper;
        this.lineMapper = lineMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingServiceRequest request, List<MeetingServiceRequestLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        request.setStatus(MeetingExecutionConstants.SERVICE_STATUS_DRAFT);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        try {
            requestMapper.insert(request);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("服务申请单号已存在");
        }
        insertLines(request.getId(), lines, now);
        auditTrail.logStatus(request.getCompanyId(), BIZ, request.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.ACTION_CREATE, operator,
                truncate(MeetingExecutionSupport.defaultIfBlank(request.getServiceDescription(),
                        MeetingExecutionConstants.DEFAULT_CREATE_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, request.getId(),
                request.getCompanyId(), operator.getOperatorId());
        return request.getId();
    }

    // ------------------------------------------------------------ 编辑（仅草稿）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingServiceRequest current, MeetingServiceRequest patch,
                       List<MeetingServiceRequestLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getMeetingId, patch.getMeetingId())
                .set(MeetingServiceRequest::getServiceType, patch.getServiceType())
                .set(MeetingServiceRequest::getRequestedBy, patch.getRequestedBy())
                .set(MeetingServiceRequest::getRequiredAt, patch.getRequiredAt())
                .set(MeetingServiceRequest::getServiceLocationId, patch.getServiceLocationId())
                .set(MeetingServiceRequest::getServiceDescription, patch.getServiceDescription())
                .set(MeetingServiceRequest::getEstimatedCost, patch.getEstimatedCost())
                .set(MeetingServiceRequest::getCurrencyCode, patch.getCurrencyCode())
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        // 明细整单替换（仅 DRAFT 可达此处）
        lineMapper.delete(Wrappers.<MeetingServiceRequestLine>lambdaQuery()
                .eq(MeetingServiceRequestLine::getRequestId, current.getId()));
        insertLines(current.getId(), lines, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.ACTION_UPDATE, operator, "编辑会议服务申请");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交 DRAFT → SUBMITTED

    @Transactional(rollbackFor = Exception.class)
    public void submit(MeetingServiceRequest current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.ACTION_SUBMIT, operator,
                MeetingExecutionConstants.DEFAULT_SUBMIT_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认 SUBMITTED → CONFIRMED

    @Transactional(rollbackFor = Exception.class)
    public void confirm(MeetingServiceRequest current, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_CONFIRMED)
                .set(MeetingServiceRequest::getConfirmedBy, operator.getOperatorId())
                .set(MeetingServiceRequest::getConfirmedAt, now)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.SERVICE_STATUS_CONFIRMED,
                MeetingExecutionConstants.ACTION_CONFIRM, operator,
                MeetingExecutionConstants.DEFAULT_CONFIRM_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 驳回 SUBMITTED → REJECTED（原因仅入状态日志）

    @Transactional(rollbackFor = Exception.class)
    public void reject(MeetingServiceRequest current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_REJECTED)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.SERVICE_STATUS_REJECTED,
                MeetingExecutionConstants.ACTION_REJECT, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 指派 CONFIRMED/REJECTED/PROCESSING → PROCESSING

    @Transactional(rollbackFor = Exception.class)
    public void assign(MeetingServiceRequest current, Long assignedTo, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING)
                .set(MeetingServiceRequest::getAssignedTo, assignedTo)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        String defaultReason = "指派服务执行责任人：" + assignedTo;
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_ASSIGN, operator,
                truncate(MeetingExecutionSupport.defaultIfBlank(reason, defaultReason,
                        STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 开始处理 CONFIRMED/REJECTED → PROCESSING

    @Transactional(rollbackFor = Exception.class)
    public void process(MeetingServiceRequest current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_PROCESS, operator,
                truncate(MeetingExecutionSupport.defaultIfBlank(reason,
                        MeetingExecutionConstants.DEFAULT_PROCESS_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成 PROCESSING → COMPLETED

    @Transactional(rollbackFor = Exception.class)
    public void complete(MeetingServiceRequest current, String resultDescription, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_COMPLETED)
                .set(MeetingServiceRequest::getCompletedAt, now)
                .set(MeetingServiceRequest::getResultDescription, resultDescription)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.SERVICE_STATUS_COMPLETED,
                MeetingExecutionConstants.ACTION_COMPLETE, operator, truncate(resultDescription));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消（DRAFT/SUBMITTED/CONFIRMED/PROCESSING）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingServiceRequest current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<MeetingServiceRequest>lambdaUpdate()
                .set(MeetingServiceRequest::getStatus, MeetingExecutionConstants.SERVICE_STATUS_CANCELLED)
                .set(MeetingServiceRequest::getUpdatedAt, now)
                .eq(MeetingServiceRequest::getId, current.getId())
                .eq(MeetingServiceRequest::getCompanyId, current.getCompanyId())
                .eq(MeetingServiceRequest::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, REQUEST_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingExecutionConstants.SERVICE_STATUS_CANCELLED,
                MeetingExecutionConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private void insertLines(Long requestId, List<MeetingServiceRequestLine> lines, LocalDateTime now) {
        if (lines == null) {
            return;
        }
        List<MeetingServiceRequestLine> snapshot = new ArrayList<>(lines);
        for (MeetingServiceRequestLine line : snapshot) {
            line.setId(null);
            line.setRequestId(requestId);
            line.setCreatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("服务申请明细行号重复：" + line.getLineNo());
            }
        }
    }

    private static String truncate(String value) {
        return MeetingExecutionSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
