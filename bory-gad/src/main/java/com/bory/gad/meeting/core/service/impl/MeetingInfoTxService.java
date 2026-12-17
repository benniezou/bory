package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 正式会议主档写事务（gad_meeting）：主档写 + data_version CAS + 状态审计 + 幂等键同事务。
 *
 * <p>所有状态流转与编辑均带 {@code AND data_version = expectedVersion AND status = current.status} 条件，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT；成功后 data_version + 1。
 */
@Service
public class MeetingInfoTxService {

    private static final String MEETING_LABEL = "正式会议";

    private static final String BIZ = MeetingCoreConstants.BIZ_MEETING;

    private final MeetingInfoMapper meetingInfoMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingInfoTxService(MeetingInfoMapper meetingInfoMapper,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.meetingInfoMapper = meetingInfoMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingInfo meeting, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        meeting.setStatus(MeetingCoreConstants.MEETING_STATUS_PLANNED);
        meeting.setDataVersion(1);
        meeting.setCreatedBy(operator.getOperatorId());
        meeting.setCreatedAt(now);
        meeting.setUpdatedBy(operator.getOperatorId());
        meeting.setUpdatedAt(now);
        try {
            meetingInfoMapper.insert(meeting);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议编号已存在");
        }
        String reason = MeetingCoreSupport.defaultIfBlank(meeting.getRemark(),
                MeetingCoreConstants.DEFAULT_MEETING_CREATE_REASON,
                MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN);
        auditTrail.logStatus(meeting.getCompanyId(), BIZ, meeting.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.ACTION_CREATE,
                operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, meeting.getId(),
                meeting.getCompanyId(), operator.getOperatorId());
        return meeting.getId();
    }

    // ------------------------------------------------------------ 编辑（仅计划态）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingInfo current, MeetingInfo patch, int expectedVersion,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getMeetingSubject, patch.getMeetingSubject())
                .set(MeetingInfo::getMeetingType, patch.getMeetingType())
                .set(MeetingInfo::getMeetingMode, patch.getMeetingMode())
                .set(MeetingInfo::getOrganizerId, patch.getOrganizerId())
                .set(MeetingInfo::getOrganizerDeptId, patch.getOrganizerDeptId())
                .set(MeetingInfo::getHostEmployeeId, patch.getHostEmployeeId())
                .set(MeetingInfo::getSecretaryEmployeeId, patch.getSecretaryEmployeeId())
                .set(MeetingInfo::getPlannedStartAt, patch.getPlannedStartAt())
                .set(MeetingInfo::getPlannedEndAt, patch.getPlannedEndAt())
                .set(MeetingInfo::getOnlinePlatform, patch.getOnlinePlatform())
                .set(MeetingInfo::getOnlineMeetingUrl, patch.getOnlineMeetingUrl())
                .set(MeetingInfo::getMeetingPassword, patch.getMeetingPassword())
                .set(MeetingInfo::getAgenda, patch.getAgenda())
                .set(MeetingInfo::getAttendeeCount, patch.getAttendeeCount())
                .set(MeetingInfo::getRemark, patch.getRemark())
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), MeetingCoreConstants.ACTION_UPDATE,
                operator, "编辑正式会议");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 就绪 PLANNED → READY

    @Transactional(rollbackFor = Exception.class)
    public void markReady(MeetingInfo current, int expectedVersion, String reason,
                          OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingCoreConstants.MEETING_STATUS_READY)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingCoreConstants.MEETING_STATUS_READY,
                MeetingCoreConstants.ACTION_READY, operator,
                MeetingCoreSupport.truncate(reason, MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 延期 PLANNED/READY → POSTPONED

    @Transactional(rollbackFor = Exception.class)
    public void postpone(MeetingInfo current, int expectedVersion, String postponeReason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingCoreConstants.MEETING_STATUS_POSTPONED)
                .set(MeetingInfo::getPostponeReason, postponeReason)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingCoreConstants.MEETING_STATUS_POSTPONED,
                MeetingCoreConstants.ACTION_POSTPONE, operator,
                MeetingCoreSupport.truncate(postponeReason, MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 改期 POSTPONED → PLANNED

    @Transactional(rollbackFor = Exception.class)
    public void reschedule(MeetingInfo current, int expectedVersion,
                           LocalDateTime plannedStartAt, LocalDateTime plannedEndAt, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingCoreConstants.MEETING_STATUS_PLANNED)
                .set(MeetingInfo::getPlannedStartAt, plannedStartAt)
                .set(MeetingInfo::getPlannedEndAt, plannedEndAt)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingCoreConstants.MEETING_STATUS_PLANNED,
                MeetingCoreConstants.ACTION_RESCHEDULE, operator,
                MeetingCoreSupport.truncate(reason, MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消 PLANNED/READY/POSTPONED → CANCELLED

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingInfo current, int expectedVersion, String cancelReason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = meetingInfoMapper.update(null, Wrappers.<MeetingInfo>lambdaUpdate()
                .set(MeetingInfo::getStatus, MeetingCoreConstants.MEETING_STATUS_CANCELLED)
                .set(MeetingInfo::getCancelReason, cancelReason)
                .set(MeetingInfo::getDataVersion, expectedVersion + 1)
                .set(MeetingInfo::getUpdatedBy, operator.getOperatorId())
                .set(MeetingInfo::getUpdatedAt, now)
                .eq(MeetingInfo::getId, current.getId())
                .eq(MeetingInfo::getCompanyId, current.getCompanyId())
                .eq(MeetingInfo::getStatus, current.getStatus())
                .eq(MeetingInfo::getDataVersion, expectedVersion));
        OptimisticLockUtils.checkUpdated(rows, MEETING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingCoreConstants.MEETING_STATUS_CANCELLED,
                MeetingCoreConstants.ACTION_CANCEL, operator,
                MeetingCoreSupport.truncate(cancelReason, MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
