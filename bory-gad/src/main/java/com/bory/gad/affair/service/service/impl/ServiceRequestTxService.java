package com.bory.gad.affair.service.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.gad.affair.service.constants.ServiceRequestConstants;
import com.bory.gad.affair.service.domain.ServiceEvaluation;
import com.bory.gad.affair.service.domain.ServiceHandlingRecord;
import com.bory.gad.affair.service.domain.ServiceRequest;
import com.bory.gad.affair.service.domain.ServiceRequestLine;
import com.bory.gad.affair.service.mapper.ServiceEvaluationMapper;
import com.bory.gad.affair.service.mapper.ServiceHandlingRecordMapper;
import com.bory.gad.affair.service.mapper.ServiceRequestLineMapper;
import com.bory.gad.affair.service.mapper.ServiceRequestMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 行政服务申请写事务。
 *
 * <p>申请主档、申请明细、处理记录、评价、状态/审核留痕与幂等键同事务落库；
 * 所有状态流转均以 request_status CAS + version 递增保证并发安全，失败整体回滚并释放幂等键。
 */
@Service
public class ServiceRequestTxService {

    static final String BIZ = ServiceRequestConstants.BIZ_TYPE;

    private static final String LABEL = "行政服务申请";

    private static final String LABEL_LINE = "行政服务申请明细";

