package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.dto.ResourceAllocationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationHistoryQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationQuery;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.service.IResourceAllocationService;
import com.bory.gad.resource.allocation.vo.ResourceAllocationDepartmentVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationHistoryVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationVO;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 办公资源正式分配关系编排（gad_resource_allocation / department / allocation_history）。
 *
 * <p>正式分配关系仅允许结束（CLOSED）、召回（RECALLED）、过期（EXPIRED）三种终止动作，均要求说明原因；
 * 共享部门行同步失效并写分配历史；当资源不再存在其他生效分配时回收资源状态为 AVAILABLE/UNASSIGNED。
 */
@Service
public class ResourceAllocationServiceImpl implements IResourceAllocationService {

    private static final String BIZ = ResourceAllocationTxService.BIZ;

    private final ResourceAllocationTxService txService;

    private final ResourceAllocationMapper allocationMapper;

    private final ResourceAllocationDepartmentMapper departmentMapper;

    private final ResourceAllocationHistoryMapper historyMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceAllocationServiceImpl(ResourceAllocationTxService txService,
                                         ResourceAllocationMapper allocationMapper,
                                         ResourceAllocationDepartmentMapper departmentMapper,
                                         ResourceAllocationHistoryMapper historyMapper,
                                         ResourceArchiveMapper archiveMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.allocationMapper = allocationMapper;
        this.departmentMapper = departmentMapper;
        this.historyMapper = historyMapper;
        this.archiveMapper = archiveMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceAllocationVO> page(ResourceAllocationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = AllocationSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceAllocation> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceAllocation>lambdaQuery()
                .eq(ResourceAllocation::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceAllocation::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceAllocation::getStatus,
                        AllocationSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getTargetType()), ResourceAllocation::getTargetType,
                        AllocationSupport.upperOrNull(query.getTargetType()))
                .eq(query.getTargetDeptId() != null,
                        ResourceAllocation::getTargetDeptId, query.getTargetDeptId())
                .eq(query.getTargetEmployeeId() != null,
                        ResourceAllocation::getTargetEmployeeId, query.getTargetEmployeeId())
                .like(StringUtils.hasText(query.getKeyword()), ResourceAllocation::getAllocationNo,
                        AllocationSupport.trimToNull(query.getKeyword()))
                .orderByDesc(ResourceAllocation::getCreatedAt)
                .orderByDesc(ResourceAllocation::getId);
        IPage<ResourceAllocation> source = allocationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceAllocationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(allocation -> {
            ResourceAllocationVO vo = new ResourceAllocationVO();
            fillVO(vo, allocation);
            return vo;
        }).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceAllocationVO detail(Long companyId, Long id) {
        ResourceAllocation allocation = requireAccessible(companyId, id, false);
        List<ResourceAllocationDepartment> departments = departmentMapper.selectList(
                Wrappers.<ResourceAllocationDepartment>lambdaQuery()
                        .eq(ResourceAllocationDepartment::getAllocationId, allocation.getId())
                        .orderByAsc(ResourceAllocationDepartment::getId));
        ResourceAllocationVO vo = new ResourceAllocationVO();
        fillVO(vo, allocation);
        vo.setDepartments(departments == null ? List.of()
                : departments.stream().map(this::toDepartmentVO).collect(Collectors.toList()));
        return vo;
    }

    @Override
    public IPage<ResourceAllocationHistoryVO> history(ResourceAllocationHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = AllocationSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceAllocationHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceAllocationHistory>lambdaQuery()
                .eq(ResourceAllocationHistory::getCompanyId, companyId)
                .eq(query.getResourceId() != null,
                        ResourceAllocationHistory::getResourceId, query.getResourceId())
                .eq(query.getAllocationId() != null,
                        ResourceAllocationHistory::getAllocationId, query.getAllocationId())
                .eq(StringUtils.hasText(query.getChangeType()), ResourceAllocationHistory::getChangeType,
                        AllocationSupport.upperOrNull(query.getChangeType()))
                .orderByDesc(ResourceAllocationHistory::getOperatedAt)
                .orderByDesc(ResourceAllocationHistory::getId);
        IPage<ResourceAllocationHistory> source = historyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceAllocationHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toHistoryVO).collect(Collectors.toList()));
        return result;
    }

    // ------------------------------------------------------------ 终止动作

    @Override
    public void end(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey) {
        terminate(companyId, id, request, rawKey, AllocationConstants.ALLOCATION_STATUS_CLOSED,
                AllocationConstants.CHANGE_TYPE_CLOSE, AllocationConstants.ACTION_END, "结束原因", "结束");
    }

    @Override
    public void recall(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey) {
        terminate(companyId, id, request, rawKey, AllocationConstants.ALLOCATION_STATUS_RECALLED,
                AllocationConstants.CHANGE_TYPE_RECALL, AllocationConstants.ACTION_RECALL, "召回原因", "召回");
    }

    @Override
    public void expire(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey) {
        terminate(companyId, id, request, rawKey, AllocationConstants.ALLOCATION_STATUS_EXPIRED,
                AllocationConstants.CHANGE_TYPE_EXPIRE, AllocationConstants.ACTION_EXPIRE, "过期原因", "标记过期");
    }

    private void terminate(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey,
                           String targetStatus, String changeType, String actionCode,
                           String reasonLabel, String actionLabel) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "分配关系ID");
        String reason = ValueFormats.requireText(
                request == null ? null
                        : AllocationSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                reasonLabel, AllocationConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, actionCode,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(allocationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocation current = requireAccessible(resolvedCompanyId, allocationId, true);
        if (!AllocationConstants.ALLOCATION_STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("仅生效中的分配关系允许" + actionLabel
                    + "，当前状态：" + current.getStatus());
        }
        ResourceArchive resource = archiveMapper.selectById(current.getResourceId());
        if (resource == null || !resolvedCompanyId.equals(resource.getCompanyId())) {
            throw new ServiceException("分配资源不存在或无权访问");
        }
        Long otherActive = allocationMapper.selectCount(Wrappers.<ResourceAllocation>lambdaQuery()
                .eq(ResourceAllocation::getCompanyId, resolvedCompanyId)
                .eq(ResourceAllocation::getResourceId, current.getResourceId())
                .eq(ResourceAllocation::getStatus, AllocationConstants.ALLOCATION_STATUS_ACTIVE)
                .ne(ResourceAllocation::getId, current.getId()));
        ResourceArchive resourceToRelease = (otherActive == null || otherActive <= 0L) ? resource : null;
        txService.terminate(current, targetStatus, changeType, actionCode, reason, resourceToRelease,
                operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceAllocation requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        Long allocationId = ValueFormats.requireId(id, "分配关系ID");
        ResourceAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !resolvedCompanyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("资源分配关系不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return allocation;
    }

    private static void fillVO(ResourceAllocationVO vo, ResourceAllocation allocation) {
        vo.setId(ValueFormats.id(allocation.getId()));
        vo.setCompanyId(ValueFormats.id(allocation.getCompanyId()));
        vo.setAllocationNo(allocation.getAllocationNo());
        vo.setResourceId(ValueFormats.id(allocation.getResourceId()));
        vo.setApplicationId(ValueFormats.id(allocation.getApplicationId()));
        vo.setApplicationLineId(ValueFormats.id(allocation.getApplicationLineId()));
        vo.setAllocationType(allocation.getAllocationType());
        vo.setTargetType(allocation.getTargetType());
        vo.setTargetDeptId(ValueFormats.id(allocation.getTargetDeptId()));
        vo.setTargetEmployeeId(ValueFormats.id(allocation.getTargetEmployeeId()));
        vo.setTargetLocationId(ValueFormats.id(allocation.getTargetLocationId()));
        vo.setAllocatedQty(ValueFormats.decimal(allocation.getAllocatedQty()));
        vo.setValidFrom(ValueFormats.dateTime(allocation.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(allocation.getValidTo()));
        vo.setStatus(allocation.getStatus());
        vo.setManagerDeptId(ValueFormats.id(allocation.getManagerDeptId()));
        vo.setManagerEmployeeId(ValueFormats.id(allocation.getManagerEmployeeId()));
        vo.setConfirmedBy(ValueFormats.id(allocation.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(allocation.getConfirmedAt()));
        vo.setEndedBy(ValueFormats.id(allocation.getEndedBy()));
        vo.setEndedAt(ValueFormats.dateTime(allocation.getEndedAt()));
        vo.setEndReason(allocation.getEndReason());
        vo.setCreatedAt(ValueFormats.dateTime(allocation.getCreatedAt()));
    }

    private ResourceAllocationDepartmentVO toDepartmentVO(ResourceAllocationDepartment department) {
        ResourceAllocationDepartmentVO vo = new ResourceAllocationDepartmentVO();
        vo.setId(ValueFormats.id(department.getId()));
        vo.setAllocationId(ValueFormats.id(department.getAllocationId()));
        vo.setCompanyId(ValueFormats.id(department.getCompanyId()));
        vo.setDeptId(ValueFormats.id(department.getDeptId()));
        vo.setUsageScope(department.getUsageScope());
        vo.setValidFrom(ValueFormats.dateTime(department.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(department.getValidTo()));
        vo.setStatus(department.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(department.getCreatedAt()));
        return vo;
    }

    private ResourceAllocationHistoryVO toHistoryVO(ResourceAllocationHistory history) {
        ResourceAllocationHistoryVO vo = new ResourceAllocationHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setResourceId(ValueFormats.id(history.getResourceId()));
        vo.setAllocationId(ValueFormats.id(history.getAllocationId()));
        vo.setChangeType(history.getChangeType());
        vo.setBeforeSnapshot(history.getBeforeSnapshot());
        vo.setAfterSnapshot(history.getAfterSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setSourceType(history.getSourceType());
        vo.setSourceId(ValueFormats.id(history.getSourceId()));
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }
}
