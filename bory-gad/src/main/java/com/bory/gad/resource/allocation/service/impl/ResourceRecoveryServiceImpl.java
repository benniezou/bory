package com.bory.gad.resource.allocation.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceRecovery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryQuery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceRecoveryMapper;
import com.bory.gad.resource.allocation.service.IResourceRecoveryService;
import com.bory.gad.resource.allocation.vo.ResourceRecoveryVO;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 办公资源回收记录编排（gad_resource_recovery）。
 *
 * <p>流程：DRAFT 草稿维护 → SUBMITTED 提交 → CONFIRMED 确认或 REJECTED 驳回；DRAFT/SUBMITTED 允许取消。
 * 确认时回收资源为 AVAILABLE/UNASSIGNED/UNASSIGNED，关联的生效分配同步召回并写分配历史；
 * 驳回与取消必须说明原因。
 */
@Service
public class ResourceRecoveryServiceImpl implements IResourceRecoveryService {

    private static final String BIZ = ResourceRecoveryTxService.BIZ;

    private final ResourceRecoveryTxService txService;

    private final ResourceRecoveryMapper recoveryMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceAllocationMapper allocationMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceRecoveryServiceImpl(ResourceRecoveryTxService txService,
                                       ResourceRecoveryMapper recoveryMapper,
                                       ResourceArchiveMapper archiveMapper,
                                       ResourceAllocationMapper allocationMapper,
                                       BusinessNumberGenerator numberGenerator,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.recoveryMapper = recoveryMapper;
        this.archiveMapper = archiveMapper;
        this.allocationMapper = allocationMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceRecoveryVO> page(ResourceRecoveryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = AllocationSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceRecovery> page = new Page<>(pageNum, pageSize);
        String keyword = AllocationSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceRecovery>lambdaQuery()
                .eq(ResourceRecovery::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceRecovery::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceRecovery::getStatus,
                        AllocationSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getRecoveryType()), ResourceRecovery::getRecoveryType,
                        AllocationSupport.upperOrNull(query.getRecoveryType()))
                .and(keyword != null, w -> w
                        .like(ResourceRecovery::getRecoveryNo, keyword)
                        .or()
                        .like(ResourceRecovery::getRecoveryReason, keyword))
                .orderByDesc(ResourceRecovery::getCreatedAt)
                .orderByDesc(ResourceRecovery::getId);
        IPage<ResourceRecovery> source = recoveryMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceRecoveryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(recovery -> {
            ResourceRecoveryVO vo = new ResourceRecoveryVO();
            fillVO(vo, recovery);
            return vo;
        }).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceRecoveryVO detail(Long companyId, Long id) {
        ResourceRecovery recovery = requireAccessible(companyId, id, false);
        ResourceRecoveryVO vo = new ResourceRecoveryVO();
        fillVO(vo, recovery);
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceRecoveryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceRecovery recovery = buildFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CREATE,
                AllocationSupport.str(companyId), recoveryFingerprint(recovery)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireRecoverableResource(companyId, recovery.getResourceId());
        requireMatchingAllocation(companyId, recovery);
        String recoveryNo = numberGenerator.next(AllocationConstants.NUMBER_RECOVERY, null);
        if (!StringUtils.hasText(recoveryNo)) {
            throw new ServiceException("回收单号生成失败");
        }
        recovery.setCompanyId(companyId);
        recovery.setRecoveryNo(recoveryNo);
        recovery.setStatus(AllocationConstants.RECOVERY_STATUS_DRAFT);
        return String.valueOf(txService.create(recovery, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceRecoveryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceRecovery patch = buildFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_UPDATE,
                AllocationSupport.str(recoveryId), AllocationSupport.str(companyId),
                recoveryFingerprint(patch)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceRecovery current = requireAccessible(companyId, recoveryId, true);
        if (!AllocationConstants.RECOVERY_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的回收记录允许修改，当前状态：" + current.getStatus());
        }
        requireRecoverableResource(companyId, patch.getResourceId());
        requireMatchingAllocation(companyId, patch);
        patch.setId(current.getId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_SUBMIT,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(recoveryId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceRecovery current = requireAccessible(resolvedCompanyId, recoveryId, true);
        if (!AllocationConstants.RECOVERY_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的回收记录允许提交，当前状态：" + current.getStatus());
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CONFIRM,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(recoveryId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceRecovery current = requireAccessible(resolvedCompanyId, recoveryId, true);
        if (!AllocationConstants.RECOVERY_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的回收记录允许确认，当前状态：" + current.getStatus());
        }
        ResourceArchive resource = requireRecoverableResource(resolvedCompanyId, current.getResourceId());
        ResourceAllocation allocation = requireMatchingAllocation(resolvedCompanyId, current);
        ResourceAllocation activeAllocation = allocation != null
                && AllocationConstants.ALLOCATION_STATUS_ACTIVE.equals(allocation.getStatus())
                ? allocation : null;
        txService.confirm(current, resource, activeAllocation, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, ResourceRecoveryActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        String reason = ValueFormats.requireText(
                request == null ? null
                        : AllocationSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "驳回原因", AllocationConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_REJECT,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(recoveryId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceRecovery current = requireAccessible(resolvedCompanyId, recoveryId, true);
        if (!AllocationConstants.RECOVERY_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的回收记录允许驳回，当前状态：" + current.getStatus());
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceRecoveryActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        String reason = ValueFormats.requireText(
                request == null ? null
                        : AllocationSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "取消原因", AllocationConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CANCEL,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(recoveryId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceRecovery current = requireAccessible(resolvedCompanyId, recoveryId, true);
        if (!AllocationConstants.RECOVERY_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消回收记录：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceRecovery requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        Long recoveryId = ValueFormats.requireId(id, "回收记录ID");
        ResourceRecovery recovery = recoveryMapper.selectById(recoveryId);
        if (recovery == null || !resolvedCompanyId.equals(recovery.getCompanyId())) {
            throw new ServiceException("资源回收记录不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return recovery;
    }

    private ResourceArchive requireRecoverableResource(Long companyId, Long resourceId) {
        if (resourceId == null) {
            throw new ServiceException("回收资源不能为空");
        }
        ResourceArchive resource = archiveMapper.selectById(resourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("回收资源不存在或无权访问");
        }
        if (AllocationConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许回收：" + resource.getStatus());
        }
        return resource;
    }

    private ResourceAllocation requireMatchingAllocation(Long companyId, ResourceRecovery recovery) {
        if (recovery.getAllocationId() == null) {
            return null;
        }
        ResourceAllocation allocation = allocationMapper.selectById(recovery.getAllocationId());
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("分配关系不存在或无权访问");
        }
        if (!recovery.getResourceId().equals(allocation.getResourceId())) {
            throw new ServiceException("分配关系与回收资源不匹配");
        }
        return allocation;
    }

    private static ResourceRecovery buildFields(ResourceRecoveryUpsertRequest request) {
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "回收资源ID");
        AllocationSupport.checkOptionalId(request.getAllocationId(), "分配关系ID");
        String recoveryType = AllocationSupport.normalizeRequired(request.getRecoveryType(),
                AllocationConstants.RECOVERY_TYPES, "回收类型");
        String recoveryReason = ValueFormats.requireText(request.getRecoveryReason(), "回收原因",
                AllocationConstants.REASON_MAX_LEN);
        AllocationSupport.checkOptionalId(request.getRecoveryLocationId(), "回收存放地点ID");
        String resourceCondition = ValueFormats.trimToNull(request.getResourceCondition(),
                AllocationConstants.CONDITION_MAX_LEN, "资源状况");
        ResourceRecovery recovery = new ResourceRecovery();
        recovery.setResourceId(resourceId);
        recovery.setAllocationId(request.getAllocationId());
        recovery.setRecoveryType(recoveryType);
        recovery.setRecoveryReason(recoveryReason);
        recovery.setRecoveryLocationId(request.getRecoveryLocationId());
        recovery.setResourceCondition(resourceCondition);
        return recovery;
    }

    private static String recoveryFingerprint(ResourceRecovery recovery) {
        return String.join("|",
                AllocationSupport.str(recovery.getResourceId()),
                AllocationSupport.str(recovery.getAllocationId()),
                AllocationSupport.str(recovery.getRecoveryType()),
                AllocationSupport.str(recovery.getRecoveryReason()),
                AllocationSupport.str(recovery.getRecoveryLocationId()),
                AllocationSupport.str(recovery.getResourceCondition()));
    }

    private static void fillVO(ResourceRecoveryVO vo, ResourceRecovery recovery) {
        vo.setId(ValueFormats.id(recovery.getId()));
        vo.setCompanyId(ValueFormats.id(recovery.getCompanyId()));
        vo.setRecoveryNo(recovery.getRecoveryNo());
        vo.setResourceId(ValueFormats.id(recovery.getResourceId()));
        vo.setAllocationId(ValueFormats.id(recovery.getAllocationId()));
        vo.setRecoveryType(recovery.getRecoveryType());
        vo.setRecoveryReason(recovery.getRecoveryReason());
        vo.setRecoveryLocationId(ValueFormats.id(recovery.getRecoveryLocationId()));
        vo.setResourceCondition(recovery.getResourceCondition());
        vo.setStatus(recovery.getStatus());
        vo.setRecoveredBy(ValueFormats.id(recovery.getRecoveredBy()));
        vo.setRecoveredAt(ValueFormats.dateTime(recovery.getRecoveredAt()));
        vo.setConfirmedBy(ValueFormats.id(recovery.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(recovery.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(recovery.getCreatedAt()));
    }
}
