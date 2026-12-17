package com.bory.gad.resource.usage.service.impl;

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
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceInspection;
import com.bory.gad.resource.usage.dto.ResourceInspectionActionRequest;
import com.bory.gad.resource.usage.dto.ResourceInspectionQuery;
import com.bory.gad.resource.usage.dto.ResourceInspectionUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceInspectionMapper;
import com.bory.gad.resource.usage.service.IResourceInspectionService;
import com.bory.gad.resource.usage.vo.ResourceInspectionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 办公资源检查记录编排（gad_resource_inspection）。
 *
 * <p>检查记录创建即完成（status 固定 COMPLETED，不接受其他初始状态）：检查人默认当前操作人，
 * 检查结果必填；FAIL/CONDITIONAL 必须填写检查发现。已取消记录禁止修改与重复取消；
 * 修改不改变 status 且保持 resource_id/inspection_no/company_id 不可变。
 */
@Service
public class ResourceInspectionServiceImpl implements IResourceInspectionService {

    private static final String BIZ = ResourceInspectionTxService.BIZ;

    private final ResourceInspectionTxService txService;

    private final ResourceInspectionMapper inspectionMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceInspectionServiceImpl(ResourceInspectionTxService txService,
                                         ResourceInspectionMapper inspectionMapper,
                                         ResourceArchiveMapper archiveMapper,
                                         BusinessNumberGenerator numberGenerator,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.inspectionMapper = inspectionMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceInspectionVO> page(ResourceInspectionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = UsageSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceInspection> page = new Page<>(pageNum, pageSize);
        String keyword = UsageSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceInspection>lambdaQuery()
                .eq(ResourceInspection::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceInspection::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceInspection::getStatus,
                        UsageSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getInspectionType()), ResourceInspection::getInspectionType,
                        UsageSupport.upperOrNull(query.getInspectionType()))
                .eq(StringUtils.hasText(query.getResultStatus()), ResourceInspection::getResultStatus,
                        UsageSupport.upperOrNull(query.getResultStatus()))
                .like(keyword != null, ResourceInspection::getInspectionNo, keyword)
                .orderByDesc(ResourceInspection::getInspectedAt)
                .orderByDesc(ResourceInspection::getCreatedAt)
                .orderByDesc(ResourceInspection::getId);
        IPage<ResourceInspection> source = inspectionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceInspectionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(ResourceInspectionServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceInspectionVO detail(Long companyId, Long id) {
        ResourceInspection inspection = requireAccessible(companyId, id, false);
        return toVO(inspection);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceInspectionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "检查资源ID");
        String inspectionType = UsageSupport.normalizeRequired(request.getInspectionType(),
                UsageConstants.INSPECTION_TYPES, "检查类型");
        Long inspectorId = resolveInspectorId(request.getInspectorId(), operator);
        String resultStatus = UsageSupport.normalizeRequired(request.getResultStatus(),
                UsageConstants.INSPECTION_RESULT_STATUSES, "检查结果");
        String findingDescription = ValueFormats.trimToNull(request.getFindingDescription(),
                UsageConstants.FINDING_MAX_LEN, "检查发现");
        requireFindingWhenNeeded(resultStatus, findingDescription);
        String correctiveAction = ValueFormats.trimToNull(request.getCorrectiveAction(),
                UsageConstants.CORRECTIVE_MAX_LEN, "整改措施");
        if (request.getStatus() != null) {
            String normalizedStatus = UsageSupport.upperOrNull(request.getStatus());
            if (normalizedStatus != null
                    && !UsageConstants.INSPECTION_STATUS_COMPLETED.equals(normalizedStatus)) {
                throw new ServiceException("检查记录创建时状态只能为 COMPLETED");
            }
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CREATE,
                UsageSupport.str(companyId), UsageSupport.str(resourceId), inspectionType,
                UsageSupport.str(request.getPlannedAt()), UsageSupport.str(request.getInspectedAt()),
                UsageSupport.str(inspectorId), resultStatus, UsageSupport.str(findingDescription),
                UsageSupport.str(correctiveAction), UsageSupport.str(request.getNextInspectionAt()),
                UsageSupport.str(request.getRuleVersion())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireInspectableResource(companyId, resourceId);
        String inspectionNo = numberGenerator.next(UsageConstants.NUMBER_INSPECTION, null);
        if (!StringUtils.hasText(inspectionNo)) {
            throw new ServiceException("检查单号生成失败");
        }
        ResourceInspection inspection = new ResourceInspection();
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo(inspectionNo);
        inspection.setResourceId(resourceId);
        inspection.setInspectionType(inspectionType);
        inspection.setPlannedAt(request.getPlannedAt());
        inspection.setInspectedAt(request.getInspectedAt() == null
                ? LocalDateTime.now() : request.getInspectedAt());
        inspection.setInspectorId(inspectorId);
        inspection.setResultStatus(resultStatus);
        inspection.setFindingDescription(findingDescription);
        inspection.setCorrectiveAction(correctiveAction);
        inspection.setNextInspectionAt(request.getNextInspectionAt());
        inspection.setRuleVersion(request.getRuleVersion());
        inspection.setStatus(UsageConstants.INSPECTION_STATUS_COMPLETED);
        return String.valueOf(txService.create(inspection, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceInspectionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String inspectionType = UsageSupport.normalizeRequired(request.getInspectionType(),
                UsageConstants.INSPECTION_TYPES, "检查类型");
        Long inspectorId = resolveInspectorId(request.getInspectorId(), operator);
        String resultStatus = UsageSupport.normalizeRequired(request.getResultStatus(),
                UsageConstants.INSPECTION_RESULT_STATUSES, "检查结果");
        String findingDescription = ValueFormats.trimToNull(request.getFindingDescription(),
                UsageConstants.FINDING_MAX_LEN, "检查发现");
        requireFindingWhenNeeded(resultStatus, findingDescription);
        String correctiveAction = ValueFormats.trimToNull(request.getCorrectiveAction(),
                UsageConstants.CORRECTIVE_MAX_LEN, "整改措施");
        ResourceInspection patch = new ResourceInspection();
        patch.setInspectionType(inspectionType);
        patch.setPlannedAt(request.getPlannedAt());
        patch.setInspectedAt(request.getInspectedAt());
        patch.setInspectorId(inspectorId);
        patch.setResultStatus(resultStatus);
        patch.setFindingDescription(findingDescription);
        patch.setCorrectiveAction(correctiveAction);
        patch.setNextInspectionAt(request.getNextInspectionAt());
        patch.setRuleVersion(request.getRuleVersion());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_UPDATE,
                UsageSupport.str(inspectionId), UsageSupport.str(companyId), inspectionType,
                UsageSupport.str(patch.getPlannedAt()), UsageSupport.str(patch.getInspectedAt()),
                UsageSupport.str(inspectorId), resultStatus, UsageSupport.str(findingDescription),
                UsageSupport.str(correctiveAction), UsageSupport.str(patch.getNextInspectionAt()),
                UsageSupport.str(patch.getRuleVersion())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceInspection current = requireAccessible(companyId, inspectionId, true);
        if (UsageConstants.INSPECTION_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("已取消的检查记录不允许修改");
        }
        patch.setId(current.getId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceInspectionActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        String reason = request == null ? null
                : ValueFormats.trimToNull(UsageSupport.firstNonBlank(request.getChangeReason(),
                        request.getReason()), UsageConstants.REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CANCEL,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(inspectionId),
                UsageSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceInspection current = requireAccessible(resolvedCompanyId, inspectionId, true);
        if (UsageConstants.INSPECTION_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("检查记录已取消，不能重复取消");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceInspection requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        ResourceInspection inspection = inspectionMapper.selectById(inspectionId);
        if (inspection == null || !resolvedCompanyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查记录不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return inspection;
    }

    private ResourceArchive requireInspectableResource(Long companyId, Long resourceId) {
        ResourceArchive resource = archiveMapper.selectById(resourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("检查资源不存在或无权访问");
        }
        if (UsageConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许检查：" + resource.getStatus());
        }
        return resource;
    }

    private static Long resolveInspectorId(Long inspectorId, OperatorContext operator) {
        if (inspectorId == null) {
            return operator.getOperatorId();
        }
        return ValueFormats.requireId(inspectorId, "检查人ID");
    }

    private static void requireFindingWhenNeeded(String resultStatus, String findingDescription) {
        if (UsageConstants.INSPECTION_FINDING_REQUIRED_RESULTS.contains(resultStatus)
                && findingDescription == null) {
            throw new ServiceException("不合格/有条件通过须填写检查发现");
        }
    }

    private static ResourceInspectionVO toVO(ResourceInspection inspection) {
        ResourceInspectionVO vo = new ResourceInspectionVO();
        vo.setId(ValueFormats.id(inspection.getId()));
        vo.setCompanyId(ValueFormats.id(inspection.getCompanyId()));
        vo.setInspectionNo(inspection.getInspectionNo());
        vo.setResourceId(ValueFormats.id(inspection.getResourceId()));
        vo.setInspectionType(inspection.getInspectionType());
        vo.setPlannedAt(ValueFormats.dateTime(inspection.getPlannedAt()));
        vo.setInspectedAt(ValueFormats.dateTime(inspection.getInspectedAt()));
        vo.setInspectorId(ValueFormats.id(inspection.getInspectorId()));
        vo.setResultStatus(inspection.getResultStatus());
        vo.setFindingDescription(inspection.getFindingDescription());
        vo.setCorrectiveAction(inspection.getCorrectiveAction());
        vo.setNextInspectionAt(ValueFormats.dateTime(inspection.getNextInspectionAt()));
        vo.setRuleVersion(inspection.getRuleVersion());
        vo.setStatus(inspection.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(inspection.getCreatedAt()));
        return vo;
    }
}
