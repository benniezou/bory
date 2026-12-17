package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceBooking;
import com.bory.gad.resource.usage.mapper.ResourceBookingMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 资源共享预约写事务：状态流转 CAS、审计日志与幂等键同事务；
 * 任意 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceBookingTxService {

    static final String BIZ = UsageConstants.BIZ_BOOKING;

    private static final String BOOKING_LABEL = "GAD资源共享预约";

    private final ResourceBookingMapper bookingMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceBookingTxService(ResourceBookingMapper bookingMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.bookingMapper = bookingMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceBooking booking, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(UsageConstants.BOOKING_STATUS_DRAFT);
        booking.setApplicantId(operator.getOperatorId());
        booking.setCreatedAt(now);
        booking.setUpdatedAt(now);
        try {
            bookingMapper.insert(booking);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("预约单号已存在");
        }
        auditTrail.logStatus(booking.getCompanyId(), BIZ, booking.getId(), StatusLog.DIM_BUSINESS,
                null, UsageConstants.BOOKING_STATUS_DRAFT, UsageConstants.ACTION_CREATE, operator,
                truncate(booking.getBookingPurpose()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, booking.getId(),
                booking.getCompanyId(), operator.getOperatorId());
        return booking.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceBooking current, ResourceBooking patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getResourceId, patch.getResourceId())
                .set(ResourceBooking::getApplicantDeptId, patch.getApplicantDeptId())
                .set(ResourceBooking::getBookingPurpose, patch.getBookingPurpose())
                .set(ResourceBooking::getStartAt, patch.getStartAt())
                .set(ResourceBooking::getEndAt, patch.getEndAt())
                .set(ResourceBooking::getBookingQty, patch.getBookingQty())
                .set(ResourceBooking::getAttendeeCount, patch.getAttendeeCount())
                .set(ResourceBooking::getRuleVersion, patch.getRuleVersion())
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 状态流转

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceBooking current, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_SUBMITTED)
                .set(ResourceBooking::getSubmittedAt, now)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_DRAFT, UsageConstants.BOOKING_STATUS_SUBMITTED,
                UsageConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceBooking current, OperatorContext operator, String idempotencyKey,
                        String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_CONFIRMED)
                .set(ResourceBooking::getConfirmedBy, operator.getOperatorId())
                .set(ResourceBooking::getConfirmedAt, now)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_SUBMITTED, UsageConstants.BOOKING_STATUS_CONFIRMED,
                UsageConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(ResourceBooking current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_REJECTED)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        String auditReason = truncate(reason);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_SUBMITTED, UsageConstants.BOOKING_STATUS_REJECTED,
                UsageConstants.ACTION_REJECT, operator, auditReason);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getBookingNo(),
                UsageConstants.ACTION_REJECT, UsageConstants.BOOKING_STATUS_SUBMITTED,
                UsageConstants.BOOKING_STATUS_REJECTED, operator, auditReason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void checkin(ResourceBooking current, OperatorContext operator, String idempotencyKey,
                        String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_IN_USE)
                .set(ResourceBooking::getCheckedInAt, now)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_CONFIRMED, UsageConstants.BOOKING_STATUS_IN_USE,
                UsageConstants.ACTION_CHECKIN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void checkout(ResourceBooking current, OperatorContext operator, String idempotencyKey,
                         String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_COMPLETED)
                .set(ResourceBooking::getCheckedOutAt, now)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_IN_USE));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_IN_USE, UsageConstants.BOOKING_STATUS_COMPLETED,
                UsageConstants.ACTION_CHECKOUT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceBooking current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_CANCELLED)
                .set(ResourceBooking::getCancelReason, reason)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), UsageConstants.BOOKING_STATUS_CANCELLED,
                UsageConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void noshow(ResourceBooking current, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<ResourceBooking>lambdaUpdate()
                .set(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_NO_SHOW)
                .set(ResourceBooking::getUpdatedAt, now)
                .eq(ResourceBooking::getId, current.getId())
                .eq(ResourceBooking::getCompanyId, current.getCompanyId())
                .eq(ResourceBooking::getStatus, UsageConstants.BOOKING_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.BOOKING_STATUS_CONFIRMED, UsageConstants.BOOKING_STATUS_NO_SHOW,
                UsageConstants.ACTION_NOSHOW, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= UsageConstants.AUDIT_REASON_MAX_LEN
                ? value : value.substring(0, UsageConstants.AUDIT_REASON_MAX_LEN);
    }
}
