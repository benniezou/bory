package com.bory.gad.report.subscribe.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.impl.ReportRunSupport;
import com.bory.gad.report.subscribe.constants.ReportSubscribeConstants;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.domain.ReportSubscriptionDelivery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryActionRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryCreateRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryQuery;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionDeliveryMapper;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import com.bory.gad.report.subscribe.service.IReportSubscriptionDeliveryService;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionDeliveryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表订阅发送记录编排（gad_report_subscription_delivery）：
 * delivery_no 由系统统一发号（拒绝手工填写）；创建与每次发送前均重新验证订阅授权：
 * 订阅须同公司存在、状态 ACTIVE、订阅人为当前操作人、发送渠道与订阅配置一致（12.7 第 7 条）；
 * 状态机 PENDING→SENDING→SUCCESS/FAILED，FAILED→SENDING（重试），SUCCESS 终态；
 * 仅订阅人本人可查询与操作发送记录；完成发送同事务回写订阅 last_delivery_at。
 */
@Service
public class ReportSubscriptionDeliveryServiceImpl implements IReportSubscriptionDeliveryService {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION_DELIVERY;

    private final ReportSubscriptionDeliveryTxService txService;

    private final ReportSubscriptionDeliveryMapper deliveryMapper;

    private final ReportSubscriptionMapper subscriptionMapper;

