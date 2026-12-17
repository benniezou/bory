package com.bory.gad.resource.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceAttributeValueMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import com.bory.gad.resource.archive.mapper.ResourceSourceMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 办公资源档案写事务：主档、动态属性、来源、批次、版本快照、状态/地点/归属历史、审计与幂等键同事务；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceArchiveTxService {

    static final String BIZ = ResourceArchiveConstants.BIZ_ARCHIVE;

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceBatchMapper batchMapper;

    private final ResourceAttributeValueMapper attributeValueMapper;

    private final ResourceVersionMapper versionMapper;

    private final ResourceStatusHistoryMapper statusHistoryMapper;

    private final ResourceSourceMapper sourceMapper;

    private final ResourceLocationHistoryMapper locationHistoryMapper;

    private final ResourceOwnershipMapper ownershipMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceArchiveTxService(ResourceArchiveMapper archiveMapper,
                                    ResourceBatchMapper batchMapper,
                                    ResourceAttributeValueMapper attributeValueMapper,
                                    ResourceVersionMapper versionMapper,
                                    ResourceStatusHistoryMapper statusHistoryMapper,
                                    ResourceSourceMapper sourceMapper,
                                    ResourceLocationHistoryMapper locationHistoryMapper,
                                    ResourceOwnershipMapper ownershipMapper,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.archiveMapper = archiveMapper;
        this.batchMapper = batchMapper;
        this.attributeValueMapper = attributeValueMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.sourceMapper = sourceMapper;
        this.locationHistoryMapper = locationHistoryMapper;
        this.ownershipMapper = ownershipMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceArchive resource, List<ResourceAttributeValue> attributes,
                       List<ResourceSource> sources, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        resource.setResourceCode(null);
        resource.setStatus(ResourceArchiveConstants.STATUS_DRAFT);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        resource.setVersionNo(1);
        resource.setCreatedBy(operator.getOperatorId());
        resource.setUpdatedBy(operator.getOperatorId());
        resource.setCreatedAt(now);
        resource.setUpdatedAt(now);
        try {
            archiveMapper.insert(resource);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("资源编码已存在");
        }
        if (attributes != null) {
            for (ResourceAttributeValue attribute : attributes) {
                attribute.setId(null);
                attribute.setResourceId(resource.getId());
                attribute.setUpdatedAt(now);
                attributeValueMapper.insert(attribute);
            }
        }
        if (sources != null) {
            for (ResourceSource source : sources) {
                source.setId(null);
                source.setCompanyId(resource.getCompanyId());
                source.setResourceId(resource.getId());
                source.setCreatedAt(now);
                sourceMapper.insert(source);
            }
        }
        auditTrail.logStatus(resource.getCompanyId(), BIZ, resource.getId(), StatusLog.DIM_BUSINESS,
                null, ResourceArchiveConstants.STATUS_DRAFT, ResourceArchiveConstants.ACTION_CREATE,
                operator, truncate(ResourceArchiveConstants.DEFAULT_CREATE_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, resource.getId(),
                resource.getCompanyId(), operator.getOperatorId());
        return resource.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(ResourceArchive current, ResourceArchive patch,
                            List<ResourceAttributeValue> attributes, boolean replaceAttributes,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getCategoryId, patch.getCategoryId())
                .set(ResourceArchive::getResourceName, patch.getResourceName())
                .set(ResourceArchive::getManagementMode, patch.getManagementMode())
                .set(ResourceArchive::getBrand, patch.getBrand())
                .set(ResourceArchive::getModel, patch.getModel())
                .set(ResourceArchive::getSpecification, patch.getSpecification())
                .set(ResourceArchive::getSerialNo, patch.getSerialNo())
                .set(ResourceArchive::getAssetCardId, patch.getAssetCardId())
                .set(ResourceArchive::getAssetCardNo, patch.getAssetCardNo())
                .set(ResourceArchive::getAcquisitionType, patch.getAcquisitionType())
                .set(ResourceArchive::getAcquisitionDate, patch.getAcquisitionDate())
                .set(ResourceArchive::getWarrantyStart, patch.getWarrantyStart())
                .set(ResourceArchive::getWarrantyEnd, patch.getWarrantyEnd())
                .set(ResourceArchive::getUsefulLifeMonths, patch.getUsefulLifeMonths())
                .set(ResourceArchive::getQuantity, patch.getQuantity())
                .set(ResourceArchive::getUnitCode, patch.getUnitCode())
                .set(ResourceArchive::getManagerDeptId, patch.getManagerDeptId())
                .set(ResourceArchive::getManagerEmployeeId, patch.getManagerEmployeeId())
                .set(ResourceArchive::getDescription, patch.getDescription())
                .set(ResourceArchive::getRemark, patch.getRemark())
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getStatus, ResourceArchiveConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, ARCHIVE_LABEL);
        if (replaceAttributes) {
            attributeValueMapper.delete(Wrappers.<ResourceAttributeValue>lambdaQuery()
                    .eq(ResourceAttributeValue::getResourceId, current.getId()));
            if (attributes != null) {
                for (ResourceAttributeValue attribute : attributes) {
                    attribute.setId(null);
                    attribute.setResourceId(current.getId());
                    attribute.setUpdatedAt(now);
                    attributeValueMapper.insert(attribute);
                }
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.STATUS_DRAFT, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceArchive current, String resourceCode, ResourceBatch initialBatch,
                        ResourceVersion version, ResourceStatusHistory statusHistory,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getStatus, ResourceArchiveConstants.STATUS_AVAILABLE)
                .set(ResourceArchive::getResourceCode, resourceCode)
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getStatus, ResourceArchiveConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, ARCHIVE_LABEL);
        version.setVersionNo(version.getVersionNo() == null ? 1 : version.getVersionNo());
        insertVersion(version, current, operator, now);
        statusHistory.setBeforeStatus(ResourceArchiveConstants.STATUS_DRAFT);
        statusHistory.setAfterStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        statusHistory.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_CONFIRM);
        insertStatusHistory(statusHistory, current, operator, now);
        if (initialBatch != null) {
            initialBatch.setId(null);
            initialBatch.setResourceId(current.getId());
            if (initialBatch.getVersionNo() == null) {
                initialBatch.setVersionNo(0L);
            }
            if (initialBatch.getCreatedAt() == null) {
                initialBatch.setCreatedAt(now);
            }
            if (initialBatch.getUpdatedAt() == null) {
                initialBatch.setUpdatedAt(now);
            }
            batchMapper.insert(initialBatch);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.STATUS_DRAFT, ResourceArchiveConstants.STATUS_AVAILABLE,
                ResourceArchiveConstants.ACTION_CONFIRM, operator,
                truncate(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ResourceArchive current, ResourceArchive patch, ResourceVersion version,
                           ResourceStatusHistory statusHistory, String actionCode,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getStatus, patch.getStatus())
                .set(ResourceArchive::getVersionNo, patch.getVersionNo())
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getVersionNo, current.getVersionNo())
                .eq(ResourceArchive::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, ARCHIVE_LABEL);
        insertVersion(version, current, operator, now);
        insertStatusHistory(statusHistory, current, operator, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), actionCode, operator,
                truncate(statusHistory.getChangeReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeLocation(ResourceArchive current, ResourceArchive patch,
                               ResourceLocationHistory history, ResourceVersion version,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getVersionNo, patch.getVersionNo())
                .set(patch.getCurrentLocationId() != null,
                        ResourceArchive::getCurrentLocationId, patch.getCurrentLocationId())
                .set(patch.getCurrentUseLocationId() != null,
                        ResourceArchive::getCurrentUseLocationId, patch.getCurrentUseLocationId())
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getVersionNo, current.getVersionNo())
                .eq(ResourceArchive::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, ARCHIVE_LABEL);
        history.setId(null);
        history.setCompanyId(current.getCompanyId());
        history.setResourceId(current.getId());
        history.setOperatorId(operator.getOperatorId());
        if (history.getEffectiveAt() == null) {
            history.setEffectiveAt(now);
        }
        if (history.getConfirmerId() != null && history.getConfirmedAt() == null) {
            history.setConfirmedAt(now);
        }
        history.setCreatedAt(now);
        locationHistoryMapper.insert(history);
        insertVersion(version, current, operator, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ResourceArchiveConstants.ACTION_LOCATION,
                operator, truncate(history.getChangeReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeOwnership(ResourceArchive current, ResourceArchive patch, ResourceOwnership ownership,
                                ResourceVersion version, OperatorContext operator,
                                String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getOwnershipStatus, patch.getOwnershipStatus())
                .set(ResourceArchive::getVersionNo, patch.getVersionNo())
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getVersionNo, current.getVersionNo())
                .eq(ResourceArchive::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, ARCHIVE_LABEL);
        ownershipMapper.update(null, Wrappers.<ResourceOwnership>lambdaUpdate()
                .set(ResourceOwnership::getIsCurrent, 0)
                .set(ResourceOwnership::getValidTo, now)
                .eq(ResourceOwnership::getCompanyId, current.getCompanyId())
                .eq(ResourceOwnership::getResourceId, current.getId())
                .eq(ResourceOwnership::getRelationType, ownership.getRelationType())
                .eq(ResourceOwnership::getIsCurrent, 1));
        ownership.setId(null);
        ownership.setCompanyId(current.getCompanyId());
        ownership.setResourceId(current.getId());
        if (ownership.getValidFrom() == null) {
            ownership.setValidFrom(now);
        }
        ownership.setValidTo(null);
        ownership.setIsCurrent(1);
        if (ownership.getConfirmedBy() == null) {
            ownership.setConfirmedBy(operator.getOperatorId());
        }
        if (ownership.getConfirmedAt() == null) {
            ownership.setConfirmedAt(now);
        }
        ownership.setCreatedAt(now);
        ownershipMapper.insert(ownership);
        insertVersion(version, current, operator, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ResourceArchiveConstants.ACTION_OWNERSHIP,
                operator, truncate(ownership.getChangeReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private void insertVersion(ResourceVersion version, ResourceArchive resource,
                               OperatorContext operator, LocalDateTime now) {
        version.setId(null);
        version.setCompanyId(resource.getCompanyId());
        version.setResourceId(resource.getId());
        version.setSubmitterId(operator.getOperatorId());
        if (version.getSubmittedAt() == null) {
            version.setSubmittedAt(now);
        }
        if (version.getEffectiveAt() == null) {
            version.setEffectiveAt(now);
        }
        version.setCreatedAt(now);
        versionMapper.insert(version);
    }

    private void insertStatusHistory(ResourceStatusHistory history, ResourceArchive resource,
                                     OperatorContext operator, LocalDateTime now) {
        history.setId(null);
        history.setCompanyId(resource.getCompanyId());
        history.setResourceId(resource.getId());
        history.setOperatorId(operator.getOperatorId());
        if (history.getOperatedAt() == null) {
            history.setOperatedAt(now);
        }
        history.setCreatedAt(now);
        statusHistoryMapper.insert(history);
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
