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
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceLoan;
import com.bory.gad.resource.usage.domain.ResourceLoanLine;
import com.bory.gad.resource.usage.dto.ResourceLoanActionRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanLineRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanQuery;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnLineRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceLoanLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceLoanMapper;
import com.bory.gad.resource.usage.service.IResourceLoanService;
import com.bory.gad.resource.usage.vo.ResourceLoanLineVO;
import com.bory.gad.resource.usage.vo.ResourceLoanVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 办公资源借用编排（gad_resource_loan / gad_resource_loan_line）。
 *
 * <p>流程：DRAFT → SUBMITTED（仅借用人，须至少 1 条明细）→ BORROWED（借出确认人不得为借用人；
 * 跳过 CONFIRMED 中间态，明细置 BORROWED，资源档案状态回写 BORROWED）/ REJECTED；
 * BORROWED/PARTIAL_RETURN/OVERDUE 可归还验收（验收人不得为借用人，按行累计已归还数量，全部归还后借用单 RETURNED
 * 并回写实际归还时间，全部归还的明细对应资源档案状态回写 AVAILABLE；部分归还为 PARTIAL_RETURN）；
 * BORROWED/PARTIAL_RETURN 且超过预计归还时间后可标记 OVERDUE（明细活跃行同步 OVERDUE）；
 * DRAFT/SUBMITTED 可取消。
 *
 * <p>说明：归还时将已全部归还明细对应资源档案直接回写 AVAILABLE（简化模型：未校验同一资源在其他未完结借用单中的占用）。
 */
@Service
public class ResourceLoanServiceImpl implements IResourceLoanService {

    private static final String BIZ = ResourceLoanTxService.BIZ;

    private final ResourceLoanTxService txService;

    private final ResourceLoanMapper loanMapper;