    private final ReportRunMapper runMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportSubscriptionDeliveryServiceImpl(ReportSubscriptionDeliveryTxService txService,
                                                 ReportSubscriptionDeliveryMapper deliveryMapper,
                                                 ReportSubscriptionMapper subscriptionMapper,
                                                 ReportRunMapper runMapper,
                                                 IdempotencyGuard idempotencyGuard,
                                                 CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.deliveryMapper = deliveryMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.runMapper = runMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportSubscriptionDeliveryVO> page(ReportSubscriptionDeliveryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getSubscriptionId(), "订阅ID");
        ReportRunSupport.checkOptionalId(query.getReportRunId(), "报表运行ID");
        String channel = ReportRunSupport.normalizeOptionalOrNull(query.getDeliveryChannel(),
                ReportSubscribeConstants.DELIVERY_CHANNELS, "发送渠道");
        String status = ReportRunSupport.normalizeOptionalOrNull(query.getDeliveryStatus(),
                ReportSubscribeConstants.DELIVERY_STATUSES, "发送状态");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        List<ReportSubscription> mine = subscriptionMapper.selectList(
                Wrappers.<ReportSubscription>lambdaQuery()
                        .select(ReportSubscription::getId)
                        .eq(ReportSubscription::getCompanyId, companyId)
                        .eq(ReportSubscription::getSubscriberUserId, operator.getOperatorId()));
        List<Long> mineIds = mine == null ? List.of()
                : mine.stream().map(ReportSubscription::getId).collect(Collectors.toList());
        if (mineIds.isEmpty()) {
            return emptyPage(pageNum, pageSize);
        }
        if (query.getSubscriptionId() != null
                && !mineIds.contains(query.getSubscriptionId())) {
            return emptyPage(pageNum, pageSize);
        }
        var wrapper = Wrappers.<ReportSubscriptionDelivery>lambdaQuery()
                .eq(ReportSubscriptionDelivery::getCompanyId, companyId)
                .eq(query.getSubscriptionId() != null, ReportSubscriptionDelivery::getSubscriptionId,
                        query.getSubscriptionId())
                .in(query.getSubscriptionId() == null, ReportSubscriptionDelivery::getSubscriptionId,
                        mineIds)
                .eq(query.getReportRunId() != null, ReportSubscriptionDelivery::getReportRunId,
                        query.getReportRunId())
                .eq(channel != null, ReportSubscriptionDelivery::getDeliveryChannel, channel)
                .eq(status != null, ReportSubscriptionDelivery::getDeliveryStatus, status)
                .orderByDesc(ReportSubscriptionDelivery::getCreatedAt)
                .orderByDesc(ReportSubscriptionDelivery::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportSubscriptionDelivery::getDeliveryNo, keyword)
                    .or().like(ReportSubscriptionDelivery::getRecipientSnapshot, keyword));
        }
        Page<ReportSubscriptionDelivery> page = new Page<>(pageNum, pageSize);
        IPage<ReportSubscriptionDelivery> source = deliveryMapper.selectPage(page, wrapper);
        if (source == null) {
            return emptyPage(pageNum, pageSize);
        }
        Page<ReportSubscriptionDeliveryVO> result = new Page<>(source.getCurrent(),
                source.getSize(), source.getTotal());
        List<ReportSubscriptionDelivery> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportSubscriptionDeliveryServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportSubscriptionDeliveryVO detail(Long companyId, Long id) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long deliveryId = ValueFormats.requireId(id, "发送记录ID");
        return toVO(requireOwned(resolvedCompanyId, deliveryId, operator));
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ReportSubscriptionDeliveryCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (StringUtils.hasText(request.getDeliveryNo())) {
            throw new ServiceException("发送编号由系统生成，不允许手工填写");
        }
        Long subscriptionId = ValueFormats.requireId(request.getSubscriptionId(), "订阅ID");
        ReportSubscription subscription = subscriptionMapper.selectById(subscriptionId);
        if (subscription == null || !companyId.equals(subscription.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        validateSubscriptionAuthorized(subscription, operator);
        String deliveryChannel = ReportRunSupport.normalizeRequired(request.getDeliveryChannel(),
                ReportSubscribeConstants.DELIVERY_CHANNELS, "发送渠道");
        if (!deliveryChannel.equals(subscription.getDeliveryChannel())) {
            throw new ServiceException("发送渠道与订阅配置不一致");
        }
        Long reportRunId = request.getReportRunId();
        ReportRunSupport.checkOptionalId(reportRunId, "报表运行ID");
        if (reportRunId != null) {
            ReportRun run = runMapper.selectById(reportRunId);
            if (run == null || !companyId.equals(run.getCompanyId())) {
                throw new ServiceException("报表运行记录不存在或无权访问");
            }
            if (subscription.getReportId() != null
                    && !subscription.getReportId().equals(run.getReportId())) {
                throw new ServiceException("报表运行记录与订阅报表不匹配");
            }
        }
        String recipientSnapshot = ValueFormats.requireText(request.getRecipientSnapshot(),
                "接收对象快照", ReportSubscribeConstants.RECIPIENT_MAX_LEN);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportSubscribeConstants.DEFAULT_DELIVERY_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(subscriptionId), ReportRunSupport.str(reportRunId),
                deliveryChannel, recipientSnapshot, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportSubscriptionDelivery delivery = new ReportSubscriptionDelivery();
        delivery.setCompanyId(companyId);
        delivery.setSubscriptionId(subscriptionId);
        delivery.setReportRunId(reportRunId);
        delivery.setDeliveryChannel(deliveryChannel);
        delivery.setRecipientSnapshot(recipientSnapshot);
        return String.valueOf(txService.create(delivery, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void send(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
                     String rawKey) {
        ReportSubscriptionDeliveryActionRequest req = request == null
                ? new ReportSubscriptionDeliveryActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long deliveryId = ValueFormats.requireId(id, "发送记录ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportSubscribeConstants.DEFAULT_DELIVERY_SEND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_SEND, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(deliveryId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSubscriptionDelivery current = requireOwned(resolvedCompanyId, deliveryId, operator);
        if (!ReportSubscribeConstants.isDeliverySendable(current.getDeliveryStatus())) {
            throw new ServiceException("当前状态 " + current.getDeliveryStatus()
                    + " 不允许发送订阅");
        }
        ReportSubscription subscription = subscriptionMapper.selectById(
                current.getSubscriptionId());
        if (subscription == null || !resolvedCompanyId.equals(subscription.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        validateSubscriptionAuthorized(subscription, operator);
        if (!current.getDeliveryChannel().equals(subscription.getDeliveryChannel())) {
            throw new ServiceException("发送渠道与订阅配置不一致");
        }
        txService.send(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
                         String rawKey) {
        ReportSubscriptionDeliveryActionRequest req = request == null
                ? new ReportSubscriptionDeliveryActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long deliveryId = ValueFormats.requireId(id, "发送记录ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportSubscribeConstants.DEFAULT_DELIVERY_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_COMPLETE, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(deliveryId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSubscriptionDelivery current = requireOwned(resolvedCompanyId, deliveryId, operator);
        if (!ReportSubscribeConstants.DELIVERY_STATUS_SENDING.equals(
                current.getDeliveryStatus())) {
            throw new ServiceException("仅发送中(SENDING)的发送记录可完成，当前状态："
                    + current.getDeliveryStatus());
        }
        txService.complete(current, reason, operator, key, fingerprint);
    }

    @Override
    public void fail(Long companyId, Long id, ReportSubscriptionDeliveryActionRequest request,
                     String rawKey) {
        ReportSubscriptionDeliveryActionRequest req = request == null
                ? new ReportSubscriptionDeliveryActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long deliveryId = ValueFormats.requireId(id, "发送记录ID");
        String errorMessage = ValueFormats.requireText(req.getErrorMessage(), "失败原因",
                ReportSubscribeConstants.ERROR_MESSAGE_MAX_LEN);
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportSubscribeConstants.DEFAULT_DELIVERY_FAIL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_FAIL, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(deliveryId), errorMessage, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSubscriptionDelivery current = requireOwned(resolvedCompanyId, deliveryId, operator);
        if (!ReportSubscribeConstants.DELIVERY_STATUS_SENDING.equals(
                current.getDeliveryStatus())) {
            throw new ServiceException("仅发送中(SENDING)的发送记录可标记失败，当前状态："
                    + current.getDeliveryStatus());
        }
        txService.fail(current, errorMessage, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWritableCompany(Long pathCompanyId, Long bodyCompanyId,
                                        OperatorContext operator) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(pathCompanyId, bodyCompanyId));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        return resolvedCompanyId;
    }

    /**
     * 发送时重新验证订阅接收对象授权（12.7 第 7 条）：订阅须 ACTIVE 且订阅人为当前操作人。
     */
    private void validateSubscriptionAuthorized(ReportSubscription subscription,
                                                OperatorContext operator) {
        if (!ReportSubscribeConstants.STATUS_ACTIVE.equals(subscription.getSubscriptionStatus())) {
            throw new ServiceException("订阅未生效(ACTIVE)，不允许发送，当前状态："
                    + subscription.getSubscriptionStatus());
        }
        if (subscription.getSubscriberUserId() == null
                || !subscription.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("订阅接收对象授权已失效，不允许发送");
        }
    }

    private ReportSubscriptionDelivery requireOwned(Long companyId, Long deliveryId,
                                                    OperatorContext operator) {
        ReportSubscriptionDelivery delivery = deliveryMapper.selectById(deliveryId);
        if (delivery == null || !companyId.equals(delivery.getCompanyId())) {
            throw new ServiceException("报表订阅发送记录不存在或无权访问");
        }
        ReportSubscription subscription = subscriptionMapper.selectById(
                delivery.getSubscriptionId());
        if (subscription == null || subscription.getSubscriberUserId() == null
                || !subscription.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("报表订阅发送记录不存在或无权访问");
        }
        return delivery;
    }

    private static <T> Page<T> emptyPage(long pageNum, long pageSize) {
        Page<T> empty = new Page<>(pageNum, pageSize, 0);
        empty.setRecords(new ArrayList<>());
        return empty;
    }

    private static ReportSubscriptionDeliveryVO toVO(ReportSubscriptionDelivery delivery) {
        ReportSubscriptionDeliveryVO vo = new ReportSubscriptionDeliveryVO();
        vo.setId(ValueFormats.id(delivery.getId()));
        vo.setCompanyId(ValueFormats.id(delivery.getCompanyId()));
        vo.setSubscriptionId(ValueFormats.id(delivery.getSubscriptionId()));
        vo.setReportRunId(ValueFormats.id(delivery.getReportRunId()));
        vo.setDeliveryNo(delivery.getDeliveryNo());
        vo.setDeliveryChannel(delivery.getDeliveryChannel());
        vo.setRecipientSnapshot(delivery.getRecipientSnapshot());
        vo.setDeliveryStatus(delivery.getDeliveryStatus());
        vo.setErrorMessage(delivery.getErrorMessage());
        vo.setSentAt(ReportRunSupport.dateTime(delivery.getSentAt()));
        vo.setCreatedAt(ReportRunSupport.dateTime(delivery.getCreatedAt()));
        return vo;
    }
}
