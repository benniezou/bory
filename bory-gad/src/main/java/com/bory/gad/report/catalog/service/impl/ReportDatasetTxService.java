package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表数据集写事务：数据集主档、状态审计与幂等键同事务；
 * company_id 为空（集团公共数据集）时跳过公司级状态审计。
 */
@Service
public class ReportDatasetTxService {

    static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DATASET;

    private static final String DATASET_LABEL = "报表数据集";

    private final ReportDatasetMapper datasetMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportDatasetTxService(ReportDatasetMapper datasetMapper,
                                  AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard) {
        this.datasetMapper = datasetMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportDataset dataset, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        dataset.setCreatedBy(operator.getOperatorId());
        dataset.setCreatedAt(now);
        dataset.setUpdatedAt(now);
        try {
            datasetMapper.insert(dataset);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("数据集编码已存在");
        }
        if (dataset.getCompanyId() != null) {
            auditTrail.logStatus(dataset.getCompanyId(), BIZ, dataset.getId(), StatusLog.DIM_BUSINESS,
                    null, dataset.getDatasetStatus(), ReportCatalogConstants.ACTION_CREATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dataset.getId(),
                dataset.getCompanyId(), operator.getOperatorId());
        return dataset.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportDataset current, ReportDataset patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = current.getDatasetVersion() == null ? 1 : current.getDatasetVersion();
        int rows = datasetMapper.update(null, Wrappers.<ReportDataset>lambdaUpdate()
                .set(ReportDataset::getDatasetName, patch.getDatasetName())
                .set(ReportDataset::getSourceDomain, patch.getSourceDomain())
                .set(ReportDataset::getDatasetType, patch.getDatasetType())
                .set(ReportDataset::getQueryTemplate, patch.getQueryTemplate())
                .set(ReportDataset::getFieldConfig, patch.getFieldConfig())
                .set(ReportDataset::getFilterConfig, patch.getFilterConfig())
                .set(ReportDataset::getPermissionConfig, patch.getPermissionConfig())
                .set(ReportDataset::getRefreshMode, patch.getRefreshMode())
                .set(ReportDataset::getDatasetVersion, patch.getDatasetVersion())
                .set(ReportDataset::getUpdatedAt, now)
                .eq(ReportDataset::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDataset::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDataset::getCompanyId)
                .eq(ReportDataset::getDatasetStatus, current.getDatasetStatus())
                .eq(ReportDataset::getDatasetVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, DATASET_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getDatasetStatus(), current.getDatasetStatus(),
                    ReportCatalogConstants.ACTION_UPDATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ReportDataset current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = datasetMapper.update(null, Wrappers.<ReportDataset>lambdaUpdate()
                .set(ReportDataset::getDatasetStatus, targetStatus)
                .set(ReportDataset::getUpdatedAt, now)
                .eq(ReportDataset::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDataset::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDataset::getCompanyId)
                .eq(ReportDataset::getDatasetStatus, current.getDatasetStatus()));
        OptimisticLockUtils.checkUpdated(rows, DATASET_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getDatasetStatus(), targetStatus, ReportCatalogConstants.ACTION_STATUS,
                    operator, ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