    private final ResourceLoanLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceAllocationMapper allocationMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceLoanServiceImpl(ResourceLoanTxService txService,
                                   ResourceLoanMapper loanMapper,
                                   ResourceLoanLineMapper lineMapper,
                                   ResourceArchiveMapper archiveMapper,
                                   ResourceAllocationMapper allocationMapper,
                                   BusinessNumberGenerator numberGenerator,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.loanMapper = loanMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.allocationMapper = allocationMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceLoanVO> page(ResourceLoanQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = UsageSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceLoan> page = new Page<>(pageNum, pageSize);
        String keyword = UsageSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceLoan>lambdaQuery()
                .eq(ResourceLoan::getCompanyId, companyId)
                .eq(query.getBorrowerId() != null, ResourceLoan::getBorrowerId, query.getBorrowerId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceLoan::getStatus,
                        UsageSupport.upperOrNull(query.getStatus()))
                .and(keyword != null, w -> w
                        .like(ResourceLoan::getLoanNo, keyword)
                        .or()
                        .like(ResourceLoan::getLoanPurpose, keyword))
                .orderByDesc(ResourceLoan::getCreatedAt)
                .orderByDesc(ResourceLoan::getId);
        IPage<ResourceLoan> source = loanMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceLoanVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(ResourceLoanServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceLoanVO detail(Long companyId, Long id) {
        ResourceLoan loan = requireAccessible(companyId, id, false);
        List<ResourceLoanLine> lines = loadLines(loan.getId());
        ResourceLoanVO vo = toVO(loan);
        vo.setLines(lines.stream().map(ResourceLoanServiceImpl::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceLoanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceLoan loan = buildHeader(request);
        List<LineInput> lineInputs = normalizeLineInputs(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CREATE,
                UsageSupport.str(companyId), headerFingerprint(loan), lineInputsFingerprint(lineInputs)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        List<ResourceLoanLine> lines = enrichLines(companyId, lineInputs);
        String loanNo = numberGenerator.next(UsageConstants.NUMBER_LOAN, null);
        if (!StringUtils.hasText(loanNo)) {
            throw new ServiceException("借用单号生成失败");
        }
        loan.setCompanyId(companyId);
        loan.setLoanNo(loanNo);
        loan.setBorrowerId(operator.getOperatorId());
        loan.setStatus(UsageConstants.LOAN_STATUS_DRAFT);
        return String.valueOf(txService.create(loan, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceLoanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceLoan patch = buildHeader(request);
        boolean replaceLines = request.getLines() != null;
        List<LineInput> lineInputs = replaceLines ? normalizeLineInputs(request.getLines()) : null;
        String key = idempotencyGuard.requireKey(rawKey);
        String linesFp = replaceLines ? lineInputsFingerprint(lineInputs) : "NULL";
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_UPDATE,
                UsageSupport.str(loanId), UsageSupport.str(companyId), headerFingerprint(patch), linesFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(companyId, loanId, true);
        if (!UsageConstants.LOAN_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的借用单允许修改，当前状态：" + current.getStatus());
        }
        List<ResourceLoanLine> lines = replaceLines ? enrichLines(companyId, lineInputs) : null;
        patch.setId(current.getId());
        txService.update(current, patch, lines, replaceLines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_SUBMIT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的借用单允许提交，当前状态：" + current.getStatus());
        }
        if (current.getBorrowerId() == null
                || !current.getBorrowerId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅借用人可提交借用单");
        }
        Long lineCount = lineMapper.selectCount(Wrappers.<ResourceLoanLine>lambdaQuery()
                .eq(ResourceLoanLine::getLoanId, current.getId()));
        if (lineCount == null || lineCount <= 0L) {
            throw new ServiceException("借用明细不能为空");
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CONFIRM,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的借用单允许确认，当前状态：" + current.getStatus());
        }
        if (current.getBorrowerId() != null
                && current.getBorrowerId().equals(operator.getOperatorId())) {
            throw new ServiceException("借出确认人不得为借用人");
        }
        List<ResourceLoanLine> lines = loadLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("借用明细不能为空");
        }
        List<ResourceArchive> resources = new ArrayList<>();
        for (ResourceLoanLine line : lines) {
            resources.add(requireLoanableResourceForConfirm(resolvedCompanyId, line.getResourceId()));
        }
        txService.confirm(current, lines, resources, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, ResourceLoanActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        String reason = ValueFormats.requireText(
                UsageSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "驳回原因", UsageConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_REJECT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的借用单允许驳回，当前状态：" + current.getStatus());
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void returnLoan(Long companyId, Long id, ResourceLoanReturnRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        List<ReturnInput> inputs = normalizeReturnInputs(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_RETURN,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId),
                returnInputsFingerprint(inputs)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_RETURNABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许归还借用单：" + current.getStatus());
        }
        if (current.getBorrowerId() != null
                && current.getBorrowerId().equals(operator.getOperatorId())) {
            throw new ServiceException("归还验收人不得为借用人");
        }
        List<ResourceLoanLine> lines = loadLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("借用明细不能为空");
        }
        Map<Long, ResourceLoanLine> lineMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> returnedMap = new LinkedHashMap<>();
        Map<Long, String> statusMap = new LinkedHashMap<>();
        for (ResourceLoanLine line : lines) {
            lineMap.put(line.getId(), line);
            returnedMap.put(line.getId(),
                    line.getReturnedQty() == null ? BigDecimal.ZERO : line.getReturnedQty());
            statusMap.put(line.getId(), line.getLineStatus());
        }
        List<ResourceLoanLine> lineUpdates = new ArrayList<>();
        List<Long> releaseResourceIds = new ArrayList<>();
        for (ReturnInput input : inputs) {
            ResourceLoanLine line = lineMap.get(input.lineId);
            if (line == null) {
                throw new ServiceException("归还明细不属于当前借用单：" + input.lineId);
            }
            BigDecimal loanQty = line.getLoanQty() == null ? BigDecimal.ONE : line.getLoanQty();
            BigDecimal alreadyReturned = returnedMap.get(input.lineId);
            BigDecimal remaining = loanQty.subtract(alreadyReturned);
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("借用明细已全部归还：" + input.lineId);
            }
            if (input.returnQty.compareTo(remaining) > 0) {
                throw new ServiceException("归还数量不能超过剩余未归还数量");
            }
            BigDecimal newReturned = alreadyReturned.add(input.returnQty);
            String newLineStatus = newReturned.compareTo(loanQty) >= 0
                    ? UsageConstants.LOAN_LINE_STATUS_RETURNED
                    : UsageConstants.LOAN_LINE_STATUS_PARTIAL_RETURN;
            returnedMap.put(input.lineId, newReturned);
            statusMap.put(input.lineId, newLineStatus);
            ResourceLoanLine update = new ResourceLoanLine();
            update.setId(input.lineId);
            update.setReturnedQty(newReturned);
            update.setLineStatus(newLineStatus);
            update.setConditionAfter(input.conditionAfter);
            lineUpdates.add(update);
            if (UsageConstants.LOAN_LINE_STATUS_RETURNED.equals(newLineStatus)) {
                releaseResourceIds.add(line.getResourceId());
            }
        }
        boolean allReturned = true;
        for (String status : statusMap.values()) {
            if (!UsageConstants.LOAN_LINE_STATUS_RETURNED.equals(status)) {
                allReturned = false;
                break;
            }
        }
        txService.returnLines(current, lineUpdates, releaseResourceIds, allReturned, operator, key,
                fingerprint);
    }

    @Override
    public void overdue(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_OVERDUE,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_OVERDUEABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许标记逾期：" + current.getStatus());
        }
        if (current.getExpectedReturnAt() == null
                || !LocalDateTime.now().isAfter(current.getExpectedReturnAt())) {
            throw new ServiceException("未到预计归还时间不允许标记逾期");
        }
        txService.overdue(current, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceLoanActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        String reason = request == null ? null
                : ValueFormats.trimToNull(UsageSupport.firstNonBlank(request.getChangeReason(),
                        request.getReason()), UsageConstants.REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CANCEL,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(loanId),
                UsageSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceLoan current = requireAccessible(resolvedCompanyId, loanId, true);
        if (!UsageConstants.LOAN_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消借用单：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceLoan requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        Long loanId = ValueFormats.requireId(id, "借用单ID");
        ResourceLoan loan = loanMapper.selectById(loanId);
        if (loan == null || !resolvedCompanyId.equals(loan.getCompanyId())) {
            throw new ServiceException("借用单不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return loan;
    }

    private ResourceArchive requireLoanableResource(Long companyId, Long resourceId) {
        Long resolvedResourceId = ValueFormats.requireId(resourceId, "借用资源ID");
        ResourceArchive resource = archiveMapper.selectById(resolvedResourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("借用资源不存在或无权访问");
        }
        if (UsageConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许借用：" + resource.getStatus());
        }
        return resource;
    }

    private ResourceArchive requireLoanableResourceForConfirm(Long companyId, Long resourceId) {
        Long resolvedResourceId = ValueFormats.requireId(resourceId, "借用资源ID");
        ResourceArchive resource = archiveMapper.selectById(resolvedResourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("借用资源不存在或无权访问");
        }
        if (UsageConstants.RESOURCE_LOAN_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不可借出：" + resource.getStatus());
        }
        return resource;
    }

    private void requireAllocationRelation(Long companyId, Long resourceId, Long allocationId) {
        if (allocationId == null) {
            return;
        }
        ResourceAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())
                || !resourceId.equals(allocation.getResourceId())) {
            throw new ServiceException("原分配关系不存在或与借用资源不匹配");
        }
    }

    private List<ResourceLoanLine> loadLines(Long loanId) {
        List<ResourceLoanLine> lines = lineMapper.selectList(Wrappers.<ResourceLoanLine>lambdaQuery()
                .eq(ResourceLoanLine::getLoanId, loanId)
                .orderByAsc(ResourceLoanLine::getLineNo)
                .orderByAsc(ResourceLoanLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private static ResourceLoan buildHeader(ResourceLoanUpsertRequest request) {
        UsageSupport.checkOptionalId(request.getBorrowerDeptId(), "借用部门ID");
        String loanPurpose = ValueFormats.requireText(request.getLoanPurpose(), "借用用途",
                UsageConstants.PURPOSE_MAX_LEN);
        LocalDateTime expectedReturnAt = request.getExpectedReturnAt();
        if (expectedReturnAt == null) {
            throw new ServiceException("预计归还时间不能为空");
        }
        if (!expectedReturnAt.isAfter(LocalDateTime.now())) {
            throw new ServiceException("预计归还时间必须晚于当前时间");
        }
        String remark = ValueFormats.trimToNull(request.getRemark(), UsageConstants.REMARK_MAX_LEN, "备注");
        ResourceLoan loan = new ResourceLoan();
        loan.setBorrowerDeptId(request.getBorrowerDeptId());
        loan.setLoanPurpose(loanPurpose);
        loan.setExpectedReturnAt(expectedReturnAt);
        loan.setRemark(remark);
        loan.setRuleVersion(request.getRuleVersion());
        return loan;
    }

    private static List<LineInput> normalizeLineInputs(List<ResourceLoanLineRequest> requests) {
        List<LineInput> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        Set<Long> seenResources = new LinkedHashSet<>();
        int index = 0;
        for (ResourceLoanLineRequest request : requests) {
            index++;
            if (request == null) {
                throw new ServiceException("借用明细不能为空");
            }
            Long resourceId = ValueFormats.requireId(request.getResourceId(), "借用资源ID");
            if (!seenResources.add(resourceId)) {
                throw new ServiceException("同一借用单资源重复：" + resourceId);
            }
            UsageSupport.checkOptionalId(request.getAllocationId(), "原分配关系ID");
            BigDecimal loanQty = request.getLoanQty() == null
                    ? BigDecimal.ONE : ValueFormats.requirePositive(request.getLoanQty(), "借用数量");
            String conditionBefore = ValueFormats.trimToNull(request.getConditionBefore(),
                    UsageConstants.CONDITION_MAX_LEN, "借出前状况");
            result.add(new LineInput(index, resourceId, request.getAllocationId(), loanQty, conditionBefore));
        }
        return result;
    }

    private List<ResourceLoanLine> enrichLines(Long companyId, List<LineInput> inputs) {
        List<ResourceLoanLine> lines = new ArrayList<>();
        if (inputs == null) {
            return lines;
        }
        for (LineInput input : inputs) {
            ResourceArchive resource = requireLoanableResource(companyId, input.resourceId);
            requireAllocationRelation(companyId, resource.getId(), input.allocationId);
            ResourceLoanLine line = new ResourceLoanLine();
            line.setLineNo(input.lineNo);
            line.setResourceId(resource.getId());
            line.setAllocationId(input.allocationId);
            line.setLoanQty(input.loanQty);
            line.setReturnedQty(BigDecimal.ZERO);
            line.setConditionBefore(input.conditionBefore);
            line.setLineStatus(UsageConstants.LOAN_LINE_STATUS_PENDING);
            lines.add(line);
        }
        return lines;
    }

    private static List<ReturnInput> normalizeReturnInputs(List<ResourceLoanReturnLineRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new ServiceException("归还明细不能为空");
        }
        List<ReturnInput> result = new ArrayList<>();
        Set<Long> seenLines = new LinkedHashSet<>();
        for (ResourceLoanReturnLineRequest request : requests) {
            if (request == null) {
                throw new ServiceException("归还明细不能为空");
            }
            Long lineId = ValueFormats.requireId(request.getLineId(), "归还明细ID");
            if (!seenLines.add(lineId)) {
                throw new ServiceException("归还明细重复：" + lineId);
            }
            BigDecimal returnQty = ValueFormats.requirePositive(request.getReturnQty(), "归还数量");
            String conditionAfter = ValueFormats.trimToNull(request.getConditionAfter(),
                    UsageConstants.CONDITION_MAX_LEN, "归还后状况");
            result.add(new ReturnInput(lineId, returnQty, conditionAfter));
        }
        return result;
    }

    private static String headerFingerprint(ResourceLoan loan) {
        return UsageSupport.listFingerprint(Arrays.asList(
                UsageSupport.str(loan.getBorrowerDeptId()),
                loan.getLoanPurpose(),
                UsageSupport.str(loan.getExpectedReturnAt()),
                loan.getRemark(),
                UsageSupport.str(loan.getRuleVersion())));
    }

    private static String lineInputsFingerprint(List<LineInput> inputs) {
        if (inputs == null) {
            return "NULL";
        }
        List<String> parts = new ArrayList<>();
        for (LineInput input : inputs) {
            parts.add(input.lineNo + "|" + input.resourceId + "|" + UsageSupport.str(input.allocationId)
                    + "|" + UsageSupport.str(input.loanQty) + "|" + UsageSupport.str(input.conditionBefore));
        }
        return UsageSupport.listFingerprint(parts);
    }

    private static String returnInputsFingerprint(List<ReturnInput> inputs) {
        List<String> parts = new ArrayList<>();
        for (ReturnInput input : inputs) {
            parts.add(input.lineId + "|" + UsageSupport.str(input.returnQty) + "|"
                    + UsageSupport.str(input.conditionAfter));
        }
        return UsageSupport.listFingerprint(parts);
    }

    private static ResourceLoanVO toVO(ResourceLoan loan) {
        ResourceLoanVO vo = new ResourceLoanVO();
        vo.setId(ValueFormats.id(loan.getId()));
        vo.setCompanyId(ValueFormats.id(loan.getCompanyId()));
        vo.setLoanNo(loan.getLoanNo());
        vo.setBorrowerId(ValueFormats.id(loan.getBorrowerId()));
        vo.setBorrowerDeptId(ValueFormats.id(loan.getBorrowerDeptId()));
        vo.setLoanPurpose(loan.getLoanPurpose());
        vo.setExpectedReturnAt(ValueFormats.dateTime(loan.getExpectedReturnAt()));
        vo.setActualReturnAt(ValueFormats.dateTime(loan.getActualReturnAt()));
        vo.setStatus(loan.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(loan.getSubmittedAt()));
        vo.setConfirmedBy(ValueFormats.id(loan.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(loan.getConfirmedAt()));
        vo.setReturnConfirmedBy(ValueFormats.id(loan.getReturnConfirmedBy()));
        vo.setReturnConfirmedAt(ValueFormats.dateTime(loan.getReturnConfirmedAt()));
        vo.setRuleVersion(loan.getRuleVersion());
        vo.setRemark(loan.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(loan.getCreatedAt()));
        return vo;
    }

    private static ResourceLoanLineVO toLineVO(ResourceLoanLine line) {
        ResourceLoanLineVO vo = new ResourceLoanLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setLoanId(ValueFormats.id(line.getLoanId()));
        vo.setLineNo(line.getLineNo());
        vo.setResourceId(ValueFormats.id(line.getResourceId()));
        vo.setAllocationId(ValueFormats.id(line.getAllocationId()));
        vo.setLoanQty(ValueFormats.decimal(line.getLoanQty()));
        vo.setReturnedQty(ValueFormats.decimal(line.getReturnedQty()));
        vo.setConditionBefore(line.getConditionBefore());
        vo.setConditionAfter(line.getConditionAfter());
        vo.setLineStatus(line.getLineStatus());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(line.getUpdatedAt()));
        return vo;
    }

    private static final class LineInput {

        private final int lineNo;
        private final Long resourceId;
        private final Long allocationId;
        private final BigDecimal loanQty;
        private final String conditionBefore;

        private LineInput(int lineNo, Long resourceId, Long allocationId, BigDecimal loanQty,
                          String conditionBefore) {
            this.lineNo = lineNo;
            this.resourceId = resourceId;
            this.allocationId = allocationId;
            this.loanQty = loanQty;
            this.conditionBefore = conditionBefore;
        }
    }

    private static final class ReturnInput {

        private final Long lineId;
        private final BigDecimal returnQty;
        private final String conditionAfter;

        private ReturnInput(Long lineId, BigDecimal returnQty, String conditionAfter) {
            this.lineId = lineId;
            this.returnQty = returnQty;
            this.conditionAfter = conditionAfter;
        }
    }
}
