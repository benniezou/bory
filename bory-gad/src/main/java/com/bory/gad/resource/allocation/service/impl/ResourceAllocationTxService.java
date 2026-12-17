package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 正式分配关系写事务：结束/召回/过期时将分配关系由 ACTIVE 置为目标终态、共享部门失效、
 * 写分配历史；若资源已无其他 ACTIVE 分配则回收资源为 AVAILABLE/UNASSIGNED，并写审计与幂等键。
 */
@Service
public class ResourceAllocationTxService {

    static final String BIZ = AllocationConstants.BIZ_ALLOCATION;

    private static final String ALLOCATION_LABEL = "GAD资源分配关系";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceAllocationMapper allocationMapper;

    private final ResourceAllocationDepartmentMapper departmentMapper;

    private final ResourceAllocationHistoryMapper historyMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceAllocationTxService(ResourceAllocationMapper allocationMapper,
                                       ResourceAllocationDepartmentMapper departmentMapper,
                                       ResourceAllocationHistoryMapper historyMapper,
                                       ResourceArchiveMapper archiveMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.allocationMapper = allocationMapper;
        this.departmentMapper = departmentMapper;
        this.historyMapper = historyMapper;
        this.archiveMapper = archiveMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public void terminate(ResourceAllocation current, String targetStatus, String changeType,
                          String actionCode, String reason, ResourceArchive resourceToRelease,
                          OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ResourceAllocation>lambdaUpdate()
                .set(ResourceAllocation::getStatus, targetStatus)
                .set(ResourceAllocation::getEndedBy, operator.getOperatorId())
                .set(ResourceAllocation::getEndedAt, now)
                .set(ResourceAllocation::getEndReason, reason)
                .set(ResourceAllocation::getValidTo, now)
                .eq(ResourceAllocation::getId, current.getId())
                .eq(ResourceAllocation::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocation::getStatus, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, ALLOCATION_LABEL);
        departmentMapper.update(null, Wrappers.<ResourceAllocationDepartment>lambdaUpdate()
                .set(ResourceAllocationDepartment::getStatus, AllocationConstants.DEPT_STATUS_INACTIVE)
                .set(ResourceAllocationDepartment::getValidTo, now)
                .eq(ResourceAllocationDepartment::getAllocationId, current.getId())
                .eq(ResourceAllocationDepartment::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationDepartment::getStatus, AllocationConstants.DEPT_STATUS_ACTIVE));
        if (resourceToRelease != null) {
            int resourceRows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                    .set(ResourceArchive::getStatus, AllocationConstants.RESOURCE_STATUS_AVAILABLE)
                    .set(ResourceArchive::getAssignmentStatus, AllocationConstants.ASSIGNMENT_UNASSIGNED)
                    .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                    .set(ResourceArchive::getUpdatedAt, now)
                    .eq(ResourceArchive::getId, resourceToRelease.getId())
                    .eq(ResourceArchive::getCompanyId, current.getCompanyId()));
            OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
        }
        Map<String, Object> before = AllocationSupport.snapshot();
        before.put("status", current.getStatus());
        before.put("validTo", ValueFormats.dateTime(current.getValidTo()));
        Map<String, Object> after = AllocationSupport.snapshot();
        after.put("status", targetStatus);
        after.put("validTo", ValueFormats.dateTime(now));
        after.put("endReason", reason);
        ResourceAllocationHistory history = new ResourceAllocationHistory();
        history.setCompanyId(current.getCompanyId());
        history.setResourceId(current.getResourceId());
        history.setAllocationId(current.getId());
        history.setChangeType(changeType);
        history.setBeforeSnapshot(AllocationSupport.toJson(before));
        history.setAfterSnapshot(AllocationSupport.toJson(after));
        history.setChangeReason(reason);
        history.setSourceType(AllocationConstants.SOURCE_TYPE_ALLOCATION);
        history.setSourceId(current.getId());
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.ALLOCATION_STATUS_ACTIVE, targetStatus, actionCode, operator,
                truncate(reason));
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
