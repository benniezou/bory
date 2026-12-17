package com.bory.gad.resource.exchange.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceImportBatch;
import com.bory.gad.resource.exchange.domain.ResourceImportLine;
import com.bory.gad.resource.exchange.mapper.ResourceImportBatchMapper;
import com.bory.gad.resource.exchange.mapper.ResourceImportLineMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 资源导入批次写事务：批次、明细、预检结果、确认建档（资源主档/版本/状态历史/批次扩展/明细回写）、
 * 审计与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceImportBatchTxService {

    static final String BIZ = ExchangeConstants.BIZ_IMPORT;

    private static final String BATCH_LABEL = "GAD资源导入批次";

    private static final String LINE_LABEL = "GAD资源导入明细";

    private static final int STATUS_REASON_MAX_LENGTH = ExchangeConstants.AUDIT_REASON_MAX_LEN;

    private final ResourceImportBatchMapper batchMapper;

    private final ResourceImportLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceBatchMapper batchResourceMapper;

    private final ResourceVersionMapper versionMapper;

    private final ResourceStatusHistoryMapper statusHistoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceImportBatchTxService(ResourceImportBatchMapper batchMapper,
                                        ResourceImportLineMapper lineMapper,
                                        ResourceArchiveMapper archiveMapper,
                                        ResourceBatchMapper batchResourceMapper,
                                        ResourceVersionMapper versionMapper,
                                        ResourceStatusHistoryMapper statusHistoryMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.batchResourceMapper = batchResourceMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 明细替换

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceImportBatch batch, List<ResourceImportLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        batch.setStatus(ExchangeConstants.IMPORT_STATUS_UPLOADED);
        batch.setTotalRows(lines == null ? 0 : lines.size());
        batch.setValidRows(0);
        batch.setErrorRows(0);
        batch.setSuccessRows(0);
        batch.setOperatorId(operator.getOperatorId());
        batch.setCreatedAt(now);
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导入批次号已存在");
        }
        if (lines != null) {
            for (ResourceImportLine line : lines) {
                line.setId(null);
                line.setBatchId(batch.getId());
                line.setStatus(ExchangeConstants.LINE_STATUS_PENDING);
                line.setDuplicateResourceId(null);
                line.setCreatedResourceId(null);
                line.setImportedAt(null);
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(batch.getCompanyId(), BIZ, batch.getId(), StatusLog.DIM_BUSINESS,
                null, ExchangeConstants.IMPORT_STATUS_UPLOADED, ExchangeConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return batch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceLines(ResourceImportBatch current, List<ResourceImportLine> lines,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getTotalRows, lines == null ? 0 : lines.size())
                .set(ResourceImportBatch::getValidRows, 0)
                .set(ResourceImportBatch::getErrorRows, 0)
                .set(ResourceImportBatch::getSuccessRows, 0)
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BATCH_LABEL);
        lineMapper.delete(Wrappers.<ResourceImportLine>lambdaQuery()
                .eq(ResourceImportLine::getBatchId, current.getId()));
        if (lines != null) {
            for (ResourceImportLine line : lines) {
                line.setId(null);
                line.setBatchId(current.getId());
                line.setStatus(ExchangeConstants.LINE_STATUS_PENDING);
                line.setDuplicateResourceId(null);
                line.setCreatedResourceId(null);
                line.setImportedAt(null);
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ExchangeConstants.ACTION_REPLACE_LINES, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 预检

    @Transactional(rollbackFor = Exception.class)
    public void precheck(ResourceImportBatch current, List<ResourceImportLine> lines,
                         int validRows, int errorRows, String targetStatus,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getStatus, targetStatus)
                .set(ResourceImportBatch::getValidRows, validRows)
                .set(ResourceImportBatch::getErrorRows, errorRows)
                .set(ResourceImportBatch::getPrecheckAt, now)
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BATCH_LABEL);
        if (lines != null) {
            for (ResourceImportLine line : lines) {
                int lineRows = lineMapper.update(null, Wrappers.<ResourceImportLine>lambdaUpdate()
                        .set(ResourceImportLine::getStatus, line.getStatus())
                        .set(ResourceImportLine::getNormalizedData, line.getNormalizedData())
                        .set(ResourceImportLine::getValidationResult, line.getValidationResult())
                        .set(ResourceImportLine::getErrorMessage, line.getErrorMessage())
                        .set(ResourceImportLine::getDuplicateResourceId, line.getDuplicateResourceId())
                        .eq(ResourceImportLine::getId, line.getId())
                        .eq(ResourceImportLine::getBatchId, current.getId()));
                OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, ExchangeConstants.ACTION_PRECHECK, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认导入

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceImportBatch current, List<ConfirmItem> items,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int confirmedRows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_CONFIRMED)
                .set(ResourceImportBatch::getConfirmedBy, operator.getOperatorId())
                .set(ResourceImportBatch::getConfirmedAt, now)
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_READY));
        OptimisticLockUtils.checkUpdated(confirmedRows, BATCH_LABEL);
        int importingRows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_IMPORTING)
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(importingRows, BATCH_LABEL);
        int successRows = 0;
        for (ConfirmItem item : items) {
            ResourceArchive resource = item.getResource();
            resource.setId(null);
            try {
                archiveMapper.insert(resource);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("资源编码已存在");
            }
            ResourceVersion version = item.getVersion();
            version.setId(null);
            version.setCompanyId(resource.getCompanyId());
            version.setResourceId(resource.getId());
            version.setSubmittedAt(now);
            version.setEffectiveAt(now);
            version.setCreatedAt(now);
            versionMapper.insert(version);
            ResourceStatusHistory history = item.getStatusHistory();
            history.setId(null);
            history.setCompanyId(resource.getCompanyId());
            history.setResourceId(resource.getId());
            history.setSourceId(current.getId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            history.setCreatedAt(now);
            statusHistoryMapper.insert(history);
            ResourceBatch resourceBatch = item.getResourceBatch();
            if (resourceBatch != null) {
                resourceBatch.setId(null);
                resourceBatch.setResourceId(resource.getId());
                resourceBatch.setCreatedAt(now);
                resourceBatch.setUpdatedAt(now);
                batchResourceMapper.insert(resourceBatch);
            }
            ResourceImportLine line = item.getLine();
            int lineRows = lineMapper.update(null, Wrappers.<ResourceImportLine>lambdaUpdate()
                    .set(ResourceImportLine::getCreatedResourceId, resource.getId())
                    .set(ResourceImportLine::getStatus, ExchangeConstants.LINE_STATUS_IMPORTED)
                    .set(ResourceImportLine::getImportedAt, now)
                    .eq(ResourceImportLine::getId, line.getId())
                    .eq(ResourceImportLine::getBatchId, current.getId()));
            OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            successRows++;
        }
        Map<String, Object> reconciliation = new LinkedHashMap<>();
        reconciliation.put("successRows", successRows);
        reconciliation.put("validRows", current.getValidRows() == null ? 0 : current.getValidRows());
        reconciliation.put("errorRows", current.getErrorRows() == null ? 0 : current.getErrorRows());
        int completedRows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_COMPLETED)
                .set(ResourceImportBatch::getSuccessRows, successRows)
                .set(ResourceImportBatch::getCompletedAt, now)
                .set(ResourceImportBatch::getReconciliationResult, ExchangeSupport.toJson(reconciliation))
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_IMPORTING));
        OptimisticLockUtils.checkUpdated(completedRows, BATCH_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExchangeConstants.IMPORT_STATUS_READY, ExchangeConstants.IMPORT_STATUS_COMPLETED,
                ExchangeConstants.ACTION_CONFIRM, operator, truncate(ExchangeConstants.IMPORT_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceImportBatch current, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = batchMapper.update(null, Wrappers.<ResourceImportBatch>lambdaUpdate()
                .set(ResourceImportBatch::getStatus, ExchangeConstants.IMPORT_STATUS_CANCELLED)
                .eq(ResourceImportBatch::getId, current.getId())
                .eq(ResourceImportBatch::getCompanyId, current.getCompanyId())
                .eq(ResourceImportBatch::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BATCH_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ExchangeConstants.IMPORT_STATUS_CANCELLED,
                ExchangeConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        return ExchangeSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }

    /** 确认导入明细装配项：明细行及其待落库的资源主档、版本、状态历史与批次扩展。 */
    public static final class ConfirmItem {

        private final ResourceImportLine line;

        private final ResourceArchive resource;

        private final ResourceVersion version;

        private final ResourceStatusHistory statusHistory;

        private final ResourceBatch resourceBatch;

        public ConfirmItem(ResourceImportLine line, ResourceArchive resource, ResourceVersion version,
                           ResourceStatusHistory statusHistory, ResourceBatch resourceBatch) {
            this.line = line;
            this.resource = resource;
            this.version = version;
            this.statusHistory = statusHistory;
            this.resourceBatch = resourceBatch;
        }

        public ResourceImportLine getLine() { return line; }
        public ResourceArchive getResource() { return resource; }
        public ResourceVersion getVersion() { return version; }
        public ResourceStatusHistory getStatusHistory() { return statusHistory; }
        public ResourceBatch getResourceBatch() { return resourceBatch; }
    }
}