    /** gad_status_log.reason 为 VARCHAR(500)，超长原因截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ServiceRequestMapper requestMapper;

    private final ServiceRequestLineMapper lineMapper;

    private final ServiceHandlingRecordMapper handlingRecordMapper;

    private final ServiceEvaluationMapper evaluationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ServiceRequestTxService(ServiceRequestMapper requestMapper, ServiceRequestLineMapper lineMapper,
                                   ServiceHandlingRecordMapper handlingRecordMapper,
                                   ServiceEvaluationMapper evaluationMapper, AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.requestMapper = requestMapper;
        this.lineMapper = lineMapper;
        this.handlingRecordMapper = handlingRecordMapper;
        this.evaluationMapper = evaluationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ServiceRequest request, List<ServiceRequestLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        request.setVersion(0);
        request.setCreatedBy(operator.getOperatorId());
        request.setCreatedAt(now);
        request.setUpdatedBy(operator.getOperatorId());
        request.setUpdatedAt(now);
        requestMapper.insert(request);
        insertLines(request.getId(), lines, now);
        auditTrail.logStatus(request.getCompanyId(), BIZ, request.getId(), StatusLog.DIM_BUSINESS,
                null, ServiceRequestConstants.STATUS_DRAFT, ServiceRequestConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, request.getId(), request.getCompanyId(),
                operator.getOperatorId());
        return request.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, ServiceRequest current, ServiceRequest patch,
                            List<ServiceRequestLine> lines, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = requestMapper.update(null, Wrappers.<ServiceRequest>lambdaUpdate()
                .set(ServiceRequest::getSiteId, patch.getSiteId())
                .set(ServiceRequest::getServiceItemId, patch.getServiceItemId())
                .set(ServiceRequest::getServiceCodeSnapshot, patch.getServiceCodeSnapshot())
                .set(ServiceRequest::getServiceNameSnapshot, patch.getServiceNameSnapshot())
                .set(ServiceRequest::getDepartmentId, patch.getDepartmentId())
                .set(ServiceRequest::getDepartmentName, patch.getDepartmentName())
                .set(ServiceRequest::getContactMobile, patch.getContactMobile())
                .set(ServiceRequest::getRequestTitle, patch.getRequestTitle())
                .set(ServiceRequest::getRequestDescription, patch.getRequestDescription())
                .set(ServiceRequest::getPriority, patch.getPriority())
                .set(ServiceRequest::getRequestedAt, patch.getRequestedAt())
                .set(ServiceRequest::getExpectedCompleteAt, patch.getExpectedCompleteAt())
                .set(ServiceRequest::getLocationId, patch.getLocationId())
                .set(ServiceRequest::getLocationSnapshot, patch.getLocationSnapshot())
                .set(ServiceRequest::getRemark, patch.getRemark())
                .set(ServiceRequest::getVersion, patch.getVersion())
                .set(ServiceRequest::getUpdatedBy, patch.getUpdatedBy())
                .set(ServiceRequest::getUpdatedAt, now)
                .eq(ServiceRequest::getId, current.getId())
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(ServiceRequest::getRequestStatus, ServiceRequestConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<ServiceRequestLine>lambdaQuery()
                .eq(ServiceRequestLine::getRequestId, current.getId()));
        insertLines(current.getId(), lines, now);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ServiceRequestConstants.STATUS_DRAFT, ServiceRequestConstants.STATUS_DRAFT,
                ServiceRequestConstants.ACTION_EDIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /** 单一状态流转（提交/撤回/取消/确认完成），满足 CAS + 审计 + 幂等。 */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, ServiceRequest patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requestMapper.update(patch, Wrappers.<ServiceRequest>lambdaUpdate()
                .eq(ServiceRequest::getId, id)
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(ServiceRequest::getRequestStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getRequestStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 受理/驳回：主档 CAS + 明细状态批量更新 + 处理记录 + 业务/审核留痕 + 幂等。 */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long companyId, Long id, String requestNo, String fromStatus, ServiceRequest patch,
                       String lineFromStatus, String lineToStatus, ServiceHandlingRecord record,
                       String actionCode, String reviewFrom, String reviewTo, String reviewComment,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requestMapper.update(patch, Wrappers.<ServiceRequest>lambdaUpdate()
                .eq(ServiceRequest::getId, id)
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(ServiceRequest::getRequestStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        ServiceRequestLine linePatch = new ServiceRequestLine();
        linePatch.setLineStatus(lineToStatus);
        linePatch.setUpdatedAt(now);
        int lineRows = lineMapper.update(linePatch, Wrappers.<ServiceRequestLine>lambdaUpdate()
                .eq(ServiceRequestLine::getRequestId, id)
                .eq(ServiceRequestLine::getLineStatus, lineFromStatus));
        OptimisticLockUtils.checkUpdated(lineRows, LABEL_LINE);
        insertHandling(companyId, id, record, now);
        String auditReason = truncate(reviewComment);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getRequestStatus(), actionCode, operator, auditReason);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                reviewFrom, reviewTo, actionCode, operator, auditReason);
        auditTrail.logReview(companyId, BIZ, id, requestNo, actionCode, fromStatus, patch.getRequestStatus(),
                operator, reviewComment, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 处理动作（指派/转交/处理/等待/完成）：主档 CAS + 处理记录 + 可选明细完成 + 审计 + 幂等。 */
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long companyId, Long id, String fromStatus, ServiceRequest patch,
                       ServiceHandlingRecord record, boolean completeLines, String resultDescription,
                       String actionCode, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = requestMapper.update(patch, Wrappers.<ServiceRequest>lambdaUpdate()
                .eq(ServiceRequest::getId, id)
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(ServiceRequest::getRequestStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        insertHandling(companyId, id, record, now);
        if (completeLines) {
            var lineUpdate = Wrappers.<ServiceRequestLine>lambdaUpdate()
                    .set(ServiceRequestLine::getLineStatus, ServiceRequestConstants.LINE_STATUS_COMPLETED)
                    .set(ServiceRequestLine::getUpdatedAt, now)
                    .eq(ServiceRequestLine::getRequestId, id)
                    .in(ServiceRequestLine::getLineStatus, ServiceRequestConstants.LINE_STATUS_PENDING,
                            ServiceRequestConstants.LINE_STATUS_ACCEPTED,
                            ServiceRequestConstants.LINE_STATUS_COMPLETED);
            if (resultDescription != null) {
                lineUpdate.set(ServiceRequestLine::getResultDescription, resultDescription);
            }
            lineMapper.update(null, lineUpdate);
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getRequestStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 退回重开：WAITING_CONFIRM → PROCESSING，清空确认人/确认时间/完成时间，记录 REOPEN。 */
    @Transactional(rollbackFor = Exception.class)
    public void reopen(Long companyId, Long id, ServiceRequest patch, ServiceHandlingRecord record, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requestMapper.update(null, Wrappers.<ServiceRequest>lambdaUpdate()
                .set(ServiceRequest::getRequestStatus, ServiceRequestConstants.STATUS_PROCESSING)
                .set(ServiceRequest::getConfirmedBy, null)
                .set(ServiceRequest::getConfirmedAt, null)
                .set(ServiceRequest::getCompletedAt, null)
                .set(ServiceRequest::getVersion, patch.getVersion())
                .set(ServiceRequest::getUpdatedBy, patch.getUpdatedBy())
                .set(ServiceRequest::getUpdatedAt, patch.getUpdatedAt())
                .eq(ServiceRequest::getId, id)
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(ServiceRequest::getRequestStatus, ServiceRequestConstants.STATUS_WAITING_CONFIRM));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        insertHandling(companyId, id, record, now);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                ServiceRequestConstants.STATUS_WAITING_CONFIRM, ServiceRequestConstants.STATUS_PROCESSING,
                ServiceRequestConstants.ACTION_REOPEN, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createEvaluation(Long companyId, ServiceEvaluation evaluation, OperatorContext operator,
                                 String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        evaluation.setCompanyId(companyId);
        evaluation.setEvaluatedAt(now);
        evaluation.setCreatedAt(now);
        try {
            evaluationMapper.insert(evaluation);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该申请单已评价");
        }
        auditTrail.logStatus(companyId, BIZ, evaluation.getRequestId(), StatusLog.DIM_BUSINESS,
                ServiceRequestConstants.STATUS_COMPLETED, ServiceRequestConstants.STATUS_COMPLETED,
                ServiceRequestConstants.ACTION_EVALUATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, evaluation.getId(), companyId,
                operator.getOperatorId());
        return evaluation.getId();
    }

    public ServiceRequest selectInCompany(Long companyId, Long id) {
        return requestMapper.selectOne(Wrappers.<ServiceRequest>lambdaQuery()
                .eq(ServiceRequest::getId, id)
                .eq(ServiceRequest::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<ServiceRequestLine> listLines(Long requestId) {
        return lineMapper.selectList(Wrappers.<ServiceRequestLine>lambdaQuery()
                .eq(ServiceRequestLine::getRequestId, requestId)
                .orderByAsc(ServiceRequestLine::getLineNo)
                .orderByAsc(ServiceRequestLine::getId));
    }

    public List<ServiceHandlingRecord> listHandlingRecords(Long requestId) {
        return handlingRecordMapper.selectList(Wrappers.<ServiceHandlingRecord>lambdaQuery()
                .eq(ServiceHandlingRecord::getRequestId, requestId)
                .orderByAsc(ServiceHandlingRecord::getHandledAt)
                .orderByAsc(ServiceHandlingRecord::getId));
    }

    public ServiceHandlingRecord latestHandling(Long requestId) {
        return handlingRecordMapper.selectOne(Wrappers.<ServiceHandlingRecord>lambdaQuery()
                .eq(ServiceHandlingRecord::getRequestId, requestId)
                .orderByDesc(ServiceHandlingRecord::getHandledAt)
                .orderByDesc(ServiceHandlingRecord::getId)
                .last("LIMIT 1"));
    }

    public ServiceEvaluation findEvaluation(Long requestId) {
        return evaluationMapper.selectOne(Wrappers.<ServiceEvaluation>lambdaQuery()
                .eq(ServiceEvaluation::getRequestId, requestId)
                .last("LIMIT 1"));
    }

    private void insertLines(Long requestId, List<ServiceRequestLine> lines, LocalDateTime now) {
        if (lines == null) {
            return;
        }
        for (ServiceRequestLine line : lines) {
            line.setRequestId(requestId);
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
    }

    private void insertHandling(Long companyId, Long requestId, ServiceHandlingRecord record, LocalDateTime now) {
        record.setCompanyId(companyId);
        record.setRequestId(requestId);
        if (record.getHandledAt() == null) {
            record.setHandledAt(now);
        }
        record.setCreatedAt(now);
        handlingRecordMapper.insert(record);
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
