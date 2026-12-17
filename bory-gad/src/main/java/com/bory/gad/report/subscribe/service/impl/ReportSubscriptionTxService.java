package com.bory.gad.report.subscribe.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.run.service.impl.ReportRunSupport;
import com.bory.gad.report.subscribe.constants.ReportSubscribeConstants;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表订阅写事务：subscription_no 与主档同事务走统一编码引擎（GAD_REPORT_SUBSCRIPTION），
 * (company_id, subscription_no) 唯一；仅订阅人本人可操作；
 * 状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→CANCELLED，CANCELLED 终态；仅 ACTIVE/PAUSED 可编辑；
 * 行锁 + CAS，不物理删除，写审计(GAD_REPORT_SUBSCRIPTION)与幂等记录。
 */
@Service
public class ReportSubscriptionTxService {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION;

    private static final String LABEL = "报表订阅";

    private final ReportSubscriptionMapper subscriptionMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportSubscriptionTxService(ReportSubscriptionMapper subscriptionMapper,
                                       BusinessNumberGenerator numberGenerator,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.subscriptionMapper = subscriptionMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportSubscription subscription, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        subscription.setId(null);
        subscription.setSubscriptionNo(
                numberGenerator.next(ReportSubscribeConstants.NUMBER_SUBSCRIPTION, null));
        subscription.setSubscriptionStatus(ReportSubscribeConstants.STATUS_ACTIVE);
        subscription.setCreatedAt(now);
        subscription.setUpdatedAt(now);
        try {
            subscriptionMapper.insert(subscription);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("订阅编号已存在");
        }
        auditTrail.logStatus(subscription.getCompanyId(), BIZ, subscription.getId(),
                StatusLog.DIM_BUSINESS, null, subscription.getSubscriptionStatus(),
                ReportSubscribeConstants.ACTION_CREATE, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, subscription.getId(),
                subscription.getCompanyId(), operator.getOperatorId());
        return subscription.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportSubscription current, ReportSubscription patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSubscription locked = requireLocked(current.getId(), current.getCompanyId());
        assertSubscriber(locked, operator, "仅订阅人本人可修改订阅");
        if (!ReportSubscribeConstants.SUBSCRIPTION_MUTABLE_STATUSES.contains(
                locked.getSubscriptionStatus())) {
            throw new ServiceException("已取消(CANCELLED)的订阅不允许编辑");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = subscriptionMapper.update(null, Wrappers.<ReportSubscription>lambdaUpdate()
                .set(ReportSubscription::getReportId, patch.getReportId())
                .set(ReportSubscription::getSubscriptionName, patch.getSubscriptionName())
                .set(ReportSubscription::getScheduleType, patch.getScheduleType())
                .set(ReportSubscription::getDeliveryChannel, patch.getDeliveryChannel())
                .set(ReportSubscription::getExportFormat, patch.getExportFormat())
                .set(ReportSubscription::getParameterConfig, patch.getParameterConfig())
                .set(ReportSubscription::getNextDeliveryAt, patch.getNextDeliveryAt())
                .set(ReportSubscription::getUpdatedAt, now)
                .eq(ReportSubscription::getId, locked.getId())
                .eq(ReportSubscription::getCompanyId, locked.getCompanyId())
                .eq(ReportSubscription::getSubscriberUserId, locked.getSubscriberUserId())
                .eq(ReportSubscription::getSubscriptionStatus, locked.getSubscriptionStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getSubscriptionStatus(), locked.getSubscriptionStatus(),
                ReportSubscribeConstants.ACTION_UPDATE, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ReportSubscription current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSubscription locked = requireLocked(current.getId(), current.getCompanyId());
        assertSubscriber(locked, operator, "仅订阅人本人可操作订阅");
        if (targetStatus.equals(locked.getSubscriptionStatus())) {
            throw new ServiceException("订阅当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!ReportSubscribeConstants.canSubscriptionTransit(locked.getSubscriptionStatus(),
                targetStatus)) {
            throw new ServiceException("订阅状态不允许从 " + locked.getSubscriptionStatus()
                    + " 变更为 " + targetStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = subscriptionMapper.update(null, Wrappers.<ReportSubscription>lambdaUpdate()
                .set(ReportSubscription::getSubscriptionStatus, targetStatus)
                .set(ReportSubscription::getUpdatedAt, now)
                .eq(ReportSubscription::getId, locked.getId())
                .eq(ReportSubscription::getCompanyId, locked.getCompanyId())
                .eq(ReportSubscription::getSubscriberUserId, locked.getSubscriberUserId())
                .eq(ReportSubscription::getSubscriptionStatus, locked.getSubscriptionStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getSubscriptionStatus(), targetStatus,
                ReportSubscribeConstants.ACTION_STATUS, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private void assertSubscriber(ReportSubscription subscription, OperatorContext operator,
                                  String message) {
        if (subscription.getSubscriberUserId() == null
                || !subscription.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException(message);
        }
    }

    private ReportSubscription requireLocked(Long id, Long companyId) {
        ReportSubscription locked = subscriptionMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        return locked;
    }
}
