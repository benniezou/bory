package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionTrackingMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会议决议事项写事务（gad_meeting_resolution / gad_meeting_resolution_tracking）：
 * 主档 CAS 流转 + 进度跟踪同事务追加（05.7 #7 决议为任务跟踪，不等同审批流）+ 状态审计 + 幂等键同事务。
 *
 * <p>表无 data_version 列：以 {@code id + company_id + status = 当前状态} 作为 CAS 条件，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT；
 * 跟踪记录先插入、主档 CAS 失败时整体回滚（不产生孤立跟踪行）。
 */
@Service
public class MeetingResolutionTxService {

    static final String BIZ = MeetingMinutesConstants.BIZ_RESOLUTION;

    private static final String RESOLUTION_LABEL = "GAD会议决议事项";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN;

    private static final BigDecimal FULL_PROGRESS = new BigDecimal("100");

    private final MeetingResolutionMapper resolutionMapper;

    private final MeetingResolutionTrackingMapper trackingMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingResolutionTxService(MeetingResolutionMapper resolutionMapper,
                                      MeetingResolutionTrackingMapper trackingMapper,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.resolutionMapper = resolutionMapper;
        this.trackingMapper = trackingMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建 OPEN / 进度 0

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingResolution entity, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN);
        entity.setProgressPercent(BigDecimal.ZERO);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        try {
            resolutionMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("决议编号已存在");
        }
        auditTrail.logStatus(entity.getCompanyId(), BIZ, entity.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                MeetingMinutesConstants.ACTION_CREATE, operator,
                truncate(MinutesSupport.defaultIfBlank(entity.getResolutionTitle(),
                        MeetingMinutesConstants.DEFAULT_RESOLUTION_CREATE_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, entity.getId(),
                entity.getCompanyId(), operator.getOperatorId());
        return entity.getId();
    }

    // ------------------------------------------------------------ 编辑（OPEN/IN_PROGRESS/OVERDUE）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingResolution current, MeetingResolution patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = resolutionMapper.update(null, Wrappers.<MeetingResolution>lambdaUpdate()
                .set(MeetingResolution::getMinutesId, patch.getMinutesId())
                .set(MeetingResolution::getResolutionTitle, patch.getResolutionTitle())
                .set(MeetingResolution::getResolutionContent, patch.getResolutionContent())
                .set(MeetingResolution::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(MeetingResolution::getResponsibleDeptId, patch.getResponsibleDeptId())
                .set(MeetingResolution::getPlannedStartDate, patch.getPlannedStartDate())
                .set(MeetingResolution::getDueDate, patch.getDueDate())
                .set(MeetingResolution::getPriority, patch.getPriority())
                .set(MeetingResolution::getUpdatedAt, now)
                .eq(MeetingResolution::getId, current.getId())
                .eq(MeetingResolution::getCompanyId, current.getCompanyId())
                .eq(MeetingResolution::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOLUTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(),
                MeetingMinutesConstants.ACTION_UPDATE, operator,
                MeetingMinutesConstants.DEFAULT_RESOLUTION_UPDATE_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 进度跟踪（同事务追加跟踪行 + 同步主档）

    @Transactional(rollbackFor = Exception.class)
    public void track(MeetingResolution current, MeetingResolutionTracking tracking,
                      BigDecimal newProgress, String newStatus, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        tracking.setResolutionId(current.getId());
        tracking.setOperatorId(operator.getOperatorId());
        tracking.setOperatedAt(now);
        tracking.setCreatedAt(now);
        trackingMapper.insert(tracking);
        int rows = resolutionMapper.update(null, Wrappers.<MeetingResolution>lambdaUpdate()
                .set(MeetingResolution::getProgressPercent, newProgress)
                .set(MeetingResolution::getStatus, newStatus)
                .set(MeetingResolution::getUpdatedAt, now)
                .eq(MeetingResolution::getId, current.getId())
                .eq(MeetingResolution::getCompanyId, current.getCompanyId())
                .eq(MeetingResolution::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOLUTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), newStatus,
                MeetingMinutesConstants.ACTION_TRACK, operator,
                truncate(MinutesSupport.defaultIfBlank(tracking.getProgressNote(),
                        MeetingMinutesConstants.DEFAULT_RESOLUTION_TRACK_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成确认（同事务追加 100% 跟踪行 + 主档完成字段）

    @Transactional(rollbackFor = Exception.class)
    public void complete(MeetingResolution current, String completionNote, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        MeetingResolutionTracking tracking = new MeetingResolutionTracking();
        tracking.setResolutionId(current.getId());
        tracking.setProgressPercent(FULL_PROGRESS);
        tracking.setProgressNote(completionNote);
        tracking.setOperatorId(operator.getOperatorId());
        tracking.setOperatedAt(now);
        tracking.setCreatedAt(now);
        trackingMapper.insert(tracking);
        int rows = resolutionMapper.update(null, Wrappers.<MeetingResolution>lambdaUpdate()
                .set(MeetingResolution::getStatus, MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED)
                .set(MeetingResolution::getProgressPercent, FULL_PROGRESS)
                .set(MeetingResolution::getCompletionNote, completionNote)
                .set(MeetingResolution::getCompletedAt, now)
                .set(MeetingResolution::getConfirmedBy, operator.getOperatorId())
                .set(MeetingResolution::getConfirmedAt, now)
                .set(MeetingResolution::getUpdatedAt, now)
                .eq(MeetingResolution::getId, current.getId())
                .eq(MeetingResolution::getCompanyId, current.getCompanyId())
                .eq(MeetingResolution::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOLUTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED,
                MeetingMinutesConstants.ACTION_COMPLETE, operator, truncate(completionNote));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 标记逾期 OPEN/IN_PROGRESS → OVERDUE

    @Transactional(rollbackFor = Exception.class)
    public void overdue(MeetingResolution current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = resolutionMapper.update(null, Wrappers.<MeetingResolution>lambdaUpdate()
                .set(MeetingResolution::getStatus, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE)
                .set(MeetingResolution::getUpdatedAt, now)
                .eq(MeetingResolution::getId, current.getId())
                .eq(MeetingResolution::getCompanyId, current.getCompanyId())
                .eq(MeetingResolution::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOLUTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                MeetingMinutesConstants.ACTION_OVERDUE, operator,
                truncate(MinutesSupport.defaultIfBlank(reason,
                        MeetingMinutesConstants.DEFAULT_RESOLUTION_OVERDUE_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消 OPEN/IN_PROGRESS/OVERDUE → CANCELLED

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingResolution current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = resolutionMapper.update(null, Wrappers.<MeetingResolution>lambdaUpdate()
                .set(MeetingResolution::getStatus, MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED)
                .set(MeetingResolution::getUpdatedAt, now)
                .eq(MeetingResolution::getId, current.getId())
                .eq(MeetingResolution::getCompanyId, current.getCompanyId())
                .eq(MeetingResolution::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOLUTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED,
                MeetingMinutesConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        return MinutesSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
