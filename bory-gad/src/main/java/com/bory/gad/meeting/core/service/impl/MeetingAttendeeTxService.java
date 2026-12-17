package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 参会人员写事务（gad_meeting_attendee）：人员写 + 变更历史追加 + 状态审计 + 幂等键同事务。
 *
 * <p>每次新增/移除/角色变更/邀请或出勤状态变更都在同一事务内追加 gad_meeting_attendee_history；
 * 同会议同 INTERNAL employee_id / 同 EXTERNAL visitor_id 重复在事务内应用层校验拒绝
 * （表上仅有普通索引，并发重复提交依赖 Idempotency-Key + 该应用层校验，已在交付报告说明）。
 *
 * <p>参会人员表无 data_version 列：更新/删除以加载时的状态字段作条件（角色/邀请状态/出勤状态等），
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT。
 */
@Service
public class MeetingAttendeeTxService {

    private static final String ATTENDEE_LABEL = "参会人员";

    private static final String BIZ = MeetingCoreConstants.BIZ_ATTENDEE;

    private final MeetingAttendeeMapper attendeeMapper;

    private final MeetingAttendeeHistoryRecorder historyRecorder;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingAttendeeTxService(MeetingAttendeeMapper attendeeMapper,
                                    MeetingAttendeeHistoryRecorder historyRecorder,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.attendeeMapper = attendeeMapper;
        this.historyRecorder = historyRecorder;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新增

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingInfo meeting, MeetingAttendee attendee, String changeReason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (meeting != null && meeting.getStatus() != null
                && MeetingCoreConstants.ATTENDEE_ADD_BLOCKED_MEETING_STATUSES.contains(meeting.getStatus())) {
            throw new ServiceException("正式会议当前状态不允许新增参会人员：" + meeting.getStatus());
        }
        assertNoDuplicate(attendee.getCompanyId(), attendee.getMeetingId(), attendee.getAttendeeType(),
                attendee.getEmployeeId(), attendee.getVisitorId(), null);
        attendee.setInvitationStatus(MeetingCoreConstants.INVITATION_STATUS_PENDING);
        attendee.setAttendanceStatus(MeetingCoreConstants.ATTENDANCE_STATUS_NOT_CHECKED);
        attendee.setCreatedAt(now);
        attendee.setUpdatedAt(now);
        attendeeMapper.insert(attendee);
        historyRecorder.append(attendee.getMeetingId(), attendee.getId(), MeetingCoreConstants.CHANGE_TYPE_ADD,
                null, attendee, changeReason, operator, now);
        auditTrail.logStatus(attendee.getCompanyId(), BIZ, attendee.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingCoreConstants.INVITATION_STATUS_PENDING, MeetingCoreConstants.ACTION_CREATE,
                operator, MeetingCoreSupport.defaultIfBlank(changeReason, "新增参会人员",
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, attendee.getId(),
                attendee.getCompanyId(), operator.getOperatorId());
        return attendee.getId();
    }

    // ------------------------------------------------------------ 编辑（仅快照字段，角色变更追加历史）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingAttendee existing, MeetingAttendee patch, boolean roleChanged,
                       String changeReason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = attendeeMapper.update(null, Wrappers.<MeetingAttendee>lambdaUpdate()
                .set(MeetingAttendee::getAttendeeName, patch.getAttendeeName())
                .set(MeetingAttendee::getDeptId, patch.getDeptId())
                .set(MeetingAttendee::getMobile, patch.getMobile())
                .set(MeetingAttendee::getEmail, patch.getEmail())
                .set(MeetingAttendee::getAttendeeRole, patch.getAttendeeRole())
                .set(MeetingAttendee::getIsRequired, patch.getIsRequired())
                .set(MeetingAttendee::getRemark, patch.getRemark())
                .set(MeetingAttendee::getUpdatedAt, now)
                .eq(MeetingAttendee::getId, existing.getId())
                .eq(MeetingAttendee::getCompanyId, existing.getCompanyId())
                .eq(MeetingAttendee::getMeetingId, existing.getMeetingId())
                .eq(MeetingAttendee::getAttendeeType, existing.getAttendeeType())
                .eq(MeetingAttendee::getAttendeeRole, existing.getAttendeeRole())
                .eq(MeetingAttendee::getAttendeeName, existing.getAttendeeName()));
        OptimisticLockUtils.checkUpdated(rows, ATTENDEE_LABEL);
        MeetingAttendee after = copyOf(existing);
        applySnapshotFields(after, patch);
        if (roleChanged) {
            historyRecorder.append(existing.getMeetingId(), existing.getId(),
                    MeetingCoreConstants.CHANGE_TYPE_ROLE_CHANGE, existing, after, changeReason, operator, now);
        }
        auditTrail.logStatus(existing.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                existing.getAttendeeRole(), after.getAttendeeRole(),
                roleChanged ? MeetingCoreConstants.ACTION_ROLE_CHANGE : MeetingCoreConstants.ACTION_UPDATE,
                operator, MeetingCoreSupport.defaultIfBlank(changeReason,
                        roleChanged ? "参会角色变更" : "编辑参会人员",
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                existing.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 移除（追加 REMOVE 历史）

    @Transactional(rollbackFor = Exception.class)
    public void remove(MeetingAttendee existing, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = attendeeMapper.delete(Wrappers.<MeetingAttendee>lambdaQuery()
                .eq(MeetingAttendee::getId, existing.getId())
                .eq(MeetingAttendee::getCompanyId, existing.getCompanyId())
                .eq(MeetingAttendee::getMeetingId, existing.getMeetingId())
                .eq(MeetingAttendee::getInvitationStatus, existing.getInvitationStatus())
                .eq(MeetingAttendee::getAttendanceStatus, existing.getAttendanceStatus()));
        OptimisticLockUtils.checkUpdated(rows, ATTENDEE_LABEL);
        historyRecorder.append(existing.getMeetingId(), existing.getId(),
                MeetingCoreConstants.CHANGE_TYPE_REMOVE, existing, existing, reason, operator, now);
        auditTrail.logStatus(existing.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_REMOVED,
                MeetingCoreConstants.ACTION_REMOVE, operator,
                MeetingCoreSupport.defaultIfBlank(reason, MeetingCoreConstants.DEFAULT_ATTENDEE_REMOVE_REASON,
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                existing.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 邀请/响应邀请（变更 invitation_status，追加 STATUS_CHANGE 历史）

    @Transactional(rollbackFor = Exception.class)
    public void changeInvitationStatus(MeetingAttendee existing, String targetStatus, String changeReason,
                                       String actionCode, OperatorContext operator,
                                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = attendeeMapper.update(null, Wrappers.<MeetingAttendee>lambdaUpdate()
                .set(MeetingAttendee::getInvitationStatus, targetStatus)
                .set(MeetingAttendee::getUpdatedAt, now)
                .eq(MeetingAttendee::getId, existing.getId())
                .eq(MeetingAttendee::getCompanyId, existing.getCompanyId())
                .eq(MeetingAttendee::getMeetingId, existing.getMeetingId())
                .eq(MeetingAttendee::getInvitationStatus, existing.getInvitationStatus()));
        OptimisticLockUtils.checkUpdated(rows, ATTENDEE_LABEL);
        MeetingAttendee after = copyOf(existing);
        after.setInvitationStatus(targetStatus);
        historyRecorder.append(existing.getMeetingId(), existing.getId(),
                MeetingCoreConstants.CHANGE_TYPE_STATUS_CHANGE, existing, after, changeReason, operator, now);
        auditTrail.logStatus(existing.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                existing.getInvitationStatus(), targetStatus, actionCode, operator,
                MeetingCoreSupport.defaultIfBlank(changeReason, "邀请状态变更",
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                existing.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 签到/签退/请假/缺席（变更 attendance_status，追加 STATUS_CHANGE 历史）

    @Transactional(rollbackFor = Exception.class)
    public void changeAttendanceStatus(MeetingAttendee existing, String targetStatus,
                                       LocalDateTime checkInAt, LocalDateTime checkOutAt,
                                       String changeReason, OperatorContext operator,
                                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        var update = Wrappers.<MeetingAttendee>lambdaUpdate()
                .set(MeetingAttendee::getAttendanceStatus, targetStatus)
                .set(MeetingAttendee::getUpdatedAt, now)
                .eq(MeetingAttendee::getId, existing.getId())
                .eq(MeetingAttendee::getCompanyId, existing.getCompanyId())
                .eq(MeetingAttendee::getMeetingId, existing.getMeetingId())
                .eq(MeetingAttendee::getAttendanceStatus, existing.getAttendanceStatus());
        if (checkInAt != null) {
            update.set(MeetingAttendee::getCheckInAt, checkInAt);
        }
        if (checkOutAt != null) {
            update.set(MeetingAttendee::getCheckOutAt, checkOutAt);
        }
        int rows = attendeeMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, ATTENDEE_LABEL);
        MeetingAttendee after = copyOf(existing);
        after.setAttendanceStatus(targetStatus);
        if (checkInAt != null) {
            after.setCheckInAt(checkInAt);
        }
        if (checkOutAt != null) {
            after.setCheckOutAt(checkOutAt);
        }
        historyRecorder.append(existing.getMeetingId(), existing.getId(),
                MeetingCoreConstants.CHANGE_TYPE_STATUS_CHANGE, existing, after, changeReason, operator, now);
        auditTrail.logStatus(existing.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                existing.getAttendanceStatus(), targetStatus, MeetingCoreConstants.ACTION_ATTENDANCE,
                operator, MeetingCoreSupport.defaultIfBlank(changeReason, "参会出勤状态变更",
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                existing.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    /**
     * 同会议重复校验（应用层）：INTERNAL 同 employee_id 唯一；EXTERNAL 关联了 visitor_id 时同 visitor_id 唯一。
     */
    private void assertNoDuplicate(Long companyId, Long meetingId, String attendeeType,
                                   Long employeeId, Long visitorId, Long excludeId) {
        if (MeetingCoreConstants.ATTENDEE_TYPE_INTERNAL.equals(attendeeType)) {
            Long count = attendeeMapper.selectCount(Wrappers.<MeetingAttendee>lambdaQuery()
                    .eq(MeetingAttendee::getCompanyId, companyId)
                    .eq(MeetingAttendee::getMeetingId, meetingId)
                    .eq(MeetingAttendee::getAttendeeType, MeetingCoreConstants.ATTENDEE_TYPE_INTERNAL)
                    .eq(MeetingAttendee::getEmployeeId, employeeId)
                    .ne(excludeId != null, MeetingAttendee::getId, excludeId));
            if (count != null && count > 0L) {
                throw new ServiceException("该内部员工已在本会议参会人员中");
            }
            return;
        }
        if (MeetingCoreConstants.ATTENDEE_TYPE_EXTERNAL.equals(attendeeType) && visitorId != null) {
            Long count = attendeeMapper.selectCount(Wrappers.<MeetingAttendee>lambdaQuery()
                    .eq(MeetingAttendee::getCompanyId, companyId)
                    .eq(MeetingAttendee::getMeetingId, meetingId)
                    .eq(MeetingAttendee::getAttendeeType, MeetingCoreConstants.ATTENDEE_TYPE_EXTERNAL)
                    .eq(MeetingAttendee::getVisitorId, visitorId)
                    .ne(excludeId != null, MeetingAttendee::getId, excludeId));
            if (count != null && count > 0L) {
                throw new ServiceException("该外部访客已在本会议参会人员中");
            }
        }
    }

    private static void applySnapshotFields(MeetingAttendee target, MeetingAttendee patch) {
        target.setAttendeeName(patch.getAttendeeName());
        target.setDeptId(patch.getDeptId());
        target.setMobile(patch.getMobile());
        target.setEmail(patch.getEmail());
        target.setAttendeeRole(patch.getAttendeeRole());
        target.setIsRequired(patch.getIsRequired());
        target.setRemark(patch.getRemark());
    }

    private static MeetingAttendee copyOf(MeetingAttendee source) {
        MeetingAttendee copy = new MeetingAttendee();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setMeetingId(source.getMeetingId());
        copy.setAttendeeType(source.getAttendeeType());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setVisitorId(source.getVisitorId());
        copy.setAttendeeName(source.getAttendeeName());
        copy.setDeptId(source.getDeptId());
        copy.setMobile(source.getMobile());
        copy.setEmail(source.getEmail());
        copy.setAttendeeRole(source.getAttendeeRole());
        copy.setIsRequired(source.getIsRequired());
        copy.setInvitationStatus(source.getInvitationStatus());
        copy.setAttendanceStatus(source.getAttendanceStatus());
        copy.setCheckInAt(source.getCheckInAt());
        copy.setCheckOutAt(source.getCheckOutAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
