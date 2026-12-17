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
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceConversion;
import com.bory.gad.resource.archive.domain.ResourceConversionLine;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionLineMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 资源形态转换写事务：转换单、明细、目标资源档案、目标版本/状态历史/初始批次、审计与幂等键同事务；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。转换完成不回写原资源与原批次（保留来源档案）。
 */
@Service
public class ResourceConversionTxService {

    static final String BIZ = ResourceArchiveConstants.BIZ_CONVERSION;

    private static final String CONVERSION_LABEL = "GAD资源转换单";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceConversionMapper conversionMapper;

    private final ResourceConversionLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceBatchMapper batchMapper;

    private final ResourceVersionMapper versionMapper;

    private final ResourceStatusHistoryMapper statusHistoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceConversionTxService(ResourceConversionMapper conversionMapper,
                                       ResourceConversionLineMapper lineMapper,
                                       ResourceArchiveMapper archiveMapper,
                                       ResourceBatchMapper batchMapper,
                                       ResourceVersionMapper versionMapper,
                                       ResourceStatusHistoryMapper statusHistoryMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.conversionMapper = conversionMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.batchMapper = batchMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceConversion conversion, List<ResourceConversionLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        conversion.setStatus(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        conversion.setCreatedAt(now);
        try {
            conversionMapper.insert(conversion);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("转换单号已存在");
        }
        if (lines != null) {
            for (ResourceConversionLine line : lines) {
                line.setId(null);
                line.setConversionId(conversion.getId());
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(conversion.getCompanyId(), BIZ, conversion.getId(), StatusLog.DIM_BUSINESS,
                null, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT,
                ResourceArchiveConstants.ACTION_CREATE, operator, truncate(conversion.getConversionReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, conversion.getId(),
                conversion.getCompanyId(), operator.getOperatorId());
        return conversion.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceConversion current, ResourceConversion patch,
                       List<ResourceConversionLine> lines, boolean replaceLines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = conversionMapper.update(null, Wrappers.<ResourceConversion>lambdaUpdate()
                .set(ResourceConversion::getSourceResourceId, patch.getSourceResourceId())
                .set(ResourceConversion::getSourceMode, patch.getSourceMode())
                .set(ResourceConversion::getTargetMode, patch.getTargetMode())
                .set(ResourceConversion::getSourceQty, patch.getSourceQty())
                .set(ResourceConversion::getTargetQty, patch.getTargetQty())
                .set(ResourceConversion::getConversionReason, patch.getConversionReason())
                .eq(ResourceConversion::getId, current.getId())
                .eq(ResourceConversion::getCompanyId, current.getCompanyId())
                .eq(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, CONVERSION_LABEL);
        if (replaceLines) {
            lineMapper.delete(Wrappers.<ResourceConversionLine>lambdaQuery()
                    .eq(ResourceConversionLine::getConversionId, current.getId()));
            if (lines != null) {
                for (ResourceConversionLine line : lines) {
                    line.setId(null);
                    line.setConversionId(current.getId());
                    line.setCreatedAt(now);
                    lineMapper.insert(line);
                }
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.CONVERSION_STATUS_DRAFT,
                ResourceArchiveConstants.CONVERSION_STATUS_DRAFT,
                ResourceArchiveConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceConversion current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = conversionMapper.update(null, Wrappers.<ResourceConversion>lambdaUpdate()
                .set(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED)
                .eq(ResourceConversion::getId, current.getId())
                .eq(ResourceConversion::getCompanyId, current.getCompanyId())
                .eq(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, CONVERSION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.CONVERSION_STATUS_DRAFT,
                ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED,
                ResourceArchiveConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void review(ResourceConversion current, ResourceConversion patch, String reviewOpinion,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = conversionMapper.update(null, Wrappers.<ResourceConversion>lambdaUpdate()
                .set(ResourceConversion::getStatus, patch.getStatus())
                .set(ResourceConversion::getReviewerId, patch.getReviewerId())
                .set(ResourceConversion::getReviewedAt, patch.getReviewedAt())
                .set(ResourceConversion::getReviewResult, patch.getReviewResult())
                .eq(ResourceConversion::getId, current.getId())
                .eq(ResourceConversion::getCompanyId, current.getCompanyId())
                .eq(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, CONVERSION_LABEL);
        boolean approved = ResourceArchiveConstants.CONVERSION_STATUS_APPROVED.equals(patch.getStatus());
        String defaultReason = approved ? "审核通过" : "审核驳回";
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED, patch.getStatus(),
                ResourceArchiveConstants.ACTION_REVIEW, operator,
                truncate(reviewOpinion == null ? defaultReason : reviewOpinion));
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getConversionNo(),
                approved ? ResourceArchiveConstants.DECISION_APPROVE : ResourceArchiveConstants.DECISION_REJECT,
                ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED, patch.getStatus(), operator,
                reviewOpinion, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ResourceConversion current, ResourceConversion patch,
                         List<ResourceArchive> targets, List<ResourceVersion> versions,
                         List<ResourceStatusHistory> histories, List<ResourceBatch> initialBatches,
                         List<ResourceConversionLine> lines, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = conversionMapper.update(null, Wrappers.<ResourceConversion>lambdaUpdate()
                .set(ResourceConversion::getStatus, patch.getStatus())
                .set(ResourceConversion::getCompletedAt, patch.getCompletedAt())
                .eq(ResourceConversion::getId, current.getId())
                .eq(ResourceConversion::getCompanyId, current.getCompanyId())
                .eq(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, CONVERSION_LABEL);
        lineMapper.delete(Wrappers.<ResourceConversionLine>lambdaQuery()
                .eq(ResourceConversionLine::getConversionId, current.getId()));
        for (int i = 0; i < targets.size(); i++) {
            ResourceArchive target = targets.get(i);
            target.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
            target.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
            target.setVersionNo(1);
            target.setCreatedBy(operator.getOperatorId());
            target.setUpdatedBy(operator.getOperatorId());
            target.setCreatedAt(now);
            target.setUpdatedAt(now);
            archiveMapper.insert(target);
            ResourceVersion version = versions.get(i);
            version.setId(null);
            version.setCompanyId(target.getCompanyId());
            version.setResourceId(target.getId());
            version.setVersionNo(1);
            version.setBeforeSnapshot(null);
            version.setChangeReason(ResourceArchiveConstants.DEFAULT_CONVERTED_REASON);
            version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_CONVERT);
            version.setSubmitterId(operator.getOperatorId());
            version.setSubmittedAt(now);
            version.setEffectiveAt(now);
            version.setCreatedAt(now);
            versionMapper.insert(version);
            ResourceStatusHistory history = histories.get(i);
            history.setId(null);
            history.setCompanyId(target.getCompanyId());
            history.setResourceId(target.getId());
            history.setBeforeStatus(null);
            history.setAfterStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
            history.setChangeReason(ResourceArchiveConstants.DEFAULT_CONVERTED_REASON);
            history.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_CONVERSION);
            history.setSourceId(current.getId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            history.setCreatedAt(now);
            statusHistoryMapper.insert(history);
            if (initialBatches != null && i < initialBatches.size() && initialBatches.get(i) != null) {
                ResourceBatch batch = initialBatches.get(i);
                batch.setId(null);
                batch.setResourceId(target.getId());
                batch.setCreatedAt(now);
                batch.setUpdatedAt(now);
                batchMapper.insert(batch);
            }
            if (lines != null && i < lines.size()) {
                ResourceConversionLine line = lines.get(i);
                line.setId(null);
                line.setConversionId(current.getId());
                line.setTargetResourceId(target.getId());
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ResourceArchiveConstants.CONVERSION_STATUS_APPROVED,
                ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED,
                ResourceArchiveConstants.ACTION_COMPLETE, operator, "转换完成");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceConversion current, String cancelReason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = conversionMapper.update(null, Wrappers.<ResourceConversion>lambdaUpdate()
                .set(ResourceConversion::getStatus, ResourceArchiveConstants.CONVERSION_STATUS_CANCELLED)
                .eq(ResourceConversion::getId, current.getId())
                .eq(ResourceConversion::getCompanyId, current.getCompanyId())
                .eq(ResourceConversion::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CONVERSION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ResourceArchiveConstants.CONVERSION_STATUS_CANCELLED,
                ResourceArchiveConstants.ACTION_CANCEL, operator, truncate(cancelReason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
