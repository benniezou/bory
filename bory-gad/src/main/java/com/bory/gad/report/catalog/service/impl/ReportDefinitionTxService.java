package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表定义写事务：主档、版本快照、状态审计与幂等键同事务。
 *
 * <p>发布时仅刷新当前 version 的版本快照并回写 published_by/published_at；
 * 升级版本时 version+1、状态回 DRAFT 并追加新版本快照行（历史版本行只增不改不删）。
 */
@Service
public class ReportDefinitionTxService {

    static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_DEFINITION;

    private static final String DEFINITION_LABEL = "报表定义";

    private final ReportDefinitionMapper definitionMapper;

    private final ReportDefinitionVersionTxService versionTxService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportDefinitionTxService(ReportDefinitionMapper definitionMapper,
                                     ReportDefinitionVersionTxService versionTxService,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.definitionMapper = definitionMapper;
        this.versionTxService = versionTxService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportDefinition definition, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        definition.setCreatedBy(operator.getOperatorId());
        definition.setCreatedAt(now);
        definition.setUpdatedBy(operator.getOperatorId());
        definition.setUpdatedAt(now);
        try {
            definitionMapper.insert(definition);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("报表编码已存在");
        }
        if (definition.getCompanyId() != null) {
            auditTrail.logStatus(definition.getCompanyId(), BIZ, definition.getId(),
                    StatusLog.DIM_BUSINESS, null, definition.getReportStatus(),
                    ReportCatalogConstants.ACTION_CREATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, definition.getId(),
                definition.getCompanyId(), operator.getOperatorId());
        return definition.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportDefinition current, ReportDefinition patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = definitionMapper.update(null, Wrappers.<ReportDefinition>lambdaUpdate()
                .set(ReportDefinition::getReportName, patch.getReportName())
                .set(ReportDefinition::getCategoryId, patch.getCategoryId())
                .set(ReportDefinition::getReportType, patch.getReportType())
                .set(ReportDefinition::getReportDomain, patch.getReportDomain())
                .set(ReportDefinition::getReportDescription, patch.getReportDescription())
                .set(ReportDefinition::getDatasetId, patch.getDatasetId())
                .set(ReportDefinition::getReportConfig, patch.getReportConfig())
                .set(ReportDefinition::getDefaultParameters, patch.getDefaultParameters())
                .set(ReportDefinition::getDefaultSortConfig, patch.getDefaultSortConfig())
                .set(ReportDefinition::getPermissionCode, patch.getPermissionCode())
                .set(ReportDefinition::getUpdatedBy, operator.getOperatorId())
                .set(ReportDefinition::getUpdatedAt, now)
                .eq(ReportDefinition::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDefinition::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDefinition::getCompanyId)
                .eq(ReportDefinition::getReportStatus, ReportCatalogConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, DEFINITION_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getReportStatus(), current.getReportStatus(),
                    ReportCatalogConstants.ACTION_UPDATE, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ReportDefinition current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = definitionMapper.update(null, Wrappers.<ReportDefinition>lambdaUpdate()
                .set(ReportDefinition::getReportStatus, targetStatus)
                .set(ReportDefinition::getUpdatedBy, operator.getOperatorId())
                .set(ReportDefinition::getUpdatedAt, now)
                .eq(ReportDefinition::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDefinition::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDefinition::getCompanyId)
                .eq(ReportDefinition::getReportStatus, current.getReportStatus()));
        OptimisticLockUtils.checkUpdated(rows, DEFINITION_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getReportStatus(), targetStatus,
                    ReportCatalogConstants.ACTION_STATUS, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void publish(ReportDefinition current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = definitionMapper.update(null, Wrappers.<ReportDefinition>lambdaUpdate()
                .set(ReportDefinition::getReportStatus, ReportCatalogConstants.STATUS_ACTIVE)
                .set(ReportDefinition::getPublishedBy, operator.getOperatorId())
                .set(ReportDefinition::getPublishedAt, now)
                .set(ReportDefinition::getUpdatedBy, operator.getOperatorId())
                .set(ReportDefinition::getUpdatedAt, now)
                .eq(ReportDefinition::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDefinition::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDefinition::getCompanyId)
                .eq(ReportDefinition::getReportStatus, ReportCatalogConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, DEFINITION_LABEL);
        Integer versionNo = current.getVersion() == null ? 1 : current.getVersion();
        versionTxService.upsertSnapshot(current.getId(), versionNo, current.getReportConfig(),
                current.getDefaultParameters(), current.getDatasetId(), reason,
                operator.getOperatorId(), now, operator.getOperatorId());
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, ReportCatalogConstants.STATUS_DRAFT,
                    ReportCatalogConstants.STATUS_ACTIVE, ReportCatalogConstants.ACTION_PUBLISH,
                    operator, ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long newVersion(ReportDefinition current, int newVersionNo, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = current.getVersion() == null ? 1 : current.getVersion();
        int rows = definitionMapper.update(null, Wrappers.<ReportDefinition>lambdaUpdate()
                .set(ReportDefinition::getVersion, newVersionNo)
                .set(ReportDefinition::getReportStatus, ReportCatalogConstants.STATUS_DRAFT)
                .set(ReportDefinition::getPublishedBy, null)
                .set(ReportDefinition::getPublishedAt, null)
                .set(ReportDefinition::getUpdatedBy, operator.getOperatorId())
                .set(ReportDefinition::getUpdatedAt, now)
                .eq(ReportDefinition::getId, current.getId())
                .eq(current.getCompanyId() != null, ReportDefinition::getCompanyId,
                        current.getCompanyId())
                .isNull(current.getCompanyId() == null, ReportDefinition::getCompanyId)
                .eq(ReportDefinition::getReportStatus, current.getReportStatus())
                .eq(ReportDefinition::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, DEFINITION_LABEL);
        String config = ReportCatalogSupport.trimToNull(current.getReportConfig());
        ReportDefinitionVersion snapshot = new ReportDefinitionVersion();
        snapshot.setReportId(current.getId());
        snapshot.setVersionNo(newVersionNo);
        snapshot.setReportConfig(config == null ? "{}" : config);
        snapshot.setParameterConfig(current.getDefaultParameters());
        snapshot.setDatasetId(current.getDatasetId());
        snapshot.setChangeReason(reason);
        snapshot.setPublishedBy(null);
        snapshot.setPublishedAt(null);
        snapshot.setCreatedBy(operator.getOperatorId());
        snapshot.setCreatedAt(now);
        versionTxService.insertSnapshot(snapshot);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                    StatusLog.DIM_BUSINESS, current.getReportStatus(),
                    ReportCatalogConstants.STATUS_DRAFT,
                    ReportCatalogConstants.ACTION_NEW_VERSION, operator,
                    ReportCatalogSupport.truncate(reason,
                            ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
        return current.getId();
    }
}
