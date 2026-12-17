package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingApplicationRoom;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationRoomMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会议申请写事务：申请主档 + 申请会议室需求（整单替换）+ 审核历史 + 状态审计 + 幂等键同事务。
 */
@Service
public class MeetingApplicationTxService {

    static final String BIZ = MeetingBookingConstants.BIZ_APPLICATION;

    private static final String APPLICATION_LABEL = "会议申请";

    private final MeetingApplicationMapper applicationMapper;

    private final MeetingApplicationRoomMapper applicationRoomMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final MeetingReviewHistoryRecorder reviewHistoryRecorder;

    public MeetingApplicationTxService(MeetingApplicationMapper applicationMapper,
                                       MeetingApplicationRoomMapper applicationRoomMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard,
                                       MeetingReviewHistoryRecorder reviewHistoryRecorder) {
        this.applicationMapper = applicationMapper;
        this.applicationRoomMapper = applicationRoomMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.reviewHistoryRecorder = reviewHistoryRecorder;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingApplication application, List<MeetingApplicationRoom> rooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        try {
            applicationMapper.insert(application);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议申请编号已存在");
        }
        insertRooms(application.getId(), rooms, now);
        auditTrail.logStatus(application.getCompanyId(), BIZ, application.getId(), StatusLog.DIM_BUSINESS,
                null, application.getStatus(), MeetingBookingConstants.ACTION_CREATE, operator,
                MeetingBookingSupport.truncate(MeetingBookingSupport.firstNonBlank(
                                application.getMeetingSubject(), "新建会议申请"),
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, application.getId(),
                application.getCompanyId(), operator.getOperatorId());
        return application.getId();
    }

    // ------------------------------------------------------------ 编辑（仅草稿/退回）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingApplication current, MeetingApplication patch,
                       List<MeetingApplicationRoom> rooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getMeetingSubject, patch.getMeetingSubject())
                .set(MeetingApplication::getMeetingType, patch.getMeetingType())
                .set(MeetingApplication::getMeetingMode, patch.getMeetingMode())
                .set(MeetingApplication::getOrganizerDeptId, patch.getOrganizerDeptId())
                .set(MeetingApplication::getExpectedStartAt, patch.getExpectedStartAt())
                .set(MeetingApplication::getExpectedEndAt, patch.getExpectedEndAt())
                .set(MeetingApplication::getExpectedAttendeeCount, patch.getExpectedAttendeeCount())
                .set(MeetingApplication::getMeetingPurpose, patch.getMeetingPurpose())
                .set(MeetingApplication::getAgenda, patch.getAgenda())
                .set(MeetingApplication::getOnlinePlatform, patch.getOnlinePlatform())
                .set(MeetingApplication::getOnlineMeetingUrl, patch.getOnlineMeetingUrl())
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, current.getId())
                .eq(MeetingApplication::getCompanyId, current.getCompanyId())
                .in(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_EDITABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, APPLICATION_LABEL);
        // 会议室需求整单替换
        applicationRoomMapper.delete(Wrappers.<MeetingApplicationRoom>lambdaQuery()
                .eq(MeetingApplicationRoom::getApplicationId, current.getId()));
        insertRooms(current.getId(), rooms, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), MeetingBookingConstants.ACTION_UPDATE, operator,
                "编辑会议申请");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交

    @Transactional(rollbackFor = Exception.class)
    public void submit(MeetingApplication current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_SUBMITTED)
                .set(MeetingApplication::getSubmittedAt, now)
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, current.getId())
                .eq(MeetingApplication::getCompanyId, current.getCompanyId())
                .eq(MeetingApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APPLICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingBookingConstants.APPLICATION_STATUS_SUBMITTED,
                MeetingBookingConstants.ACTION_SUBMIT, operator,
                MeetingBookingConstants.DEFAULT_APPLICATION_SUBMIT_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 审核

    @Transactional(rollbackFor = Exception.class)
    public void review(MeetingApplication current, String reviewResult, String reviewComment,
                       Long attachmentRelationId, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String targetStatus;
        String defaultReason;
        if (MeetingBookingConstants.REVIEW_RESULT_APPROVED.equals(reviewResult)) {
            targetStatus = MeetingBookingConstants.APPLICATION_STATUS_APPROVED;
            defaultReason = MeetingBookingConstants.DEFAULT_APPROVE_REASON;
        } else if (MeetingBookingConstants.REVIEW_RESULT_REJECTED.equals(reviewResult)) {
            targetStatus = MeetingBookingConstants.APPLICATION_STATUS_REJECTED;
            defaultReason = MeetingBookingConstants.DEFAULT_REJECT_REASON;
        } else if (MeetingBookingConstants.REVIEW_RESULT_RETURNED.equals(reviewResult)) {
            targetStatus = MeetingBookingConstants.APPLICATION_STATUS_RETURNED;
            defaultReason = MeetingBookingConstants.DEFAULT_RETURN_REASON;
        } else {
            throw new ServiceException("审核结果不正确：" + reviewResult);
        }
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getStatus, targetStatus)
                .set(MeetingApplication::getReviewerId, operator.getOperatorId())
                .set(MeetingApplication::getReviewedAt, now)
                .set(MeetingApplication::getReviewResult, reviewResult)
                .set(MeetingApplication::getReviewComment, reviewComment)
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, current.getId())
                .eq(MeetingApplication::getCompanyId, current.getCompanyId())
                .eq(MeetingApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APPLICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, MeetingBookingConstants.ACTION_REVIEW, operator,
                MeetingBookingSupport.truncate(reviewComment == null ? defaultReason : reviewComment,
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        reviewHistoryRecorder.append(current.getCompanyId(),
                MeetingBookingConstants.REVIEW_BIZ_APPLICATION, current.getId(), reviewResult,
                operator, reviewComment, attachmentRelationId, now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 安排

    @Transactional(rollbackFor = Exception.class)
    public void arrange(MeetingApplication current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_ARRANGED)
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, current.getId())
                .eq(MeetingApplication::getCompanyId, current.getCompanyId())
                .eq(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, APPLICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.APPLICATION_STATUS_APPROVED,
                MeetingBookingConstants.APPLICATION_STATUS_ARRANGED,
                MeetingBookingConstants.ACTION_ARRANGE, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingApplication current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_CANCELLED)
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, current.getId())
                .eq(MeetingApplication::getCompanyId, current.getCompanyId())
                .eq(MeetingApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APPLICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingBookingConstants.APPLICATION_STATUS_CANCELLED,
                MeetingBookingConstants.ACTION_CANCEL, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private void insertRooms(Long applicationId, List<MeetingApplicationRoom> rooms, LocalDateTime now) {
        if (rooms == null) {
            return;
        }
        List<MeetingApplicationRoom> snapshot = new ArrayList<>(rooms);
        for (MeetingApplicationRoom room : snapshot) {
            room.setId(null);
            room.setApplicationId(applicationId);
            room.setCreatedAt(now);
            applicationRoomMapper.insert(room);
        }
    }
}
