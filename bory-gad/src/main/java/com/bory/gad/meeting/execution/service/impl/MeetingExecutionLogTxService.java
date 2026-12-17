package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import com.bory.gad.meeting.execution.mapper.MeetingExecutionLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议执行日志写事务：联动 5C 正式会议（gad_meeting）以 {@code data_version} CAS 推进状态并登记执行日志。
 *
 * <p>START/PAUSE/RESUME/END/POSTPONE/CANCEL/EXTEND 更新正式会议状态（EXTEND 仅顺延 planned_end_at，状态不变），
 * 条件为 {@code id + company_id + status = 当前状态 + data_version = expectedVersion}，成功后 data_version + 1，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT；
 * 随后插入 gad_meeting_execution_log（before_status/after_status）、写入 gad_status_log（业务类型 GAD_MEETING）
 * 并登记幂等键。EXCEPTION 与通用 record 仅登记日志，不改动正式会议（before_status = after_status = 当前状态）。
 */
@Service
public class MeetingExecutionLogTxService {

    private static final String MEETING_LABEL = "正式会议";

    private static final String BIZ_LOG = MeetingExecutionConstants.BIZ_EXECUTION_LOG;

    private static final String BIZ_MEETING = MeetingExecutionConstants.BIZ_MEETING;

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN;

    private static final String DEFAULT_EXTEND_REASON = "延长会议计划结束时间";

