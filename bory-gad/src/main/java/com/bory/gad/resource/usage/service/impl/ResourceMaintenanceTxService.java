package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceMaintenance;
import com.bory.gad.resource.usage.domain.ResourceMaintenanceLine;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 办公资源维护写事务：维护任务、项目明细、维护期间资源状态回写（MAINTENANCE/AVAILABLE）、
 * 审计与幂等键同事务；任意 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceMaintenanceTxService {

    static final String BIZ = UsageConstants.BIZ_MAINTENANCE;

    private static final String MAINTENANCE_LABEL = "GAD办公资源维护任务";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceMaintenanceMapper maintenanceMapper;

    private final ResourceMaintenanceLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceMaintenanceTxService(ResourceMaintenanceMapper maintenanceMapper,
                                        ResourceMaintenanceLineMapper lineMapper,
                                        ResourceArchiveMapper archiveMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.maintenanceMapper = maintenanceMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改 / 明细

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceMaintenance maintenance, List<ResourceMaintenanceLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        maintenance.setStatus(UsageConstants.MAINTENANCE_STATUS_DRAFT);
        maintenance.setCreatedBy(operator.getOperatorId());
        maintenance.setCreatedAt(now);
        maintenance.setUpdatedAt(now);
        try {
            maintenanceMapper.insert(maintenance);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("维护单号已存在");
        }
        if (lines != null) {
            for (ResourceMaintenanceLine line : lines) {
                line.setId(null);
                line.setMaintenanceId(maintenance.getId());
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(maintenance.getCompanyId(), BIZ, maintenance.getId(), StatusLog.DIM_BUSINESS,
                null, UsageConstants.MAINTENANCE_STATUS_DRAFT, UsageConstants.ACTION_CREATE, operator,
                truncate(maintenance.getMaintenanceContent()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, maintenance.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
        return maintenance.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceMaintenance current, ResourceMaintenance patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getResourceId, patch.getResourceId())
                .set(ResourceMaintenance::getMaintenanceType, patch.getMaintenanceType())
                .set(ResourceMaintenance::getSourceType, patch.getSourceType())
                .set(ResourceMaintenance::getPlanStartAt, patch.getPlanStartAt())
                .set(ResourceMaintenance::getPlanEndAt, patch.getPlanEndAt())
                .set(ResourceMaintenance::getProviderId, patch.getProviderId())
                .set(ResourceMaintenance::getResponsibleId, patch.getResponsibleId())
                .set(ResourceMaintenance::getMaintenanceContent, patch.getMaintenanceContent())
                .set(ResourceMaintenance::getResultDescription, patch.getResultDescription())
                .set(ResourceMaintenance::getCostAmount, patch.getCostAmount())
                .set(ResourceMaintenance::getCurrencyCode, patch.getCurrencyCode())
                .set(ResourceMaintenance::getRuleVersion, patch.getRuleVersion())
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceLines(ResourceMaintenance current, List<ResourceMaintenanceLine> lines,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        lineMapper.delete(Wrappers.<ResourceMaintenanceLine>lambdaQuery()
                .eq(ResourceMaintenanceLine::getMaintenanceId, current.getId()));
        if (lines != null) {
            for (ResourceMaintenanceLine line : lines) {
                line.setId(null);
                line.setMaintenanceId(current.getId());
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_REPLACE_LINES, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 状态流转

    @Transactional(rollbackFor = Exception.class)
    public void plan(ResourceMaintenance current, OperatorContext operator, String idempotencyKey,
                     String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_PLANNED)
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.MAINTENANCE_STATUS_DRAFT, UsageConstants.MAINTENANCE_STATUS_PLANNED,
                UsageConstants.ACTION_PLAN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(ResourceMaintenance current, ResourceArchive resource, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_PROCESSING)
                .set(ResourceMaintenance::getActualStartAt, now)
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_PLANNED));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        int resourceRows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_MAINTENANCE)
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, resource.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId()));
        OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.MAINTENANCE_STATUS_PLANNED, UsageConstants.MAINTENANCE_STATUS_PROCESSING,
                UsageConstants.ACTION_START, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void finish(ResourceMaintenance current, String resultDescription, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE)
                .set(ResourceMaintenance::getActualEndAt, now)
                .set(ResourceMaintenance::getResultDescription, resultDescription)
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.MAINTENANCE_STATUS_PROCESSING,
                UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE, UsageConstants.ACTION_FINISH, operator,
                truncate(resultDescription));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void accept(ResourceMaintenance current, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_COMPLETED)
                .set(ResourceMaintenance::getAcceptedBy, operator.getOperatorId())
                .set(ResourceMaintenance::getAcceptedAt, now)
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        // 仅当资源仍处于维护中时回写可用；资源状态已被其他动作变更时不强制覆盖
        archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_AVAILABLE)
                .set(ResourceArchive::getUpdatedAt, now)
                .eq(ResourceArchive::getId, current.getResourceId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                .eq(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_MAINTENANCE));
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE,
                UsageConstants.MAINTENANCE_STATUS_COMPLETED, UsageConstants.ACTION_ACCEPT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceMaintenance current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<ResourceMaintenance>lambdaUpdate()
                .set(ResourceMaintenance::getStatus, UsageConstants.MAINTENANCE_STATUS_CANCELLED)
                .set(ResourceMaintenance::getUpdatedAt, now)
                .eq(ResourceMaintenance::getId, current.getId())
                .eq(ResourceMaintenance::getCompanyId, current.getCompanyId())
                .eq(ResourceMaintenance::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, MAINTENANCE_LABEL);
        if (UsageConstants.MAINTENANCE_STATUS_PROCESSING.equals(current.getStatus())) {
            archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                    .set(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_AVAILABLE)
                    .set(ResourceArchive::getUpdatedAt, now)
                    .eq(ResourceArchive::getId, current.getResourceId())
                    .eq(ResourceArchive::getCompanyId, current.getCompanyId())
                    .eq(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_MAINTENANCE));
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), UsageConstants.MAINTENANCE_STATUS_CANCELLED,
                UsageConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= UsageConstants.AUDIT_REASON_MAX_LEN
                ? value : value.substring(0, UsageConstants.AUDIT_REASON_MAX_LEN);
    }
}
