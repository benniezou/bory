package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.domain.ResourceRecovery;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceRecoveryMapper;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 资源回收写事务：回收单状态流转；确认时若关联的正式分配仍为 ACTIVE 则同步召回（RECALLED、
 * 共享部门失效、写 RECALL 分配历史），资源回写为 AVAILABLE/UNASSIGNED/UNASSIGNED、
 * 可选更新存放地点并写地点历史（STORAGE）、结束当前归属关系，并写审计与幂等键。
 */
@Service
public class ResourceRecoveryTxService {

    static final String BIZ = AllocationConstants.BIZ_RECOVERY;

    private static final String RECOVERY_LABEL = "GAD资源回收记录";

    private static final String ALLOCATION_LABEL = "GAD资源分配关系";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceRecoveryMapper recoveryMapper;

    private final ResourceAllocationMapper allocationMapper;

    private final ResourceAllocationDepartmentMapper departmentMapper;

    private final ResourceAllocationHistoryMapper historyMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceOwnershipMapper ownershipMapper;

    private final ResourceLocationHistoryMapper locationHistoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceRecoveryTxService(ResourceRecoveryMapper recoveryMapper,
                                     ResourceAllocationMapper allocationMapper,
                                     ResourceAllocationDepartmentMapper departmentMapper,
                                     ResourceAllocationHistoryMapper historyMapper,
                                     ResourceArchiveMapper archiveMapper,
                                     ResourceOwnershipMapper ownershipMapper,
                                     ResourceLocationHistoryMapper locationHistoryMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.recoveryMapper = recoveryMapper;
        this.allocationMapper = allocationMapper;
        this.departmentMapper = departmentMapper;
        this.historyMapper = historyMapper;
        this.archiveMapper = archiveMapper;
        this.ownershipMapper = ownershipMapper;
        this.locationHistoryMapper = locationHistoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceRecovery recovery, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        recovery.setStatus(AllocationConstants.RECOVERY_STATUS_DRAFT);
        recovery.setCreatedAt(now);
        try {
            recoveryMapper.insert(recovery);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("回收单号已存在");
        }
        auditTrail.logStatus(recovery.getCompanyId(), BIZ, recovery.getId(), StatusLog.DIM_BUSINESS,
                null, AllocationConstants.RECOVERY_STATUS_DRAFT, AllocationConstants.ACTION_CREATE,
                operator, truncate(recovery.getRecoveryReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, recovery.getId(),
                recovery.getCompanyId(), operator.getOperatorId());
        return recovery.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceRecovery current, ResourceRecovery patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = recoveryMapper.update(null, Wrappers.<ResourceRecovery>lambdaUpdate()
                .set(ResourceRecovery::getResourceId, patch.getResourceId())
                .set(ResourceRecovery::getAllocationId, patch.getAllocationId())
                .set(ResourceRecovery::getRecoveryType, patch.getRecoveryType())
                .set(ResourceRecovery::getRecoveryReason, patch.getRecoveryReason())
                .set(ResourceRecovery::getRecoveryLocationId, patch.getRecoveryLocationId())
                .set(ResourceRecovery::getResourceCondition, patch.getResourceCondition())
                .eq(ResourceRecovery::getId, current.getId())
                .eq(ResourceRecovery::getCompanyId, current.getCompanyId())
                .eq(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, RECOVERY_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.RECOVERY_STATUS_DRAFT, AllocationConstants.RECOVERY_STATUS_DRAFT,
                AllocationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交 / 确认

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceRecovery current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = recoveryMapper.update(null, Wrappers.<ResourceRecovery>lambdaUpdate()
                .set(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_SUBMITTED)
                .eq(ResourceRecovery::getId, current.getId())
                .eq(ResourceRecovery::getCompanyId, current.getCompanyId())
                .eq(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, RECOVERY_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.RECOVERY_STATUS_DRAFT, AllocationConstants.RECOVERY_STATUS_SUBMITTED,
                AllocationConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceRecovery current, ResourceArchive resource,
                        ResourceAllocation activeAllocation, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = recoveryMapper.update(null, Wrappers.<ResourceRecovery>lambdaUpdate()
                .set(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_CONFIRMED)
                .set(ResourceRecovery::getRecoveredBy, operator.getOperatorId())
                .set(ResourceRecovery::getRecoveredAt, now)
                .set(ResourceRecovery::getConfirmedBy, operator.getOperatorId())
                .set(ResourceRecovery::getConfirmedAt, now)
                .eq(ResourceRecovery::getId, current.getId())
                .eq(ResourceRecovery::getCompanyId, current.getCompanyId())
                .eq(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, RECOVERY_LABEL);
        if (activeAllocation != null) {
            int allocationRows = allocationMapper.update(null, Wrappers.<ResourceAllocation>lambdaUpdate()
                    .set(ResourceAllocation::getStatus, AllocationConstants.ALLOCATION_STATUS_RECALLED)
                    .set(ResourceAllocation::getEndedBy, operator.getOperatorId())
                    .set(ResourceAllocation::getEndedAt, now)
                    .set(ResourceAllocation::getEndReason, current.getRecoveryReason())
                    .set(ResourceAllocation::getValidTo, now)
                    .eq(ResourceAllocation::getId, activeAllocation.getId())
                    .eq(ResourceAllocation::getCompanyId, current.getCompanyId())
                    .eq(ResourceAllocation::getStatus, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
            OptimisticLockUtils.checkUpdated(allocationRows, ALLOCATION_LABEL);
            departmentMapper.update(null, Wrappers.<ResourceAllocationDepartment>lambdaUpdate()
                    .set(ResourceAllocationDepartment::getStatus, AllocationConstants.DEPT_STATUS_INACTIVE)
                    .set(ResourceAllocationDepartment::getValidTo, now)
                    .eq(ResourceAllocationDepartment::getAllocationId, activeAllocation.getId())
                    .eq(ResourceAllocationDepartment::getCompanyId, current.getCompanyId())
                    .eq(ResourceAllocationDepartment::getStatus, AllocationConstants.DEPT_STATUS_ACTIVE));
            Map<String, Object> before = AllocationSupport.snapshot();
            before.put("status", activeAllocation.getStatus());
            before.put("validTo", ValueFormats.dateTime(activeAllocation.getValidTo()));
            Map<String, Object> after = AllocationSupport.snapshot();
            after.put("status", AllocationConstants.ALLOCATION_STATUS_RECALLED);
            after.put("validTo", ValueFormats.dateTime(now));
            after.put("endReason", current.getRecoveryReason());
            after.put("recoveryNo", current.getRecoveryNo());
            ResourceAllocationHistory history = new ResourceAllocationHistory();
            history.setCompanyId(current.getCompanyId());
            history.setResourceId(activeAllocation.getResourceId());
            history.setAllocationId(activeAllocation.getId());
            history.setChangeType(AllocationConstants.CHANGE_TYPE_RECALL);
            history.setBeforeSnapshot(AllocationSupport.toJson(before));
            history.setAfterSnapshot(AllocationSupport.toJson(after));
            history.setChangeReason(current.getRecoveryReason());
            history.setSourceType(AllocationConstants.SOURCE_TYPE_RECOVERY);
            history.setSourceId(current.getId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            history.setCreatedAt(now);
            historyMapper.insert(history);
            auditTrail.logStatus(current.getCompanyId(), ResourceAllocationTxService.BIZ,
                    activeAllocation.getId(), StatusLog.DIM_BUSINESS,
                    AllocationConstants.ALLOCATION_STATUS_ACTIVE, AllocationConstants.ALLOCATION_STATUS_RECALLED,
                    AllocationConstants.ACTION_RECALL, operator, truncate(current.getRecoveryReason()));
        }
        var archiveUpdate = Wrappers.<ResourceArchive>lambdaUpdate()
                .set(ResourceArchive::getStatus, AllocationConstants.RESOURCE_STATUS_AVAILABLE)
                .set(ResourceArchive::getAssignmentStatus, AllocationConstants.ASSIGNMENT_UNASSIGNED)
                .set(ResourceArchive::getOwnershipStatus, AllocationConstants.OWNERSHIP_STATUS_UNASSIGNED)
                .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                .set(ResourceArchive::getUpdatedAt, now);
        if (current.getRecoveryLocationId() != null) {
            archiveUpdate.set(ResourceArchive::getCurrentLocationId, current.getRecoveryLocationId());
        }
        archiveUpdate.eq(ResourceArchive::getId, resource.getId())
                .eq(ResourceArchive::getCompanyId, current.getCompanyId());
        int resourceRows = archiveMapper.update(null, archiveUpdate);
        OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
        ownershipMapper.update(null, Wrappers.<ResourceOwnership>lambdaUpdate()
                .set(ResourceOwnership::getIsCurrent, 0)
                .set(ResourceOwnership::getValidTo, now)
                .eq(ResourceOwnership::getCompanyId, current.getCompanyId())
                .eq(ResourceOwnership::getResourceId, resource.getId())
                .eq(ResourceOwnership::getIsCurrent, 1));
        if (current.getRecoveryLocationId() != null
                && !current.getRecoveryLocationId().equals(resource.getCurrentLocationId())) {
            ResourceLocationHistory locationHistory = new ResourceLocationHistory();
            locationHistory.setCompanyId(current.getCompanyId());
            locationHistory.setResourceId(resource.getId());
            locationHistory.setLocationRole(ResourceArchiveConstants.LOCATION_ROLE_STORAGE);
            locationHistory.setBeforeLocationId(resource.getCurrentLocationId());
            locationHistory.setAfterLocationId(current.getRecoveryLocationId());
            locationHistory.setChangeReason(current.getRecoveryReason());
            locationHistory.setOperatorId(operator.getOperatorId());
            locationHistory.setConfirmerId(operator.getOperatorId());
            locationHistory.setConfirmedAt(now);
            locationHistory.setEffectiveAt(now);
            locationHistory.setCreatedAt(now);
            locationHistoryMapper.insert(locationHistory);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.RECOVERY_STATUS_SUBMITTED, AllocationConstants.RECOVERY_STATUS_CONFIRMED,
                AllocationConstants.ACTION_CONFIRM, operator,
                truncate(AllocationConstants.DEFAULT_RECOVERY_CONFIRM_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 驳回 / 取消

    @Transactional(rollbackFor = Exception.class)
    public void reject(ResourceRecovery current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = recoveryMapper.update(null, Wrappers.<ResourceRecovery>lambdaUpdate()
                .set(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_REJECTED)
                .eq(ResourceRecovery::getId, current.getId())
                .eq(ResourceRecovery::getCompanyId, current.getCompanyId())
                .eq(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, RECOVERY_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.RECOVERY_STATUS_SUBMITTED, AllocationConstants.RECOVERY_STATUS_REJECTED,
                AllocationConstants.ACTION_REJECT, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceRecovery current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = recoveryMapper.update(null, Wrappers.<ResourceRecovery>lambdaUpdate()
                .set(ResourceRecovery::getStatus, AllocationConstants.RECOVERY_STATUS_CANCELLED)
                .eq(ResourceRecovery::getId, current.getId())
                .eq(ResourceRecovery::getCompanyId, current.getCompanyId())
                .eq(ResourceRecovery::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RECOVERY_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), AllocationConstants.RECOVERY_STATUS_CANCELLED,
                AllocationConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= AllocationConstants.STATUS_REASON_MAX_LEN) {
            return value;
        }
        return value.substring(0, AllocationConstants.STATUS_REASON_MAX_LEN);
    }
}
