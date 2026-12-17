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
import com.bory.gad.report.subscribe.domain.ReportSubscriptionDelivery;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionDeliveryMapper;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表订阅发送记录写事务：delivery_no 与主档同事务走统一编码引擎（GAD_REPORT_SUBSCRIPTION_DELIVERY），
 * (company_id, delivery_no) 唯一；发送前在事务内重新锁定订阅并复验授权
 * （订阅存在同公司、状态 ACTIVE、订阅人为当前操作人、渠道一致，12.7 第 7 条）；
 * 状态机 PENDING→SENDING→SUCCESS/FAILED，FAILED→SENDING（重试），SUCCESS 终态；
 * 完成时同事务回写订阅 last_delivery_at；行锁 + CAS，不物理删除，写审计与幂等记录。
 */
@Service
public class ReportSubscriptionDeliveryTxService {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION_DELIVERY;

    private static final String LABEL = "报表订阅发送记录";

    private static final String SUBSCRIPTION_LABEL = "报表订阅";

    private final ReportSubscriptionDeliveryMapper deliveryMapper;

    private final ReportSubscriptionMapper subscriptionMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportSubscriptionDeliveryTxService(ReportSubscriptionDeliveryMapper deliveryMapper,
                                               ReportSubscriptionMapper subscriptionMapper,
                                               BusinessNumberGenerator numberGenerator,
                                               AuditTrail auditTrail,
                                               IdempotencyGuard idempotencyGuard) {
        this.deliveryMapper = deliveryMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportSubscriptionDelivery delivery, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        delivery.setId(null);
        delivery.setDeliveryNo(numberGenerator.next(
                ReportSubscribeConstants.NUMBER_SUBSCRIPTION_DELIVERY, null));
        delivery.setDeliveryStatus(ReportSubscribeConstants.DELIVERY_STATUS_PENDING);
        delivery.setCreatedAt(now);
        try {
            deliveryMapper.insert(delivery);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("发送编号已存在");
        }
        auditTrail.logStatus(delivery.getCompanyId(), BIZ, delivery.getId(),
                StatusLog.DIM_BUSINESS, null, ReportSubscribeConstants.DELIVERY_STATUS_PENDING,
                ReportSubscribeConstants.ACTION_CREATE, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, delivery.getId(),
                delivery.getCompanyId(), operator.getOperatorId());
        return delivery.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void send(ReportSubscriptionDelivery current, String reason, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        ReportSubscriptionDelivery locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportSubscribeConstants.isDeliverySendable(locked.getDeliveryStatus())
                || !ReportSubscribeConstants.canDeliveryTransit(locked.getDeliveryStatus(),
                ReportSubscribeConstants.DELIVERY_STATUS_SENDING)) {
            throw new ServiceException("当前状态 " + locked.getDeliveryStatus()
                    + " 不允许发送订阅");
        }
        revalidateSubscriptionAtSend(locked, operator);
        int rows = deliveryMapper.update(null,
                Wrappers.<ReportSubscriptionDelivery>lambdaUpdate()
                        .set(ReportSubscriptionDelivery::getDeliveryStatus,
                                ReportSubscribeConstants.DELIVERY_STATUS_SENDING)
                        .set(ReportSubscriptionDelivery::getErrorMessage, null)
                        .eq(ReportSubscriptionDelivery::getId, locked.getId())
                        .eq(ReportSubscriptionDelivery::getCompanyId, locked.getCompanyId())
                        .eq(ReportSubscriptionDelivery::getDeliveryStatus,
                                locked.getDeliveryStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getDeliveryStatus(), ReportSubscribeConstants.DELIVERY_STATUS_SENDING,
                ReportSubscribeConstants.ACTION_SEND, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ReportSubscriptionDelivery current, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSubscriptionDelivery locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportSubscribeConstants.DELIVERY_STATUS_SENDING.equals(
                locked.getDeliveryStatus())) {
            throw new ServiceException("仅发送中(SENDING)的发送记录可完成，当前状态："
                    + locked.getDeliveryStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = deliveryMapper.update(null,
                Wrappers.<ReportSubscriptionDelivery>lambdaUpdate()
                        .set(ReportSubscriptionDelivery::getDeliveryStatus,
                                ReportSubscribeConstants.DELIVERY_STATUS_SUCCESS)
                        .set(ReportSubscriptionDelivery::getSentAt, now)
                        .set(ReportSubscriptionDelivery::getErrorMessage, null)
                        .eq(ReportSubscriptionDelivery::getId, locked.getId())
                        .eq(ReportSubscriptionDelivery::getCompanyId, locked.getCompanyId())
                        .eq(ReportSubscriptionDelivery::getDeliveryStatus,
                                ReportSubscribeConstants.DELIVERY_STATUS_SENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        ReportSubscription subscription = subscriptionMapper.lockById(
                locked.getSubscriptionId());
        if (subscription == null
                || !locked.getCompanyId().equals(subscription.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        int subscriptionRows = subscriptionMapper.update(null,
                Wrappers.<ReportSubscription>lambdaUpdate()
                        .set(ReportSubscription::getLastDeliveryAt, now)
                        .set(ReportSubscription::getUpdatedAt, now)
                        .eq(ReportSubscription::getId, subscription.getId())
                        .eq(ReportSubscription::getCompanyId, subscription.getCompanyId())
                        .eq(ReportSubscription::getSubscriptionStatus,
                                subscription.getSubscriptionStatus()));
        OptimisticLockUtils.checkUpdated(subscriptionRows, SUBSCRIPTION_LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportSubscribeConstants.DELIVERY_STATUS_SENDING,
                ReportSubscribeConstants.DELIVERY_STATUS_SUCCESS,
                ReportSubscribeConstants.ACTION_COMPLETE, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ReportSubscriptionDelivery current, String errorMessage, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSubscriptionDelivery locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportSubscribeConstants.DELIVERY_STATUS_SENDING.equals(
                locked.getDeliveryStatus())) {
            throw new ServiceException("仅发送中(SENDING)的发送记录可标记失败，当前状态："
                    + locked.getDeliveryStatus());
        }
        int rows = deliveryMapper.update(null,
                Wrappers.<ReportSubscriptionDelivery>lambdaUpdate()
                        .set(ReportSubscriptionDelivery::getDeliveryStatus,
                                ReportSubscribeConstants.DELIVERY_STATUS_FAILED)
                        .set(ReportSubscriptionDelivery::getErrorMessage, errorMessage)
                        .eq(ReportSubscriptionDelivery::getId, locked.getId())
                        .eq(ReportSubscriptionDelivery::getCompanyId, locked.getCompanyId())
                        .eq(ReportSubscriptionDelivery::getDeliveryStatus,
                                ReportSubscribeConstants.DELIVERY_STATUS_SENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportSubscribeConstants.DELIVERY_STATUS_SENDING,
                ReportSubscribeConstants.DELIVERY_STATUS_FAILED,
                ReportSubscribeConstants.ACTION_FAIL, operator,
                ReportRunSupport.truncate(reason,
                        ReportSubscribeConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 发送时重新验证订阅授权（不能只在创建订阅时检查）：
     * 订阅须同公司存在、状态 ACTIVE、订阅人仍为当前操作人、发送渠道与订阅配置一致。
     */
    private void revalidateSubscriptionAtSend(ReportSubscriptionDelivery delivery,
                                              OperatorContext operator) {
        ReportSubscription subscription = subscriptionMapper.lockById(
                delivery.getSubscriptionId());
        if (subscription == null
                || !delivery.getCompanyId().equals(subscription.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        if (!ReportSubscribeConstants.STATUS_ACTIVE.equals(subscription.getSubscriptionStatus())) {
            throw new ServiceException("订阅未生效(ACTIVE)，不允许发送，当前状态："
                    + subscription.getSubscriptionStatus());
        }
        if (subscription.getSubscriberUserId() == null
                || !subscription.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("订阅接收对象授权已失效，不允许发送");
        }
        if (!delivery.getDeliveryChannel().equals(subscription.getDeliveryChannel())) {
            throw new ServiceException("发送渠道与订阅配置不一致");
        }
    }

    private ReportSubscriptionDelivery requireLocked(Long id, Long companyId) {
        ReportSubscriptionDelivery locked = deliveryMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表订阅发送记录不存在或无权访问");
        }
        return locked;
    }
}
