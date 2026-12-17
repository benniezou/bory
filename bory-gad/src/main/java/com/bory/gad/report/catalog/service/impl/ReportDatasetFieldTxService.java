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
import com.bory.gad.report.catalog.domain.ReportDatasetField;
import com.bory.gad.report.catalog.mapper.ReportDatasetFieldMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表数据集字段写事务：字段白名单、状态审计与幂等键同事务；
 * 字段表无 company_id，审计按所属数据集公司归属（集团数据集跳过公司级状态审计）。
 */
@Service
public class ReportDatasetFieldTxService {

    static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD;

    private static final String FIELD_LABEL = "数据集字段";

    private final ReportDatasetFieldMapper fieldMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportDatasetFieldTxService(ReportDatasetFieldMapper fieldMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.fieldMapper = fieldMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportDatasetField field, ReportDataset dataset, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        field.setCreatedAt(now);
        field.setUpdatedAt(now);
        try {
            fieldMapper.insert(field);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("字段编码在该数据集下已存在");
        }
        if (dataset.getCompanyId() != null) {
            auditTrail.logStatus(dataset.getCompanyId(), BIZ, field.getId(), StatusLog.DIM_BUSINESS,
                    null, field.getFieldStatus(), ReportCatalogConstants.ACTION_CREATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, field.getId(),
                dataset.getCompanyId(), operator.getOperatorId());
        return field.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportDatasetField current, ReportDatasetField patch, ReportDataset dataset,
                       String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = fieldMapper.update(null, Wrappers.<ReportDatasetField>lambdaUpdate()
                .set(ReportDatasetField::getFieldName, patch.getFieldName())
                .set(ReportDatasetField::getSourceField, patch.getSourceField())
                .set(ReportDatasetField::getFieldType, patch.getFieldType())
                .set(ReportDatasetField::getFieldRole, patch.getFieldRole())
                .set(ReportDatasetField::getAggregationType, patch.getAggregationType())
                .set(ReportDatasetField::getIsFilterable, patch.getIsFilterable())
                .set(ReportDatasetField::getIsSortable, patch.getIsSortable())
                .set(ReportDatasetField::getIsExportable, patch.getIsExportable())
                .set(ReportDatasetField::getIsSensitive, patch.getIsSensitive())
                .set(ReportDatasetField::getMaskRule, patch.getMaskRule())
                .set(ReportDatasetField::getSortOrder, patch.getSortOrder())
                .set(ReportDatasetField::getUpdatedAt, now)
                .eq(ReportDatasetField::getId, current.getId())
                .eq(ReportDatasetField::getDatasetId, current.getDatasetId())
                .eq(ReportDatasetField::getFieldStatus, current.getFieldStatus()));
        OptimisticLockUtils.checkUpdated(rows, FIELD_LABEL);
        if (dataset.getCompanyId() != null) {
            auditTrail.logStatus(dataset.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getFieldStatus(), current.getFieldStatus(),
                    ReportCatalogConstants.ACTION_UPDATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                dataset.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ReportDatasetField current, ReportDataset dataset, String targetStatus,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = fieldMapper.update(null, Wrappers.<ReportDatasetField>lambdaUpdate()
                .set(ReportDatasetField::getFieldStatus, targetStatus)
                .set(ReportDatasetField::getUpdatedAt, now)
                .eq(ReportDatasetField::getId, current.getId())
                .eq(ReportDatasetField::getDatasetId, current.getDatasetId())
                .eq(ReportDatasetField::getFieldStatus, current.getFieldStatus()));
        OptimisticLockUtils.checkUpdated(rows, FIELD_LABEL);
        if (dataset.getCompanyId() != null) {
            auditTrail.logStatus(dataset.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getFieldStatus(), targetStatus,
                    ReportCatalogConstants.ACTION_STATUS, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                dataset.getCompanyId(), operator.getOperatorId());
    }
}
