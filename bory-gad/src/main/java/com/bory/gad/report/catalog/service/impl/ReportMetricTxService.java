package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportMetric;
import com.bory.gad.report.catalog.mapper.ReportMetricMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表指标写事务：指标定义、状态审计与幂等键同事务；
 * company_id 为空（集团指标）时跳过公司级状态审计。
 */
@Service
public class ReportMetricTxService {

    static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_METRIC;

    private static final String METRIC_LABEL = "报表指标";

    private final ReportMetricMapper metricMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportMetricTxService(ReportMetricMapper metricMapper,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.metricMapper = metricMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportMetric metric, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        metric.setCreatedBy(operator.getOperatorId());
        metric.setCreatedAt(now);
        metric.setUpdatedAt(now);
        try {
            metricMapper.insert(metric);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("指标编码已存在");
        }
        if (metric.getCompanyId() != null) {
            auditTrail.logStatus(metric.getCompanyId(), BIZ, metric.getId(), StatusLog.DIM_BUSINESS,
                    null, metric.getMetricStatus(), ReportCatalogConstants.ACTION_CREATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, metric.getId(),
                metric.getCompanyId(), operator.getOperatorId());
        return metric.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportMetric current, ReportMetric patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = metricMapper.update(null, Wrappers.<ReportMetric>lambdaUpdate()
                .set(ReportMetric::getMetricName, patch.getMetricName())
                .set(ReportMetric::getMetricDomain, patch.getMetricDomain())
                .set(ReportMetric::getMetricType, patch.getMetricType())
                .set(ReportMetric::getDatasetId, patch.getDatasetId())
                .set(ReportMetric::getExpressionConfig, patch.getExpressionConfig())
                .set(ReportMetric::getUnitName, patch.getUnitName())
                .set(ReportMetric::getPrecisionScale, patch.getPrecisionScale())
                .set(ReportMetric::getCurrencyMode, patch.getCurrencyMode())
                .set(ReportMetric::getMetricDescription, patch.getMetricDescription())
                .set(ReportMetric::getMetricVersion, patch.getMetricVersion())
                .set(ReportMetric::getUpdatedAt, now)
                .eq(ReportMetric::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportMetric::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportMetric::getCompanyId)
                .eq(ReportMetric::getMetricStatus, current.getMetricStatus()));
        OptimisticLockUtils.checkUpdated(rows, METRIC_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getMetricStatus(), current.getMetricStatus(),
                    ReportCatalogConstants.ACTION_UPDATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ReportMetric current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = metricMapper.update(null, Wrappers.<ReportMetric>lambdaUpdate()
                .set(ReportMetric::getMetricStatus, targetStatus)
                .set(ReportMetric::getUpdatedAt, now)
                .eq(ReportMetric::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportMetric::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportMetric::getCompanyId)
                .eq(ReportMetric::getMetricStatus, current.getMetricStatus()));
        OptimisticLockUtils.checkUpdated(rows, METRIC_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getMetricStatus(), targetStatus,
                    ReportCatalogConstants.ACTION_STATUS, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
