package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.domain.ResourceHandover;
import com.bory.gad.resource.allocation.domain.ResourceHandoverLine;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverMapper;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 资源交接写事务：交接单、明细、接收确认回写资源管理归属（manager_dept_id/manager_employee_id/ownership_status）、
 * 管理归属关系切换（旧 MANAGEMENT 归属失效 + 新归属落库）、关联分配的 TRANSFER 分配历史、
 * 审计与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceHandoverTxService {

    static final String BIZ = AllocationConstants.BIZ_HANDOVER;

    private static final String HANDOVER_LABEL = "GAD资源交接单";

    private static final String LINE_LABEL = "GAD资源交接明细";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceHandoverMapper handoverMapper;

    private final ResourceHandoverLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceOwnershipMapper ownershipMapper;

    private final ResourceAllocationHistoryMapper historyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceHandoverTxService(ResourceHandoverMapper handoverMapper,
                                     ResourceHandoverLineMapper lineMapper,
                                     ResourceArchiveMapper archiveMapper,
                                     ResourceOwnershipMapper ownershipMapper,
                                     ResourceAllocationHistoryMapper historyMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.handoverMapper = handoverMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.ownershipMapper = ownershipMapper;
        this.historyMapper = historyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceHandover handover, List<ResourceHandoverLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        handover.setStatus(AllocationConstants.HANDOVER_STATUS_DRAFT);
        handover.setCreatedAt(now);
        try {
            handoverMapper.insert(handover);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("交接单号已存在");
        }
        if (lines != null) {
            for (ResourceHandoverLine line : lines) {
                line.setId(null);
                line.setHandoverId(handover.getId());
                line.setReceiverConfirmed(0);
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(handover.getCompanyId(), BIZ, handover.getId(), StatusLog.DIM_BUSINESS,
                null, AllocationConstants.HANDOVER_STATUS_DRAFT, AllocationConstants.ACTION_CREATE,
                operator, truncate(handover.getReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, handover.getId(),
                handover.getCompanyId(), operator.getOperatorId());
        return handover.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceHandover current, ResourceHandover patch,
                       List<ResourceHandoverLine> lines, boolean replaceLines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = handoverMapper.update(null, Wrappers.<ResourceHandover>lambdaUpdate()
                .set(ResourceHandover::getHandoverType, patch.getHandoverType())
                .set(ResourceHandover::getHandoverDate, patch.getHandoverDate())
                .set(ResourceHandover::getFromEmployeeId, patch.getFromEmployeeId())
                .set(ResourceHandover::getToEmployeeId, patch.getToEmployeeId())
                .set(ResourceHandover::getFromDeptId, patch.getFromDeptId())
                .set(ResourceHandover::getToDeptId, patch.getToDeptId())
                .set(ResourceHandover::getReason, patch.getReason())
                .set(ResourceHandover::getRemark, patch.getRemark())
                .eq(ResourceHandover::getId, current.getId())
                .eq(ResourceHandover::getCompanyId, current.getCompanyId())
                .eq(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, HANDOVER_LABEL);
        if (replaceLines) {
            lineMapper.delete(Wrappers.<ResourceHandoverLine>lambdaQuery()
                    .eq(ResourceHandoverLine::getHandoverId, current.getId()));
            if (lines != null) {
                for (ResourceHandoverLine line : lines) {
                    line.setId(null);
                    line.setHandoverId(current.getId());
                    line.setReceiverConfirmed(0);
                    line.setCreatedAt(now);
                    lineMapper.insert(line);
                }
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.HANDOVER_STATUS_DRAFT, AllocationConstants.HANDOVER_STATUS_DRAFT,
                AllocationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交 / 接收确认

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceHandover current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = handoverMapper.update(null, Wrappers.<ResourceHandover>lambdaUpdate()
                .set(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_SUBMITTED)
                .set(ResourceHandover::getSubmittedBy, operator.getOperatorId())
                .set(ResourceHandover::getSubmittedAt, now)
                .eq(ResourceHandover::getId, current.getId())
                .eq(ResourceHandover::getCompanyId, current.getCompanyId())
                .eq(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, HANDOVER_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.HANDOVER_STATUS_DRAFT, AllocationConstants.HANDOVER_STATUS_SUBMITTED,
                AllocationConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceHandover current, List<ResourceHandoverLine> lines,
                        List<ResourceArchive> resources, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = handoverMapper.update(null, Wrappers.<ResourceHandover>lambdaUpdate()
                .set(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_CONFIRMED)
                .set(ResourceHandover::getConfirmedBy, operator.getOperatorId())
                .set(ResourceHandover::getConfirmedAt, now)
                .eq(ResourceHandover::getId, current.getId())
                .eq(ResourceHandover::getCompanyId, current.getCompanyId())
                .eq(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, HANDOVER_LABEL);
        boolean hasDeptTarget = current.getToDeptId() != null;
        boolean hasEmployeeTarget = current.getToEmployeeId() != null;
        for (int i = 0; i < lines.size(); i++) {
            ResourceHandoverLine line = lines.get(i);
            ResourceArchive resource = resources.get(i);
            int lineRows = lineMapper.update(null, Wrappers.<ResourceHandoverLine>lambdaUpdate()
                    .set(ResourceHandoverLine::getReceiverConfirmed, 1)
                    .eq(ResourceHandoverLine::getId, line.getId())
                    .eq(ResourceHandoverLine::getHandoverId, current.getId()));
            OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            if (hasDeptTarget || hasEmployeeTarget) {
                ownershipMapper.update(null, Wrappers.<ResourceOwnership>lambdaUpdate()
                        .set(ResourceOwnership::getIsCurrent, 0)
                        .set(ResourceOwnership::getValidTo, now)
                        .eq(ResourceOwnership::getCompanyId, current.getCompanyId())
                        .eq(ResourceOwnership::getResourceId, resource.getId())
                        .eq(ResourceOwnership::getRelationType, ResourceArchiveConstants.RELATION_MANAGEMENT)
                        .eq(ResourceOwnership::getIsCurrent, 1));
            }
            var archiveUpdate = Wrappers.<ResourceArchive>lambdaUpdate()
                    .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                    .set(ResourceArchive::getUpdatedAt, now)
                    .set(hasDeptTarget, ResourceArchive::getManagerDeptId, current.getToDeptId())
                    .set(hasEmployeeTarget, ResourceArchive::getManagerEmployeeId, current.getToEmployeeId())
                    .eq(ResourceArchive::getId, resource.getId())
                    .eq(ResourceArchive::getCompanyId, current.getCompanyId());
            if (hasEmployeeTarget) {
                archiveUpdate.set(ResourceArchive::getOwnershipStatus,
                        ResourceArchiveConstants.OWNERSHIP_STATUS_PERSON);
            } else if (hasDeptTarget) {
                archiveUpdate.set(ResourceArchive::getOwnershipStatus,
                        ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT);
            }
            int resourceRows = archiveMapper.update(null, archiveUpdate);
            OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
            if (hasDeptTarget || hasEmployeeTarget) {
                ResourceOwnership ownership = new ResourceOwnership();
                ownership.setCompanyId(current.getCompanyId());
                ownership.setResourceId(resource.getId());
                ownership.setRelationType(ResourceArchiveConstants.RELATION_MANAGEMENT);
                if (hasEmployeeTarget) {
                    ownership.setOwnerType(ResourceArchiveConstants.OWNER_PERSON);
                    ownership.setOwnerId(current.getToEmployeeId());
                    ownership.setEmployeeId(current.getToEmployeeId());
                    ownership.setDeptId(current.getToDeptId());
                } else {
                    ownership.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
                    ownership.setOwnerId(current.getToDeptId());
                    ownership.setDeptId(current.getToDeptId());
                }
                ownership.setValidFrom(now);
                ownership.setValidTo(null);
                ownership.setIsCurrent(1);
                ownership.setChangeReason(current.getReason());
                ownership.setSourceType(AllocationConstants.SOURCE_TYPE_HANDOVER);
                ownership.setSourceId(current.getId());
                ownership.setConfirmedBy(operator.getOperatorId());
                ownership.setConfirmedAt(now);
                ownership.setCreatedAt(now);
                ownershipMapper.insert(ownership);
            }
            if (line.getAllocationId() != null) {
                Map<String, Object> before = AllocationSupport.snapshot();
                before.put("managerDeptId", resource.getManagerDeptId());
                before.put("managerEmployeeId", resource.getManagerEmployeeId());
                before.put("allocationId", line.getAllocationId());
                Map<String, Object> after = AllocationSupport.snapshot();
                after.put("managerDeptId", hasDeptTarget ? current.getToDeptId() : resource.getManagerDeptId());
                after.put("managerEmployeeId",
                        hasEmployeeTarget ? current.getToEmployeeId() : resource.getManagerEmployeeId());
                after.put("allocationId", line.getAllocationId());
                ResourceAllocationHistory history = new ResourceAllocationHistory();
                history.setCompanyId(current.getCompanyId());
                history.setResourceId(resource.getId());
                history.setAllocationId(line.getAllocationId());
                history.setChangeType(AllocationConstants.CHANGE_TYPE_TRANSFER);
                history.setBeforeSnapshot(AllocationSupport.toJson(before));
                history.setAfterSnapshot(AllocationSupport.toJson(after));
                history.setChangeReason(current.getReason());
                history.setSourceType(AllocationConstants.SOURCE_TYPE_HANDOVER);
                history.setSourceId(current.getId());
                history.setOperatorId(operator.getOperatorId());
                history.setOperatedAt(now);
                history.setCreatedAt(now);
                historyMapper.insert(history);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.HANDOVER_STATUS_SUBMITTED, AllocationConstants.HANDOVER_STATUS_CONFIRMED,
                AllocationConstants.ACTION_CONFIRM, operator,
                truncate(AllocationConstants.DEFAULT_CONFIRM_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 驳回 / 取消

    @Transactional(rollbackFor = Exception.class)
    public void reject(ResourceHandover current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = handoverMapper.update(null, Wrappers.<ResourceHandover>lambdaUpdate()
                .set(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_REJECTED)
                .eq(ResourceHandover::getId, current.getId())
                .eq(ResourceHandover::getCompanyId, current.getCompanyId())
                .eq(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, HANDOVER_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.HANDOVER_STATUS_SUBMITTED, AllocationConstants.HANDOVER_STATUS_REJECTED,
                AllocationConstants.ACTION_REJECT, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceHandover current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = handoverMapper.update(null, Wrappers.<ResourceHandover>lambdaUpdate()
                .set(ResourceHandover::getStatus, AllocationConstants.HANDOVER_STATUS_CANCELLED)
                .eq(ResourceHandover::getId, current.getId())
                .eq(ResourceHandover::getCompanyId, current.getCompanyId())
                .eq(ResourceHandover::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, HANDOVER_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), AllocationConstants.HANDOVER_STATUS_CANCELLED,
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
