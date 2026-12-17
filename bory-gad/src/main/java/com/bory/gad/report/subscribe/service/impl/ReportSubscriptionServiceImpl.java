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
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.service.impl.ReportRunSupport;
import com.bory.gad.report.subscribe.constants.ReportSubscribeConstants;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionQuery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionStatusRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionUpsertRequest;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import com.bory.gad.report.subscribe.service.IReportSubscriptionService;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表订阅编排（gad_report_subscription）：
 * subscription_no 由系统统一发号（拒绝手工填写）；仅允许为本人创建订阅（subscriber_user_id 必须为当前操作人），
 * 列表/详情仅本人可见；报表定义须存在且同公司范围，已归档不可订阅；
 * schedule_type 取 DAILY/WEEKLY/MONTHLY/QUARTERLY，delivery_channel 取 IN_APP/EMAIL/OTHER；
 * 状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→CANCELLED，CANCELLED 终态；仅 ACTIVE/PAUSED 可编辑。
 */
@Service
public class ReportSubscriptionServiceImpl implements IReportSubscriptionService {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION;

    private final ReportSubscriptionTxService txService;

    private final ReportSubscriptionMapper subscriptionMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportSubscriptionServiceImpl(ReportSubscriptionTxService txService,
                                         ReportSubscriptionMapper subscriptionMapper,
                                         ReportDefinitionMapper definitionMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.subscriptionMapper = subscriptionMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportSubscriptionVO> page(ReportSubscriptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getReportId(), "报表ID");
        String scheduleType = ReportRunSupport.normalizeOptionalOrNull(query.getScheduleType(),
                ReportSubscribeConstants.SUBSCRIPTION_SCHEDULE_TYPE_SET, "订阅周期");
        String status = ReportRunSupport.normalizeOptionalOrNull(query.getSubscriptionStatus(),
                ReportSubscribeConstants.SUBSCRIPTION_STATUSES, "订阅状态");
        String channel = ReportRunSupport.normalizeOptionalOrNull(query.getDeliveryChannel(),
                ReportSubscribeConstants.DELIVERY_CHANNELS, "发送渠道");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportSubscription>lambdaQuery()
                .eq(ReportSubscription::getCompanyId, companyId)
                .eq(ReportSubscription::getSubscriberUserId, operator.getOperatorId())
                .eq(query.getReportId() != null, ReportSubscription::getReportId,
                        query.getReportId())
                .eq(scheduleType != null, ReportSubscription::getScheduleType, scheduleType)
                .eq(status != null, ReportSubscription::getSubscriptionStatus, status)
                .eq(channel != null, ReportSubscription::getDeliveryChannel, channel)
                .orderByDesc(ReportSubscription::getUpdatedAt)
                .orderByDesc(ReportSubscription::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportSubscription::getSubscriptionNo, keyword)
                    .or().like(ReportSubscription::getSubscriptionName, keyword));
        }
        Page<ReportSubscription> page = new Page<>(pageNum, pageSize);
        IPage<ReportSubscription> source = subscriptionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportSubscriptionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportSubscription> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportSubscriptionServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportSubscriptionVO detail(Long companyId, Long id) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long subscriptionId = ValueFormats.requireId(id, "报表订阅ID");
        return toVO(requireOwned(resolvedCompanyId, subscriptionId, operator));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportSubscriptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        rejectManualNumber(request.getSubscriptionNo());
        Long subscriberUserId = request.getSubscriberUserId() == null
                ? operator.getOperatorId() : request.getSubscriberUserId();
        if (!operator.getOperatorId().equals(subscriberUserId)) {
            throw new ServiceException("仅允许为本人创建订阅");
        }
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportSubscribeConstants.DEFAULT_SUBSCRIPTION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(subscriberUserId), ReportRunSupport.str(fields.reportId),
                ReportRunSupport.str(fields.subscriptionName), fields.scheduleType,
                fields.deliveryChannel, ReportRunSupport.str(fields.exportFormat),
                ReportRunSupport.str(fields.parameterConfig),
                ReportRunSupport.str(fields.nextDeliveryAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportSubscription subscription = new ReportSubscription();
        subscription.setCompanyId(companyId);
        subscription.setSubscriberUserId(subscriberUserId);
        applyFields(subscription, fields);
        return String.valueOf(txService.create(subscription, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportSubscriptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long subscriptionId = ValueFormats.requireId(id, "报表订阅ID");
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        rejectManualNumber(request.getSubscriptionNo());
        if (request.getSubscriberUserId() != null
                && !operator.getOperatorId().equals(request.getSubscriberUserId())) {
            throw new ServiceException("仅订阅人本人可修改订阅");
        }
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportSubscribeConstants.DEFAULT_SUBSCRIPTION_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_UPDATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(subscriptionId), ReportRunSupport.str(fields.reportId),
                ReportRunSupport.str(fields.subscriptionName), fields.scheduleType,
                fields.deliveryChannel, ReportRunSupport.str(fields.exportFormat),
                ReportRunSupport.str(fields.parameterConfig),
                ReportRunSupport.str(fields.nextDeliveryAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSubscription current = subscriptionMapper.selectById(subscriptionId);
        if (current == null || !companyId.equals(current.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        if (current.getSubscriberUserId() == null
                || !current.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅订阅人本人可修改订阅");
        }
        if (!ReportSubscribeConstants.SUBSCRIPTION_MUTABLE_STATUSES.contains(
                current.getSubscriptionStatus())) {
            throw new ServiceException("已取消(CANCELLED)的订阅不允许编辑");
        }
        ReportSubscription patch = new ReportSubscription();
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportSubscriptionStatusRequest request,
                             String rawKey) {
        ReportSubscriptionStatusRequest req = request == null
                ? new ReportSubscriptionStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(companyId, req.getCompanyId()));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long subscriptionId = ValueFormats.requireId(id, "报表订阅ID");
        String target = ReportRunSupport.normalizeRequired(req.getStatus(),
                ReportSubscribeConstants.SUBSCRIPTION_STATUSES, "目标状态");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportSubscribeConstants.DEFAULT_SUBSCRIPTION_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSubscribeConstants.ACTION_STATUS, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(subscriptionId), target, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSubscription current = requireOwned(resolvedCompanyId, subscriptionId, operator);
        if (target.equals(current.getSubscriptionStatus())) {
            throw new ServiceException("订阅当前已处于 " + target + " 状态，无需重复操作");
        }
        if (!ReportSubscribeConstants.canSubscriptionTransit(current.getSubscriptionStatus(),
                target)) {
            throw new ServiceException("订阅状态不允许从 " + current.getSubscriptionStatus()
                    + " 变更为 " + target);
        }
        txService.changeStatus(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportSubscription requireOwned(Long companyId, Long subscriptionId,
                                            OperatorContext operator) {
        ReportSubscription subscription = subscriptionMapper.selectById(subscriptionId);
        if (subscription == null || !companyId.equals(subscription.getCompanyId())) {
            throw new ServiceException("报表订阅不存在或无权访问");
        }
        if (subscription.getSubscriberUserId() == null
                || !subscription.getSubscriberUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅订阅人本人可操作订阅");
        }
        return subscription;
    }

    private static void rejectManualNumber(String value) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException("订阅编号由系统生成，不允许手工填写");
        }
    }

    private void validateReport(Long companyId, Long reportId) {
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (ReportCatalogConstants.STATUS_ARCHIVED.equals(definition.getReportStatus())) {
            throw new ServiceException("已归档(ARCHIVED)的报表不允许订阅");
        }
    }

    private static Fields normalizeFields(ReportSubscriptionUpsertRequest request) {
        Fields fields = new Fields();
        fields.reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        fields.subscriptionName = ValueFormats.trimToNull(request.getSubscriptionName(),
                ReportSubscribeConstants.NAME_MAX_LEN, "订阅名称");
        fields.scheduleType = ReportRunSupport.normalizeRequired(request.getScheduleType(),
                ReportSubscribeConstants.SUBSCRIPTION_SCHEDULE_TYPE_SET, "订阅周期");
        fields.deliveryChannel = ReportRunSupport.normalizeRequired(request.getDeliveryChannel(),
                ReportSubscribeConstants.DELIVERY_CHANNELS, "发送渠道");
        fields.exportFormat = ReportRunSupport.normalizeOptionalOrNull(request.getExportFormat(),
                ReportSubscribeConstants.EXPORT_FORMATS, "导出格式");
        fields.parameterConfig = ReportRunSupport.normalizeJsonOrNull(request.getParameterConfig(),
                ReportSubscribeConstants.JSON_MAX_LEN, "订阅查询参数");
        fields.nextDeliveryAt = request.getNextDeliveryAt();
        return fields;
    }

    private static void applyFields(ReportSubscription subscription, Fields fields) {
        subscription.setReportId(fields.reportId);
        subscription.setSubscriptionName(fields.subscriptionName);
        subscription.setScheduleType(fields.scheduleType);
        subscription.setDeliveryChannel(fields.deliveryChannel);
        subscription.setExportFormat(fields.exportFormat);
        subscription.setParameterConfig(fields.parameterConfig);
        subscription.setNextDeliveryAt(fields.nextDeliveryAt);
    }

    private static ReportSubscriptionVO toVO(ReportSubscription subscription) {
        ReportSubscriptionVO vo = new ReportSubscriptionVO();
        vo.setId(ValueFormats.id(subscription.getId()));
        vo.setCompanyId(ValueFormats.id(subscription.getCompanyId()));
        vo.setSubscriptionNo(subscription.getSubscriptionNo());
        vo.setReportId(ValueFormats.id(subscription.getReportId()));
        vo.setSubscriberUserId(ValueFormats.id(subscription.getSubscriberUserId()));
        vo.setSubscriptionName(subscription.getSubscriptionName());
        vo.setScheduleType(subscription.getScheduleType());
        vo.setDeliveryChannel(subscription.getDeliveryChannel());
        vo.setExportFormat(subscription.getExportFormat());
        vo.setParameterConfig(subscription.getParameterConfig());
        vo.setSubscriptionStatus(subscription.getSubscriptionStatus());
        vo.setNextDeliveryAt(ReportRunSupport.dateTime(subscription.getNextDeliveryAt()));
        vo.setLastDeliveryAt(ReportRunSupport.dateTime(subscription.getLastDeliveryAt()));
        vo.setCreatedAt(ReportRunSupport.dateTime(subscription.getCreatedAt()));
        vo.setUpdatedAt(ReportRunSupport.dateTime(subscription.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long reportId;
        private String subscriptionName;
        private String scheduleType;
        private String deliveryChannel;
        private String exportFormat;
        private String parameterConfig;
        private LocalDateTime nextDeliveryAt;
    }
}
