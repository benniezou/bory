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
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplication;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplicationLine;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationConfirmRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationLineDecision;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationLineRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationReviewRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationMapper;
import com.bory.gad.resource.allocation.service.IResourceAllocationApplicationService;
import com.bory.gad.resource.allocation.vo.ResourceAllocationApplicationLineVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationApplicationVO;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 办公资源分配申请编排（gad_resource_allocation_application / line）。
 *
 * <p>流程：DRAFT/RETURNED 草稿维护 → SUBMITTED 提交 → APPROVED/REJECTED/RETURNED 审核（审核人不得为申请人或制单人）；
 * 撤回仅申请人且仅 SUBMITTED；取消允许申请人或制单人。审核通过后交付确认（确认人不得为审核人）按通过明细生成正式分配关系、
 * 共享部门行与分配历史，回写资源状态为 IN_USE/ALLOCATED。
 */
@Service
public class ResourceAllocationApplicationServiceImpl implements IResourceAllocationApplicationService {

    private static final String BIZ = ResourceAllocationApplicationTxService.BIZ;

    private final ResourceAllocationApplicationTxService txService;

    private final ResourceAllocationApplicationMapper applicationMapper;

    private final ResourceAllocationApplicationLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceAllocationApplicationServiceImpl(ResourceAllocationApplicationTxService txService,
                                                    ResourceAllocationApplicationMapper applicationMapper,
                                                    ResourceAllocationApplicationLineMapper lineMapper,
                                                    ResourceArchiveMapper archiveMapper,
                                                    BusinessNumberGenerator numberGenerator,
                                                    IdempotencyGuard idempotencyGuard,
                                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceAllocationApplicationVO> page(ResourceAllocationApplicationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = AllocationSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceAllocationApplication> page = new Page<>(pageNum, pageSize);
        String keyword = AllocationSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceAllocationApplication>lambdaQuery()
                .eq(ResourceAllocationApplication::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getApplicationType()),
                        ResourceAllocationApplication::getApplicationType,
                        AllocationSupport.upperOrNull(query.getApplicationType()))
                .eq(StringUtils.hasText(query.getTargetType()),
                        ResourceAllocationApplication::getTargetType,
                        AllocationSupport.upperOrNull(query.getTargetType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceAllocationApplication::getStatus,
                        AllocationSupport.upperOrNull(query.getStatus()))
                .eq(query.getApplicantId() != null,
                        ResourceAllocationApplication::getApplicantId, query.getApplicantId())
                .and(keyword != null, w -> w
                        .like(ResourceAllocationApplication::getApplicationNo, keyword)
                        .or()
                        .like(ResourceAllocationApplication::getPurpose, keyword))
                .orderByDesc(ResourceAllocationApplication::getCreatedAt)
                .orderByDesc(ResourceAllocationApplication::getId);
        IPage<ResourceAllocationApplication> source = applicationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceAllocationApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(application -> {
            ResourceAllocationApplicationVO vo = new ResourceAllocationApplicationVO();
            fillVO(vo, application);
            return vo;
        }).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceAllocationApplicationVO detail(Long companyId, Long id) {
        ResourceAllocationApplication application = requireAccessible(companyId, id, false);
        List<ResourceAllocationApplicationLine> lines = loadLines(application.getId());
        ResourceAllocationApplicationVO vo = new ResourceAllocationApplicationVO();
        fillVO(vo, application);
        vo.setLines(lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceAllocationApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceAllocationApplication application = buildFields(request);
        List<LineInput> lineInputs = normalizeLineInputs(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CREATE,
                AllocationSupport.str(companyId), applicationFingerprint(application),
                lineInputsFingerprint(lineInputs)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        List<ResourceAllocationApplicationLine> lines = enrichLines(companyId, lineInputs);
        String applicationNo = numberGenerator.next(AllocationConstants.NUMBER_APPLICATION, null);
        if (!StringUtils.hasText(applicationNo)) {
            throw new ServiceException("分配申请单号生成失败");
        }
        application.setCompanyId(companyId);
        application.setApplicationNo(applicationNo);
        application.setStatus(AllocationConstants.APP_STATUS_DRAFT);
        application.setApplicantId(operator.getOperatorId());
        return String.valueOf(txService.create(application, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceAllocationApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceAllocationApplication patch = buildFields(request);
        boolean replaceLines = request.getLines() != null;
        List<LineInput> lineInputs = replaceLines ? normalizeLineInputs(request.getLines()) : null;
        String key = idempotencyGuard.requireKey(rawKey);
        String linesFp = replaceLines ? lineInputsFingerprint(lineInputs) : "NULL";
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_UPDATE,
                AllocationSupport.str(applicationId), AllocationSupport.str(companyId),
                applicationFingerprint(patch), linesFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(companyId, applicationId, true);
        if (!AllocationConstants.APP_EDITABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅草稿或退回状态的分配申请允许修改，当前状态：" + current.getStatus());
        }
        List<ResourceAllocationApplicationLine> lines = replaceLines
                ? enrichLines(companyId, lineInputs) : null;
        patch.setId(current.getId());
        txService.update(current, patch, lines, replaceLines, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_SUBMIT,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(applicationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(resolvedCompanyId, applicationId, true);
        if (!AllocationConstants.APP_SUBMITTABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅草稿或退回状态的分配申请允许提交，当前状态：" + current.getStatus());
        }
        if (current.getApplicantId() == null
                || !current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅申请人可提交分配申请");
        }
        Long lineCount = lineMapper.selectCount(Wrappers.<ResourceAllocationApplicationLine>lambdaQuery()
                .eq(ResourceAllocationApplicationLine::getApplicationId, current.getId()));
        if (lineCount == null || lineCount <= 0L) {
            throw new ServiceException("分配申请明细不能为空");
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void review(Long companyId, Long id, ResourceAllocationApplicationReviewRequest request,
                       String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        String reviewResult = AllocationSupport.normalizeRequired(request.getReviewResult(),
                AllocationConstants.REVIEW_RESULTS, "审核结果");
        String reviewComment = ValueFormats.trimToNull(request.getReviewComment(),
                AllocationConstants.REVIEW_COMMENT_MAX_LEN, "审核意见");
        Map<Long, BigDecimal> decisions = normalizeDecisions(request.getLineDecisions());
        if (!AllocationConstants.REVIEW_APPROVED.equals(reviewResult) && !decisions.isEmpty()) {
            throw new ServiceException("仅审核通过时允许调整明细批准数量");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_REVIEW,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(applicationId),
                reviewResult, AllocationSupport.str(reviewComment), decisionsFingerprint(decisions)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(resolvedCompanyId, applicationId, true);
        if (!AllocationConstants.APP_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的分配申请允许审核，当前状态：" + current.getStatus());
        }
        Long operatorId = operator.getOperatorId();
        if ((current.getApplicantId() != null && current.getApplicantId().equals(operatorId))
                || (current.getCreatedBy() != null && current.getCreatedBy().equals(operatorId))) {
            throw new ServiceException("审核人不得为申请人或制单人");
        }
        List<ResourceAllocationApplicationLine> existingLines = loadLines(current.getId());
        List<ResourceAllocationApplicationLine> lineUpdates = new ArrayList<>();
        String resultStatus;
        String reviewAction;
        if (AllocationConstants.REVIEW_APPROVED.equals(reviewResult)) {
            if (existingLines.isEmpty()) {
                throw new ServiceException("分配申请明细不能为空");
            }
            Set<Long> lineIds = new HashSet<>();
            for (ResourceAllocationApplicationLine line : existingLines) {
                lineIds.add(line.getId());
            }
            for (Long decisionLineId : decisions.keySet()) {
                if (!lineIds.contains(decisionLineId)) {
                    throw new ServiceException("审核明细决策不属于当前分配申请：" + decisionLineId);
                }
            }
            for (ResourceAllocationApplicationLine line : existingLines) {
                BigDecimal requested = line.getRequestedQty() == null
                        ? BigDecimal.ONE : line.getRequestedQty();
                BigDecimal approved;
                if (decisions.containsKey(line.getId())) {
                    BigDecimal decided = decisions.get(line.getId());
                    approved = decided == null ? requested : decided;
                } else {
                    approved = requested;
                }
                if (approved.compareTo(BigDecimal.ZERO) <= 0 || approved.compareTo(requested) > 0) {
                    throw new ServiceException("批准数量必须大于 0 且不超过申请数量");
                }
                ResourceAllocationApplicationLine lineUpdate = new ResourceAllocationApplicationLine();
                lineUpdate.setId(line.getId());
                lineUpdate.setLineStatus(AllocationConstants.LINE_STATUS_APPROVED);
                lineUpdate.setApprovedQty(approved);
                lineUpdates.add(lineUpdate);
            }
            resultStatus = AllocationConstants.APP_STATUS_APPROVED;
            reviewAction = AllocationConstants.REVIEW_ACTION_APPROVE;
        } else if (AllocationConstants.REVIEW_REJECTED.equals(reviewResult)) {
            for (ResourceAllocationApplicationLine line : existingLines) {
                ResourceAllocationApplicationLine lineUpdate = new ResourceAllocationApplicationLine();
                lineUpdate.setId(line.getId());
                lineUpdate.setLineStatus(AllocationConstants.LINE_STATUS_REJECTED);
                lineUpdates.add(lineUpdate);
            }
            resultStatus = AllocationConstants.APP_STATUS_REJECTED;
            reviewAction = AllocationConstants.REVIEW_ACTION_REJECT;
        } else {
            resultStatus = AllocationConstants.APP_STATUS_RETURNED;
            reviewAction = AllocationConstants.REVIEW_ACTION_RETURN;
        }
        txService.review(current, resultStatus, reviewComment, lineUpdates, reviewAction, operator, key,
                fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, ResourceAllocationApplicationConfirmRequest request,
                        String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        List<Long> targetDeptIds = normalizeTargetDeptIds(request == null ? null : request.getTargetDeptIds());
        String deptFp = targetDeptIds.isEmpty() ? "NA"
                : AllocationSupport.listFingerprint(targetDeptIds.stream().map(String::valueOf)
                        .collect(Collectors.toList()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CONFIRM,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(applicationId), deptFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(resolvedCompanyId, applicationId, true);
        if (!AllocationConstants.APP_STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审核通过状态的分配申请允许交付确认，当前状态：" + current.getStatus());
        }
        if (current.getReviewerId() != null
                && current.getReviewerId().equals(operator.getOperatorId())) {
            throw new ServiceException("交付确认人不得为审核人");
        }
        List<Long> deptIds = resolveConfirmDeptIds(current, targetDeptIds);
        List<ResourceAllocationApplicationLine> lines = loadLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("分配申请明细不能为空");
        }
        for (ResourceAllocationApplicationLine line : lines) {
            if (!AllocationConstants.LINE_STATUS_APPROVED.equals(line.getLineStatus())) {
                throw new ServiceException("存在未审核通过的分配申请明细，无法交付确认");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        List<ResourceArchive> resources = new ArrayList<>();
        List<ResourceAllocation> allocations = new ArrayList<>();
        List<List<ResourceAllocationDepartment>> departmentsByAllocation = new ArrayList<>();
        List<ResourceAllocationHistory> histories = new ArrayList<>();
        for (ResourceAllocationApplicationLine line : lines) {
            ResourceArchive resource = requireAllocatableResource(resolvedCompanyId, line.getResourceId());
            if (resource.getManagerDeptId() == null) {
                throw new ServiceException("资源未设置管理部门，无法确认分配：" + resource.getResourceCode());
            }
            BigDecimal qty = line.getApprovedQty() != null ? line.getApprovedQty() : line.getRequestedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("分配数量必须大于 0");
            }
            String allocationNo = numberGenerator.next(AllocationConstants.NUMBER_ALLOCATION, null);
            if (!StringUtils.hasText(allocationNo)) {
                throw new ServiceException("分配单号生成失败");
            }
            ResourceAllocation allocation = new ResourceAllocation();
            allocation.setAllocationNo(allocationNo);
            allocation.setResourceId(resource.getId());
            allocation.setApplicationId(current.getId());
            allocation.setApplicationLineId(line.getId());
            allocation.setAllocationType(current.getApplicationType());
            allocation.setTargetType(current.getTargetType());
            allocation.setTargetDeptId(current.getTargetDeptId());
            allocation.setTargetEmployeeId(current.getTargetEmployeeId());
            allocation.setTargetLocationId(current.getTargetLocationId());
            allocation.setAllocatedQty(qty);
            allocation.setValidFrom(now);
            allocation.setValidTo(current.getExpectedEndAt());
            allocation.setStatus(AllocationConstants.ALLOCATION_STATUS_ACTIVE);
            allocation.setManagerDeptId(resource.getManagerDeptId());
            allocation.setManagerEmployeeId(resource.getManagerEmployeeId());
            allocation.setConfirmedBy(operator.getOperatorId());
            allocation.setConfirmedAt(now);
            resources.add(resource);
            allocations.add(allocation);
            List<ResourceAllocationDepartment> departments = new ArrayList<>();
            for (Long deptId : deptIds) {
                ResourceAllocationDepartment department = new ResourceAllocationDepartment();
                department.setDeptId(deptId);
                department.setUsageScope(null);
                department.setValidFrom(now);
                department.setValidTo(null);
                department.setStatus(AllocationConstants.DEPT_STATUS_ACTIVE);
                departments.add(department);
            }
            departmentsByAllocation.add(departments);
            Map<String, Object> before = AllocationSupport.snapshot();
            before.put("resourceStatus", resource.getStatus());
            before.put("assignmentStatus", resource.getAssignmentStatus());
            before.put("allocationStatus", null);
            Map<String, Object> after = AllocationSupport.snapshot();
            after.put("resourceStatus", AllocationConstants.RESOURCE_STATUS_IN_USE);
            after.put("assignmentStatus", AllocationConstants.ASSIGNMENT_ALLOCATED);
            after.put("allocationStatus", AllocationConstants.ALLOCATION_STATUS_ACTIVE);
            after.put("allocationNo", allocationNo);
            after.put("targetType", current.getTargetType());
            ResourceAllocationHistory history = new ResourceAllocationHistory();
            history.setChangeType(AllocationConstants.CHANGE_TYPE_ALLOCATE);
            history.setBeforeSnapshot(AllocationSupport.toJson(before));
            history.setAfterSnapshot(AllocationSupport.toJson(after));
            history.setChangeReason(AllocationConstants.DEFAULT_ALLOCATE_REASON);
            history.setSourceType(AllocationConstants.SOURCE_TYPE_APPLICATION);
            history.setSourceId(current.getId());
            histories.add(history);
        }
        txService.confirm(current, lines, resources, allocations, departmentsByAllocation, histories,
                operator, key, fingerprint);
    }

    @Override
    public void withdraw(Long companyId, Long id, ResourceAllocationApplicationActionRequest request,
                         String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        String reason = request == null ? null
                : ValueFormats.trimToNull(AllocationSupport.firstNonBlank(request.getChangeReason(),
                        request.getReason()), AllocationConstants.REASON_MAX_LEN, "撤回原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_WITHDRAW,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(applicationId),
                AllocationSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(resolvedCompanyId, applicationId, true);
        if (!AllocationConstants.APP_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的分配申请允许撤回，当前状态：" + current.getStatus());
        }
        if (current.getApplicantId() == null
                || !current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅申请人可撤回分配申请");
        }
        txService.withdraw(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceAllocationApplicationActionRequest request,
                       String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        String reason = request == null ? null
                : ValueFormats.trimToNull(AllocationSupport.firstNonBlank(request.getChangeReason(),
                        request.getReason()), AllocationConstants.REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CANCEL,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(applicationId),
                AllocationSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceAllocationApplication current = requireAccessible(resolvedCompanyId, applicationId, true);
        if (!AllocationConstants.APP_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消分配申请：" + current.getStatus());
        }
        Long operatorId = operator.getOperatorId();
        boolean applicant = current.getApplicantId() != null && current.getApplicantId().equals(operatorId);
        boolean creator = current.getCreatedBy() != null && current.getCreatedBy().equals(operatorId);
        if (!applicant && !creator) {
            throw new ServiceException("仅申请人或制单人可取消分配申请");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceAllocationApplication requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        Long applicationId = ValueFormats.requireId(id, "分配申请单ID");
        ResourceAllocationApplication application = applicationMapper.selectById(applicationId);
        if (application == null || !resolvedCompanyId.equals(application.getCompanyId())) {
            throw new ServiceException("分配申请单不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return application;
    }

    private ResourceArchive requireAllocatableResource(Long companyId, Long resourceId) {
        if (resourceId == null) {
            throw new ServiceException("申请资源不能为空");
        }
        ResourceArchive resource = archiveMapper.selectById(resourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("申请资源不存在或无权访问");
        }
        if (AllocationConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许分配：" + resource.getStatus());
        }
        return resource;
    }

    private List<ResourceAllocationApplicationLine> loadLines(Long applicationId) {
        List<ResourceAllocationApplicationLine> lines = lineMapper.selectList(
                Wrappers.<ResourceAllocationApplicationLine>lambdaQuery()
                        .eq(ResourceAllocationApplicationLine::getApplicationId, applicationId)
                        .orderByAsc(ResourceAllocationApplicationLine::getLineNo)
                        .orderByAsc(ResourceAllocationApplicationLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private static ResourceAllocationApplication buildFields(ResourceAllocationApplicationUpsertRequest request) {
        String applicationType = AllocationSupport.normalizeRequired(request.getApplicationType(),
                AllocationConstants.APPLICATION_TYPES, "申请类型");
        AllocationSupport.checkOptionalId(request.getApplicantDeptId(), "申请部门ID");
        String targetType = AllocationSupport.normalizeRequired(request.getTargetType(),
                AllocationConstants.TARGET_TYPES, "分配对象类型");
        AllocationSupport.checkOptionalId(request.getTargetDeptId(), "目标部门ID");
        AllocationSupport.checkOptionalId(request.getTargetEmployeeId(), "目标员工ID");
        AllocationSupport.checkOptionalId(request.getTargetLocationId(), "目标地点ID");
        if (AllocationConstants.TARGET_PERSON.equals(targetType) && request.getTargetEmployeeId() == null) {
            throw new ServiceException("个人分配必须指定目标员工");
        }
        if (AllocationConstants.TARGET_DEPARTMENT.equals(targetType) && request.getTargetDeptId() == null) {
            throw new ServiceException("部门分配必须指定目标部门");
        }
        if (AllocationConstants.TARGET_PUBLIC_AREA.equals(targetType) && request.getTargetLocationId() == null) {
            throw new ServiceException("公共区域分配必须指定目标地点");
        }
        String purpose = ValueFormats.requireText(request.getPurpose(), "申请用途",
                AllocationConstants.PURPOSE_MAX_LEN);
        if (request.getExpectedStartAt() == null) {
            throw new ServiceException("期望开始时间不能为空");
        }
        if (request.getExpectedEndAt() != null
                && !request.getExpectedEndAt().isAfter(request.getExpectedStartAt())) {
            throw new ServiceException("期望结束时间必须晚于期望开始时间");
        }
        String remark = ValueFormats.trimToNull(request.getRemark(), AllocationConstants.REMARK_MAX_LEN, "备注");
        ResourceAllocationApplication application = new ResourceAllocationApplication();
        application.setApplicationType(applicationType);
        application.setApplicantDeptId(request.getApplicantDeptId());
        application.setTargetType(targetType);
        application.setTargetDeptId(request.getTargetDeptId());
        application.setTargetEmployeeId(request.getTargetEmployeeId());
        application.setTargetLocationId(request.getTargetLocationId());
        application.setPurpose(purpose);
        application.setExpectedStartAt(request.getExpectedStartAt());
        application.setExpectedEndAt(request.getExpectedEndAt());
        application.setRemark(remark);
        return application;
    }

    private static List<LineInput> normalizeLineInputs(List<ResourceAllocationApplicationLineRequest> requests) {
        List<LineInput> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        int index = 0;
        for (ResourceAllocationApplicationLineRequest request : requests) {
            index++;
            if (request == null) {
                throw new ServiceException("申请明细不能为空");
            }
            Long resourceId = ValueFormats.requireId(request.getResourceId(), "申请资源ID");
            BigDecimal requestedQty = request.getRequestedQty() == null
                    ? BigDecimal.ONE : ValueFormats.requirePositive(request.getRequestedQty(), "申请数量");
            String remark = ValueFormats.trimToNull(request.getRemark(), AllocationConstants.REMARK_MAX_LEN,
                    "明细备注");
            result.add(new LineInput(index, resourceId, requestedQty, remark));
        }
        return result;
    }

    private List<ResourceAllocationApplicationLine> enrichLines(Long companyId, List<LineInput> inputs) {
        List<ResourceAllocationApplicationLine> lines = new ArrayList<>();
        if (inputs == null) {
            return lines;
        }
        for (LineInput input : inputs) {
            ResourceArchive resource = requireAllocatableResource(companyId, input.resourceId);
            if (resource.getManagementMode() == null) {
                throw new ServiceException("资源管理形态缺失，无法申请分配：" + resource.getResourceCode());
            }
            ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
            line.setLineNo(input.lineNo);
            line.setResourceId(resource.getId());
            line.setManagementMode(resource.getManagementMode());
            line.setRequestedQty(input.requestedQty);
            line.setApprovedQty(null);
            line.setResourceCodeSnapshot(resource.getResourceCode());
            line.setResourceNameSnapshot(resource.getResourceName());
            line.setCategoryId(resource.getCategoryId());
            line.setCurrentStatusSnapshot(resource.getStatus());
            line.setCurrentLocationSnapshot(resource.getCurrentLocationId());
            line.setLineStatus(AllocationConstants.LINE_STATUS_PENDING);
            line.setRemark(input.remark);
            lines.add(line);
        }
        return lines;
    }

    private static Map<Long, BigDecimal> normalizeDecisions(
            List<ResourceAllocationApplicationLineDecision> decisions) {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (decisions == null) {
            return result;
        }
        for (ResourceAllocationApplicationLineDecision decision : decisions) {
            if (decision == null) {
                throw new ServiceException("审核明细决策不能为空");
            }
            Long lineId = ValueFormats.requireId(decision.getLineId(), "审核明细ID");
            if (result.containsKey(lineId)) {
                throw new ServiceException("审核明细决策重复：" + lineId);
            }
            BigDecimal approvedQty = decision.getApprovedQty() == null ? null
                    : ValueFormats.requirePositive(decision.getApprovedQty(), "批准数量");
            result.put(lineId, approvedQty);
        }
        return result;
    }

    private static List<Long> normalizeTargetDeptIds(List<Long> targetDeptIds) {
        List<Long> result = new ArrayList<>();
        if (targetDeptIds == null) {
            return result;
        }
        Set<Long> seen = new LinkedHashSet<>();
        for (Long deptId : targetDeptIds) {
            Long resolved = ValueFormats.requireId(deptId, "共享部门ID");
            if (!seen.add(resolved)) {
                throw new ServiceException("共享部门不能重复：" + resolved);
            }
            result.add(resolved);
        }
        return result;
    }

    private static List<Long> resolveConfirmDeptIds(ResourceAllocationApplication application,
                                                    List<Long> targetDeptIds) {
        if (AllocationConstants.TARGET_MULTI_DEPARTMENT.equals(application.getTargetType())) {
            if (targetDeptIds.isEmpty()) {
                throw new ServiceException("多部门共享分配必须指定共享部门");
            }
            return targetDeptIds;
        }
        if (AllocationConstants.TARGET_DEPARTMENT.equals(application.getTargetType())) {
            if (application.getTargetDeptId() == null) {
                throw new ServiceException("部门分配缺少目标部门");
            }
            return Collections.singletonList(application.getTargetDeptId());
        }
        return Collections.emptyList();
    }

    private static String applicationFingerprint(ResourceAllocationApplication application) {
        return String.join("|",
                AllocationSupport.str(application.getApplicationType()),
                AllocationSupport.str(application.getApplicantDeptId()),
                AllocationSupport.str(application.getTargetType()),
                AllocationSupport.str(application.getTargetDeptId()),
                AllocationSupport.str(application.getTargetEmployeeId()),
                AllocationSupport.str(application.getTargetLocationId()),
                AllocationSupport.str(application.getPurpose()),
                ValueFormats.dateTime(application.getExpectedStartAt()),
                ValueFormats.dateTime(application.getExpectedEndAt()),
                AllocationSupport.str(application.getRemark()));
    }

    private static String lineInputsFingerprint(List<LineInput> inputs) {
        if (inputs == null) {
            return "NULL";
        }
        List<String> items = new ArrayList<>();
        for (LineInput input : inputs) {
            items.add(String.join("|", String.valueOf(input.lineNo),
                    AllocationSupport.str(input.resourceId),
                    ValueFormats.decimal(input.requestedQty),
                    AllocationSupport.str(input.remark)));
        }
        return AllocationSupport.listFingerprint(items);
    }

    private static String decisionsFingerprint(Map<Long, BigDecimal> decisions) {
        if (decisions == null || decisions.isEmpty()) {
            return "NONE";
        }
        List<Long> keys = new ArrayList<>(decisions.keySet());
        Collections.sort(keys);
        List<String> items = new ArrayList<>();
        for (Long key : keys) {
            items.add(key + "=" + ValueFormats.decimal(decisions.get(key)));
        }
        return AllocationSupport.listFingerprint(items);
    }

    // ------------------------------------------------------------ VO 装配

    private static void fillVO(ResourceAllocationApplicationVO vo, ResourceAllocationApplication application) {
        vo.setId(ValueFormats.id(application.getId()));
        vo.setCompanyId(ValueFormats.id(application.getCompanyId()));
        vo.setApplicationNo(application.getApplicationNo());
        vo.setApplicationType(application.getApplicationType());
        vo.setApplicantId(ValueFormats.id(application.getApplicantId()));
        vo.setApplicantDeptId(ValueFormats.id(application.getApplicantDeptId()));
        vo.setTargetType(application.getTargetType());
        vo.setTargetDeptId(ValueFormats.id(application.getTargetDeptId()));
        vo.setTargetEmployeeId(ValueFormats.id(application.getTargetEmployeeId()));
        vo.setTargetLocationId(ValueFormats.id(application.getTargetLocationId()));
        vo.setPurpose(application.getPurpose());
        vo.setExpectedStartAt(ValueFormats.dateTime(application.getExpectedStartAt()));
        vo.setExpectedEndAt(ValueFormats.dateTime(application.getExpectedEndAt()));
        vo.setStatus(application.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(application.getSubmittedAt()));
        vo.setReviewerId(ValueFormats.id(application.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(application.getReviewedAt()));
        vo.setReviewResult(application.getReviewResult());
        vo.setReviewComment(application.getReviewComment());
        vo.setConfirmedAt(ValueFormats.dateTime(application.getConfirmedAt()));
        vo.setRemark(application.getRemark());
        vo.setCreatedBy(ValueFormats.id(application.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(application.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(application.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(application.getUpdatedAt()));
    }

    private ResourceAllocationApplicationLineVO toLineVO(ResourceAllocationApplicationLine line) {
        ResourceAllocationApplicationLineVO vo = new ResourceAllocationApplicationLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setApplicationId(ValueFormats.id(line.getApplicationId()));
        vo.setLineNo(line.getLineNo());
        vo.setResourceId(ValueFormats.id(line.getResourceId()));
        vo.setManagementMode(line.getManagementMode());
        vo.setRequestedQty(ValueFormats.decimal(line.getRequestedQty()));
        vo.setApprovedQty(ValueFormats.decimal(line.getApprovedQty()));
        vo.setResourceCodeSnapshot(line.getResourceCodeSnapshot());
        vo.setResourceNameSnapshot(line.getResourceNameSnapshot());
        vo.setCategoryId(ValueFormats.id(line.getCategoryId()));
        vo.setCurrentStatusSnapshot(line.getCurrentStatusSnapshot());
        vo.setCurrentLocationSnapshot(ValueFormats.id(line.getCurrentLocationSnapshot()));
        vo.setLineStatus(line.getLineStatus());
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    private static final class LineInput {

        private final int lineNo;

        private final Long resourceId;

        private final BigDecimal requestedQty;

        private final String remark;

        private LineInput(int lineNo, Long resourceId, BigDecimal requestedQty, String remark) {
            this.lineNo = lineNo;
            this.resourceId = resourceId;
            this.requestedQty = requestedQty;
            this.remark = remark;
        }
    }
}
