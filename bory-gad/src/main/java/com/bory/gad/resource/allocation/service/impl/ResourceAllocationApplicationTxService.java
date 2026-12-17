package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplication;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplicationLine;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 资源分配申请写事务：申请单、明细、交付确认生成的正式分配/共享部门/分配历史、
 * 资源状态回写、审计与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceAllocationApplicationTxService {

    static final String BIZ = AllocationConstants.BIZ_APPLICATION;

    private static final String APP_LABEL = "GAD资源分配申请单";

    private static final String LINE_LABEL = "GAD资源分配申请明细";

    private static final String ALLOCATION_LABEL = "GAD资源分配单";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceAllocationApplicationMapper applicationMapper;

    private final ResourceAllocationApplicationLineMapper lineMapper;

    private final ResourceAllocationMapper allocationMapper;

    private final ResourceAllocationDepartmentMapper departmentMapper;

    private final ResourceAllocationHistoryMapper historyMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceAllocationApplicationTxService(ResourceAllocationApplicationMapper applicationMapper,
                                                  ResourceAllocationApplicationLineMapper lineMapper,
                                                  ResourceAllocationMapper allocationMapper,
                                                  ResourceAllocationDepartmentMapper departmentMapper,
                                                  ResourceAllocationHistoryMapper historyMapper,
                                                  ResourceArchiveMapper archiveMapper,
                                                  AuditTrail auditTrail,
                                                  IdempotencyGuard idempotencyGuard) {
        this.applicationMapper = applicationMapper;
        this.lineMapper = lineMapper;
        this.allocationMapper = allocationMapper;
        this.departmentMapper = departmentMapper;
        this.historyMapper = historyMapper;
        this.archiveMapper = archiveMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceAllocationApplication application,
                       List<ResourceAllocationApplicationLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        application.setStatus(AllocationConstants.APP_STATUS_DRAFT);
        application.setCreatedBy(operator.getOperatorId());
        application.setUpdatedBy(operator.getOperatorId());
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        try {
            applicationMapper.insert(application);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分配申请单号已存在");
        }
        if (lines != null) {
            for (ResourceAllocationApplicationLine line : lines) {
                line.setId(null);
                line.setApplicationId(application.getId());
                line.setLineStatus(AllocationConstants.LINE_STATUS_PENDING);
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(application.getCompanyId(), BIZ, application.getId(), StatusLog.DIM_BUSINESS,
                null, AllocationConstants.APP_STATUS_DRAFT, AllocationConstants.ACTION_CREATE,
                operator, truncate(application.getPurpose()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, application.getId(),
                application.getCompanyId(), operator.getOperatorId());
        return application.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceAllocationApplication current, ResourceAllocationApplication patch,
                       List<ResourceAllocationApplicationLine> lines, boolean replaceLines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getApplicationType, patch.getApplicationType())
                .set(ResourceAllocationApplication::getApplicantDeptId, patch.getApplicantDeptId())
                .set(ResourceAllocationApplication::getTargetType, patch.getTargetType())
                .set(ResourceAllocationApplication::getTargetDeptId, patch.getTargetDeptId())
                .set(ResourceAllocationApplication::getTargetEmployeeId, patch.getTargetEmployeeId())
                .set(ResourceAllocationApplication::getTargetLocationId, patch.getTargetLocationId())
                .set(ResourceAllocationApplication::getPurpose, patch.getPurpose())
                .set(ResourceAllocationApplication::getExpectedStartAt, patch.getExpectedStartAt())
                .set(ResourceAllocationApplication::getExpectedEndAt, patch.getExpectedEndAt())
                .set(ResourceAllocationApplication::getRemark, patch.getRemark())
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        if (replaceLines) {
            lineMapper.delete(Wrappers.<ResourceAllocationApplicationLine>lambdaQuery()
                    .eq(ResourceAllocationApplicationLine::getApplicationId, current.getId()));
            if (lines != null) {
                for (ResourceAllocationApplicationLine line : lines) {
                    line.setId(null);
                    line.setApplicationId(current.getId());
                    line.setLineStatus(AllocationConstants.LINE_STATUS_PENDING);
                    line.setCreatedAt(now);
                    lineMapper.insert(line);
                }
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), AllocationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交 / 审核

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceAllocationApplication current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_SUBMITTED)
                .set(ResourceAllocationApplication::getSubmittedAt, now)
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), AllocationConstants.APP_STATUS_SUBMITTED,
                AllocationConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void review(ResourceAllocationApplication current, String resultStatus, String reviewComment,
                       List<ResourceAllocationApplicationLine> lineUpdates, String reviewAction,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getStatus, resultStatus)
                .set(ResourceAllocationApplication::getReviewerId, operator.getOperatorId())
                .set(ResourceAllocationApplication::getReviewedAt, now)
                .set(ResourceAllocationApplication::getReviewResult, resultStatus)
                .set(ResourceAllocationApplication::getReviewComment, reviewComment)
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        if (lineUpdates != null) {
            for (ResourceAllocationApplicationLine line : lineUpdates) {
                var wrapper = Wrappers.<ResourceAllocationApplicationLine>lambdaUpdate()
                        .set(ResourceAllocationApplicationLine::getLineStatus, line.getLineStatus())
                        .eq(ResourceAllocationApplicationLine::getId, line.getId())
                        .eq(ResourceAllocationApplicationLine::getApplicationId, current.getId());
                if (AllocationConstants.LINE_STATUS_APPROVED.equals(line.getLineStatus())) {
                    wrapper.set(ResourceAllocationApplicationLine::getApprovedQty, line.getApprovedQty());
                }
                int lineRows = lineMapper.update(null, wrapper);
                OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            }
        }
        String reason = reviewComment == null ? reviewDefaultReason(resultStatus) : reviewComment;
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.APP_STATUS_SUBMITTED, resultStatus,
                AllocationConstants.ACTION_REVIEW, operator, truncate(reason));
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getApplicationNo(),
                reviewAction, AllocationConstants.APP_STATUS_SUBMITTED, resultStatus, operator,
                reviewComment, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String reviewDefaultReason(String resultStatus) {
        if (AllocationConstants.APP_STATUS_APPROVED.equals(resultStatus)) {
            return "审核通过";
        }
        if (AllocationConstants.APP_STATUS_REJECTED.equals(resultStatus)) {
            return "审核驳回";
        }
        return "审核退回";
    }

    // ------------------------------------------------------------ 交付确认

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceAllocationApplication current,
                        List<ResourceAllocationApplicationLine> lineUpdates,
                        List<ResourceArchive> resources,
                        List<ResourceAllocation> allocations,
                        List<List<ResourceAllocationDepartment>> departmentsByAllocation,
                        List<ResourceAllocationHistory> histories,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_CONFIRMED)
                .set(ResourceAllocationApplication::getConfirmedAt, now)
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        for (int i = 0; i < allocations.size(); i++) {
            ResourceArchive resource = resources.get(i);
            ResourceAllocationApplicationLine line = lineUpdates.get(i);
            int lineRows = lineMapper.update(null, Wrappers.<ResourceAllocationApplicationLine>lambdaUpdate()
                    .set(ResourceAllocationApplicationLine::getLineStatus, AllocationConstants.LINE_STATUS_ALLOCATED)
                    .eq(ResourceAllocationApplicationLine::getId, line.getId())
                    .eq(ResourceAllocationApplicationLine::getApplicationId, current.getId())
                    .eq(ResourceAllocationApplicationLine::getLineStatus,
                            AllocationConstants.LINE_STATUS_APPROVED));
            OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            ResourceAllocation allocation = allocations.get(i);
            allocation.setId(null);
            allocation.setCompanyId(current.getCompanyId());
            allocation.setCreatedAt(now);
            try {
                allocationMapper.insert(allocation);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("分配单号已存在");
            }
            List<ResourceAllocationDepartment> departments = departmentsByAllocation.get(i);
            if (departments != null) {
                for (ResourceAllocationDepartment department : departments) {
                    department.setId(null);
                    department.setAllocationId(allocation.getId());
                    department.setCompanyId(current.getCompanyId());
                    department.setCreatedAt(now);
                    departmentMapper.insert(department);
                }
            }
            ResourceAllocationHistory history = histories.get(i);
            history.setId(null);
            history.setCompanyId(current.getCompanyId());
            history.setResourceId(resource.getId());
            history.setAllocationId(allocation.getId());
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            history.setCreatedAt(now);
            historyMapper.insert(history);
            int resourceRows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                    .set(ResourceArchive::getStatus, AllocationConstants.RESOURCE_STATUS_IN_USE)
                    .set(ResourceArchive::getAssignmentStatus, AllocationConstants.ASSIGNMENT_ALLOCATED)
                    .set(ResourceArchive::getUpdatedBy, operator.getOperatorId())
                    .set(ResourceArchive::getUpdatedAt, now)
                    .eq(ResourceArchive::getId, resource.getId())
                    .eq(ResourceArchive::getCompanyId, current.getCompanyId()));
            OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.APP_STATUS_APPROVED, AllocationConstants.APP_STATUS_CONFIRMED,
                AllocationConstants.ACTION_CONFIRM, operator,
                truncate(AllocationConstants.DEFAULT_ALLOCATE_REASON));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 撤回 / 取消

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(ResourceAllocationApplication current, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_WITHDRAWN)
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                AllocationConstants.APP_STATUS_SUBMITTED, AllocationConstants.APP_STATUS_WITHDRAWN,
                AllocationConstants.ACTION_WITHDRAW, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceAllocationApplication current, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<ResourceAllocationApplication>lambdaUpdate()
                .set(ResourceAllocationApplication::getStatus, AllocationConstants.APP_STATUS_CANCELLED)
                .set(ResourceAllocationApplication::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAllocationApplication::getUpdatedAt, now)
                .eq(ResourceAllocationApplication::getId, current.getId())
                .eq(ResourceAllocationApplication::getCompanyId, current.getCompanyId())
                .eq(ResourceAllocationApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, APP_LABEL);
        lineMapper.update(null, Wrappers.<ResourceAllocationApplicationLine>lambdaUpdate()
                .set(ResourceAllocationApplicationLine::getLineStatus, AllocationConstants.LINE_STATUS_CANCELLED)
                .eq(ResourceAllocationApplicationLine::getApplicationId, current.getId())
                .in(ResourceAllocationApplicationLine::getLineStatus,
                        AllocationConstants.LINE_STATUS_PENDING, AllocationConstants.LINE_STATUS_APPROVED));
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), AllocationConstants.APP_STATUS_CANCELLED,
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
