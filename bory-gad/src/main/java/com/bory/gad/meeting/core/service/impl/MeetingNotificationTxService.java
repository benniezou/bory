package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingNotification;
import com.bory.gad.meeting.core.mapper.MeetingNotificationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议通知写事务（gad_meeting_notification）：通知建档/状态流转 + 状态审计 + 幂等键同事务。
 *
 * <p>发送状态机：PENDING →(send) SENT（写 sent_at）/ →(fail) FAILED（必填 failure_reason）/
 * →(cancel) CANCELLED；SENT/FAILED/CANCELLED 为终态，更新以 {@code send_status = current.status}
 * 做 CAS 条件，影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT。
 */
@Service
public class MeetingNotificationTxService {

    private static final String NOTIFICATION_LABEL = "会议通知";

    private static final String BIZ = MeetingCoreConstants.BIZ_NOTIFICATION;

    private final MeetingNotificationMapper notificationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingNotificationTxService(MeetingNotificationMapper notificationMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.notificationMapper = notificationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingNotification notification, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        notification.setSendStatus(MeetingCoreConstants.SEND_STATUS_PENDING);
        notification.setCreatedBy(operator.getOperatorId());
        notification.setCreatedAt(now);
        notificationMapper.insert(notification);
        auditTrail.logStatus(notification.getCompanyId(), BIZ, notification.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingCoreConstants.SEND_STATUS_PENDING, MeetingCoreConstants.ACTION_CREATE,
                operator, "新建会议通知");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, notification.getId(),
                notification.getCompanyId(), operator.getOperatorId());
        return notification.getId();
    }

    // ------------------------------------------------------------ 标记已发送 PENDING → SENT

    @Transactional(rollbackFor = Exception.class)
    public void markSent(MeetingNotification current, String reason, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = notificationMapper.update(null, Wrappers.<MeetingNotification>lambdaUpdate()
                .set(MeetingNotification::getSendStatus, MeetingCoreConstants.SEND_STATUS_SENT)
                .set(MeetingNotification::getSentAt, now)
                .eq(MeetingNotification::getId, current.getId())
                .eq(MeetingNotification::getCompanyId, current.getCompanyId())
                .eq(MeetingNotification::getSendStatus, current.getSendStatus()));
        OptimisticLockUtils.checkUpdated(rows, NOTIFICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSendStatus(), MeetingCoreConstants.SEND_STATUS_SENT,
                MeetingCoreConstants.ACTION_SEND, operator,
                MeetingCoreSupport.defaultIfBlank(reason, MeetingCoreConstants.DEFAULT_NOTIFICATION_SEND_REASON,
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 标记失败 PENDING → FAILED

    @Transactional(rollbackFor = Exception.class)
    public void markFailed(MeetingNotification current, String failureReason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = notificationMapper.update(null, Wrappers.<MeetingNotification>lambdaUpdate()
                .set(MeetingNotification::getSendStatus, MeetingCoreConstants.SEND_STATUS_FAILED)
                .set(MeetingNotification::getFailureReason, failureReason)
                .eq(MeetingNotification::getId, current.getId())
                .eq(MeetingNotification::getCompanyId, current.getCompanyId())
                .eq(MeetingNotification::getSendStatus, current.getSendStatus()));
        OptimisticLockUtils.checkUpdated(rows, NOTIFICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSendStatus(), MeetingCoreConstants.SEND_STATUS_FAILED,
                MeetingCoreConstants.ACTION_FAIL, operator,
                MeetingCoreSupport.truncate(failureReason, MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消 PENDING → CANCELLED

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingNotification current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = notificationMapper.update(null, Wrappers.<MeetingNotification>lambdaUpdate()
                .set(MeetingNotification::getSendStatus, MeetingCoreConstants.SEND_STATUS_CANCELLED)
                .eq(MeetingNotification::getId, current.getId())
                .eq(MeetingNotification::getCompanyId, current.getCompanyId())
                .eq(MeetingNotification::getSendStatus, current.getSendStatus()));
        OptimisticLockUtils.checkUpdated(rows, NOTIFICATION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSendStatus(), MeetingCoreConstants.SEND_STATUS_CANCELLED,
                MeetingCoreConstants.ACTION_CANCEL, operator,
                MeetingCoreSupport.defaultIfBlank(reason, MeetingCoreConstants.DEFAULT_NOTIFICATION_CANCEL_REASON,
                        MeetingCoreConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