    private final MeetingExecutionLogMapper executionLogMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingExecutionLogTxService(MeetingExecutionLogMapper executionLogMapper,
                                        MeetingInfoMapper meetingInfoMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.executionLogMapper = executionLogMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 开始 READY/PLANNED → IN_PROGRESS

    @Transactional(rollbackFor = Exception.class)
    public Long start(MeetingInfo current, int expectedVersion, LocalDateTime actionAt,
                      LocalDateTime actualStartAt, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS)
                .set(MeetingInfo::getActualStartAt, actualStartAt)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason,
                MeetingExecutionConstants.DEFAULT_START_REASON, STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_START, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS, operator.getOperatorId(),
                effectiveReason, actualStartAt, null, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_START,
                MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 暂停 IN_PROGRESS → PAUSED

    @Transactional(rollbackFor = Exception.class)
    public Long pause(MeetingInfo current, int expectedVersion, LocalDateTime actionAt, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_PAUSED)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason,
                MeetingExecutionConstants.DEFAULT_PAUSE_REASON, STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_PAUSE, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_PAUSED, operator.getOperatorId(),
                effectiveReason, null, null, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_PAUSE,
                MeetingExecutionConstants.MEETING_STATUS_PAUSED, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 恢复 PAUSED → IN_PROGRESS

    @Transactional(rollbackFor = Exception.class)
    public Long resume(MeetingInfo current, int expectedVersion, LocalDateTime actionAt, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason,
                MeetingExecutionConstants.DEFAULT_RESUME_REASON, STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_RESUME, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS, operator.getOperatorId(),
                effectiveReason, null, null, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_RESUME,
                MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 结束 IN_PROGRESS/PAUSED → COMPLETED

    @Transactional(rollbackFor = Exception.class)
    public Long end(MeetingInfo current, int expectedVersion, LocalDateTime actionAt,
                    LocalDateTime actualEndAt, String reason, OperatorContext operator,
                    String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_COMPLETED)
                .set(MeetingInfo::getActualEndAt, actualEndAt)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason,
                MeetingExecutionConstants.DEFAULT_END_REASON, STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_END, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_COMPLETED, operator.getOperatorId(),
                effectiveReason, null, actualEndAt, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_END,
                MeetingExecutionConstants.MEETING_STATUS_COMPLETED, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 延期 PLANNED/READY → POSTPONED

    @Transactional(rollbackFor = Exception.class)
    public Long postpone(MeetingInfo current, int expectedVersion, LocalDateTime actionAt,
                         String reason, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_POSTPONED)
                .set(MeetingInfo::getPostponeReason, reason)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason, "会议延期",
                STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_POSTPONE, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_POSTPONED, operator.getOperatorId(),
                effectiveReason, null, null, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_POSTPONE,
                MeetingExecutionConstants.MEETING_STATUS_POSTPONED, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 取消 PLAN/READY/POSTPONED/IN_PROGRESS/PAUSED → CANCELLED

    @Transactional(rollbackFor = Exception.class)
    public Long cancel(MeetingInfo current, int expectedVersion, LocalDateTime actionAt,
                       String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingExecutionConstants.MEETING_STATUS_CANCELLED)
                .set(MeetingInfo::getCancelReason, reason)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason, "取消会议",
                STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_CANCEL, actionAt,
                MeetingExecutionConstants.MEETING_STATUS_CANCELLED, operator.getOperatorId(),
                effectiveReason, null, null, null, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_CANCEL,
                MeetingExecutionConstants.MEETING_STATUS_CANCELLED, operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 延长（仅顺延 planned_end_at，状态不变）

    @Transactional(rollbackFor = Exception.class)
    public Long extend(MeetingInfo current, int expectedVersion, LocalDateTime actionAt,
                       LocalDateTime newPlannedEndAt, Integer extensionMinutes, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getPlannedEndAt, newPlannedEndAt)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason, DEFAULT_EXTEND_REASON,
                STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, MeetingExecutionConstants.LOG_ACTION_EXTEND, actionAt,
                current.getStatus(), operator.getOperatorId(), effectiveReason,
                null, null, extensionMinutes, now);
        insertLog(log);
        auditLog(current, MeetingExecutionConstants.LOG_ACTION_EXTEND,
                current.getStatus(), operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 仅登记日志（EXCEPTION / 通用 record，不改动会议）

    @Transactional(rollbackFor = Exception.class)
    public Long recordLog(MeetingInfo current, String actionType, LocalDateTime actionAt,
                          String reason, LocalDateTime actualStartAt, LocalDateTime actualEndAt,
                          Integer extensionMinutes, OperatorContext operator,
                          String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String effectiveReason = MeetingExecutionSupport.defaultIfBlank(reason, actionType,
                STATUS_REASON_MAX_LENGTH);
        MeetingExecutionLog log = newLog(current, actionType, actionAt, current.getStatus(),
                operator.getOperatorId(), effectiveReason, actualStartAt, actualEndAt,
                extensionMinutes, now);
        insertLog(log);
        auditLog(current, actionType, current.getStatus(), operator, effectiveReason);
        idempotencyGuard.record(BIZ_LOG, idempotencyKey, fingerprint, log.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 内部

    private static MeetingExecutionLog newLog(MeetingInfo current, String actionType,
                                              LocalDateTime actionAt, String afterStatus,
                                              Long operatorId, String reason,
                                              LocalDateTime actualStartAt, LocalDateTime actualEndAt,
                                              Integer extensionMinutes, LocalDateTime now) {
        MeetingExecutionLog log = new MeetingExecutionLog();
        log.setCompanyId(current.getCompanyId());
        log.setMeetingId(current.getId());
        log.setActionType(actionType);
        log.setActionAt(actionAt);
        log.setBeforeStatus(current.getStatus());
        log.setAfterStatus(afterStatus);
        log.setOperatorId(operatorId);
        log.setReason(reason);
        log.setActualStartAt(actualStartAt);
        log.setActualEndAt(actualEndAt);
        log.setExtensionMinutes(extensionMinutes);
        log.setCreatedAt(now);
        return log;
    }

    private void insertLog(MeetingExecutionLog log) {
        executionLogMapper.insert(log);
    }

    private void auditLog(MeetingInfo current, String actionType, String afterStatus,
                          OperatorContext operator, String reason) {
        auditTrail.logStatus(current.getCompanyId(), BIZ_MEETING, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), afterStatus, actionType, operator,
                MeetingExecutionSupport.truncate(reason, STATUS_REASON_MAX_LENGTH));
    }
}
