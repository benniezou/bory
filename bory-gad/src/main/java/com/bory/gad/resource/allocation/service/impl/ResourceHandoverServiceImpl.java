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
import com.bory.gad.resource.allocation.domain.ResourceHandover;
import com.bory.gad.resource.allocation.domain.ResourceHandoverLine;
import com.bory.gad.resource.allocation.dto.ResourceHandoverActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverLineRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverQuery;
import com.bory.gad.resource.allocation.dto.ResourceHandoverUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverMapper;
import com.bory.gad.resource.allocation.service.IResourceHandoverService;
import com.bory.gad.resource.allocation.vo.ResourceHandoverLineVO;
import com.bory.gad.resource.allocation.vo.ResourceHandoverVO;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 办公资源交接单编排（gad_resource_handover / line）。
 *
 * <p>流程：DRAFT 草稿维护 → SUBMITTED 提交（记录提交人）→ CONFIRMED 接收确认（确认人不得为提交人，
 * 回写资源管理归属并切换 MANAGEMENT 归属关系、写关联分配的 TRANSFER 历史）或 REJECTED 驳回；
 * DRAFT/SUBMITTED 允许取消。驳回与取消必须说明原因。
 */
@Service
public class ResourceHandoverServiceImpl implements IResourceHandoverService {

    private static final String BIZ = ResourceHandoverTxService.BIZ;

    private final ResourceHandoverTxService txService;

    private final ResourceHandoverMapper handoverMapper;

    private final ResourceHandoverLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceAllocationMapper allocationMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceHandoverServiceImpl(ResourceHandoverTxService txService,
                                       ResourceHandoverMapper handoverMapper,
                                       ResourceHandoverLineMapper lineMapper,
                                       ResourceArchiveMapper archiveMapper,
                                       ResourceAllocationMapper allocationMapper,
                                       BusinessNumberGenerator numberGenerator,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.handoverMapper = handoverMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.allocationMapper = allocationMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceHandoverVO> page(ResourceHandoverQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = AllocationSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceHandover> page = new Page<>(pageNum, pageSize);
        String keyword = AllocationSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceHandover>lambdaQuery()
                .eq(ResourceHandover::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getHandoverType()), ResourceHandover::getHandoverType,
                        AllocationSupport.upperOrNull(query.getHandoverType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceHandover::getStatus,
                        AllocationSupport.upperOrNull(query.getStatus()))
                .and(keyword != null, w -> w
                        .like(ResourceHandover::getHandoverNo, keyword)
                        .or()
                        .like(ResourceHandover::getReason, keyword))
                .orderByDesc(ResourceHandover::getCreatedAt)
                .orderByDesc(ResourceHandover::getId);
        IPage<ResourceHandover> source = handoverMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceHandoverVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(handover -> {
            ResourceHandoverVO vo = new ResourceHandoverVO();
            fillVO(vo, handover);
            return vo;
        }).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceHandoverVO detail(Long companyId, Long id) {
        ResourceHandover handover = requireAccessible(companyId, id, false);
        List<ResourceHandoverLine> lines = loadLines(handover.getId());
        ResourceHandoverVO vo = new ResourceHandoverVO();
        fillVO(vo, handover);
        vo.setLines(lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceHandoverUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceHandover handover = buildFields(request);
        List<LineInput> lineInputs = normalizeLineInputs(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CREATE,
                AllocationSupport.str(companyId), handoverFingerprint(handover),
                lineInputsFingerprint(lineInputs)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        List<ResourceHandoverLine> lines = enrichLines(companyId, lineInputs);
        String handoverNo = numberGenerator.next(AllocationConstants.NUMBER_HANDOVER, null);
        if (!StringUtils.hasText(handoverNo)) {
            throw new ServiceException("交接单号生成失败");
        }
        handover.setCompanyId(companyId);
        handover.setHandoverNo(handoverNo);
        handover.setStatus(AllocationConstants.HANDOVER_STATUS_DRAFT);
        return String.valueOf(txService.create(handover, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceHandoverUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        Long companyId = AllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceHandover patch = buildFields(request);
        boolean replaceLines = request.getLines() != null;
        List<LineInput> lineInputs = replaceLines ? normalizeLineInputs(request.getLines()) : null;
        String key = idempotencyGuard.requireKey(rawKey);
        String linesFp = replaceLines ? lineInputsFingerprint(lineInputs) : "NULL";
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_UPDATE,
                AllocationSupport.str(handoverId), AllocationSupport.str(companyId),
                handoverFingerprint(patch), linesFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceHandover current = requireAccessible(companyId, handoverId, true);
        if (!AllocationConstants.HANDOVER_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的交接单允许修改，当前状态：" + current.getStatus());
        }
        List<ResourceHandoverLine> lines = replaceLines ? enrichLines(companyId, lineInputs) : null;
        patch.setId(current.getId());
        txService.update(current, patch, lines, replaceLines, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_SUBMIT,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(handoverId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceHandover current = requireAccessible(resolvedCompanyId, handoverId, true);
        if (!AllocationConstants.HANDOVER_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的交接单允许提交，当前状态：" + current.getStatus());
        }
        Long lineCount = lineMapper.selectCount(Wrappers.<ResourceHandoverLine>lambdaQuery()
                .eq(ResourceHandoverLine::getHandoverId, current.getId()));
        if (lineCount == null || lineCount <= 0L) {
            throw new ServiceException("交接单明细不能为空");
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CONFIRM,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(handoverId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceHandover current = requireAccessible(resolvedCompanyId, handoverId, true);
        if (!AllocationConstants.HANDOVER_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的交接单允许接收确认，当前状态：" + current.getStatus());
        }
        if (current.getSubmittedBy() != null
                && current.getSubmittedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("接收确认人不得为提交人");
        }
        List<ResourceHandoverLine> lines = loadLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("交接单明细不能为空");
        }
        List<ResourceArchive> resources = new ArrayList<>();
        for (ResourceHandoverLine line : lines) {
            if (line.getResourceId() == null) {
                throw new ServiceException("交接资源不能为空");
            }
            ResourceArchive resource = archiveMapper.selectById(line.getResourceId());
            if (resource == null || !resolvedCompanyId.equals(resource.getCompanyId())) {
                throw new ServiceException("交接资源不存在或无权访问");
            }
            resources.add(resource);
        }
        txService.confirm(current, lines, resources, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, ResourceHandoverActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        String reason = ValueFormats.requireText(
                request == null ? null
                        : AllocationSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "驳回原因", AllocationConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_REJECT,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(handoverId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceHandover current = requireAccessible(resolvedCompanyId, handoverId, true);
        if (!AllocationConstants.HANDOVER_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的交接单允许驳回，当前状态：" + current.getStatus());
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceHandoverActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        String reason = ValueFormats.requireText(
                request == null ? null
                        : AllocationSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "取消原因", AllocationConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, AllocationConstants.ACTION_CANCEL,
                AllocationSupport.str(resolvedCompanyId), AllocationSupport.str(handoverId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceHandover current = requireAccessible(resolvedCompanyId, handoverId, true);
        if (!AllocationConstants.HANDOVER_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消交接单：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceHandover requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = AllocationSupport.requireCompany(companyId);
        Long handoverId = ValueFormats.requireId(id, "交接单ID");
        ResourceHandover handover = handoverMapper.selectById(handoverId);
        if (handover == null || !resolvedCompanyId.equals(handover.getCompanyId())) {
            throw new ServiceException("资源交接单不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return handover;
    }

    private List<ResourceHandoverLine> loadLines(Long handoverId) {
        List<ResourceHandoverLine> lines = lineMapper.selectList(
                Wrappers.<ResourceHandoverLine>lambdaQuery()
                        .eq(ResourceHandoverLine::getHandoverId, handoverId)
                        .orderByAsc(ResourceHandoverLine::getLineNo)
                        .orderByAsc(ResourceHandoverLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private static ResourceHandover buildFields(ResourceHandoverUpsertRequest request) {
        String handoverType = AllocationSupport.normalizeRequired(request.getHandoverType(),
                AllocationConstants.HANDOVER_TYPES, "交接类型");
        if (request.getHandoverDate() == null) {
            throw new ServiceException("交接日期不能为空");
        }
        AllocationSupport.checkOptionalId(request.getFromEmployeeId(), "移交人员工ID");
        AllocationSupport.checkOptionalId(request.getToEmployeeId(), "接收人员工ID");
        AllocationSupport.checkOptionalId(request.getFromDeptId(), "移交部门ID");
        AllocationSupport.checkOptionalId(request.getToDeptId(), "接收部门ID");
        String reason = ValueFormats.requireText(request.getReason(), "交接原因",
                AllocationConstants.REASON_MAX_LEN);
        String remark = ValueFormats.trimToNull(request.getRemark(), AllocationConstants.REMARK_MAX_LEN, "备注");
        ResourceHandover handover = new ResourceHandover();
        handover.setHandoverType(handoverType);
        handover.setHandoverDate(request.getHandoverDate());
        handover.setFromEmployeeId(request.getFromEmployeeId());
        handover.setToEmployeeId(request.getToEmployeeId());
        handover.setFromDeptId(request.getFromDeptId());
        handover.setToDeptId(request.getToDeptId());
        handover.setReason(reason);
        handover.setRemark(remark);
        return handover;
    }

    private static List<LineInput> normalizeLineInputs(List<ResourceHandoverLineRequest> requests) {
        List<LineInput> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        int index = 0;
        for (ResourceHandoverLineRequest request : requests) {
            index++;
            if (request == null) {
                throw new ServiceException("交接明细不能为空");
            }
            Long resourceId = ValueFormats.requireId(request.getResourceId(), "交接资源ID");
            AllocationSupport.checkOptionalId(request.getAllocationId(), "分配关系ID");
            BigDecimal handoverQty = request.getHandoverQty() == null
                    ? BigDecimal.ONE : ValueFormats.requirePositive(request.getHandoverQty(), "交接数量");
            String conditionNote = ValueFormats.trimToNull(request.getConditionNote(),
                    AllocationConstants.CONDITION_MAX_LEN, "状况说明");
            result.add(new LineInput(index, resourceId, request.getAllocationId(), handoverQty, conditionNote));
        }
        return result;
    }

    private List<ResourceHandoverLine> enrichLines(Long companyId, List<LineInput> inputs) {
        List<ResourceHandoverLine> lines = new ArrayList<>();
        if (inputs == null) {
            return lines;
        }
        for (LineInput input : inputs) {
            ResourceArchive resource = archiveMapper.selectById(input.resourceId);
            if (resource == null || !companyId.equals(resource.getCompanyId())) {
                throw new ServiceException("交接资源不存在或无权访问");
            }
            if (AllocationConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
                throw new ServiceException("资源当前状态不允许交接：" + resource.getStatus());
            }
            if (input.allocationId != null) {
                ResourceAllocation allocation = allocationMapper.selectById(input.allocationId);
                if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
                    throw new ServiceException("分配关系不存在或无权访问");
                }
                if (!input.resourceId.equals(allocation.getResourceId())) {
                    throw new ServiceException("分配关系与交接资源不匹配");
                }
            }
            ResourceHandoverLine line = new ResourceHandoverLine();
            line.setLineNo(input.lineNo);
            line.setResourceId(resource.getId());
            line.setAllocationId(input.allocationId);
            line.setHandoverQty(input.handoverQty);
            line.setBeforeStatus(resource.getStatus());
            line.setAfterStatus(resource.getStatus());
            line.setConditionNote(input.conditionNote);
            line.setReceiverConfirmed(0);
            lines.add(line);
        }
        return lines;
    }

    private static String handoverFingerprint(ResourceHandover handover) {
        return String.join("|",
                AllocationSupport.str(handover.getHandoverType()),
                ValueFormats.dateTime(handover.getHandoverDate()),
                AllocationSupport.str(handover.getFromEmployeeId()),
                AllocationSupport.str(handover.getToEmployeeId()),
                AllocationSupport.str(handover.getFromDeptId()),
                AllocationSupport.str(handover.getToDeptId()),
                AllocationSupport.str(handover.getReason()),
                AllocationSupport.str(handover.getRemark()));
    }

    private static String lineInputsFingerprint(List<LineInput> inputs) {
        if (inputs == null) {
            return "NULL";
        }
        List<String> items = new ArrayList<>();
        for (LineInput input : inputs) {
            items.add(String.join("|", String.valueOf(input.lineNo),
                    AllocationSupport.str(input.resourceId),
                    AllocationSupport.str(input.allocationId),
                    ValueFormats.decimal(input.handoverQty),
                    AllocationSupport.str(input.conditionNote)));
        }
        return AllocationSupport.listFingerprint(items);
    }

    // ------------------------------------------------------------ VO 装配

    private static void fillVO(ResourceHandoverVO vo, ResourceHandover handover) {
        vo.setId(ValueFormats.id(handover.getId()));
        vo.setCompanyId(ValueFormats.id(handover.getCompanyId()));
        vo.setHandoverNo(handover.getHandoverNo());
        vo.setHandoverType(handover.getHandoverType());
        vo.setHandoverDate(ValueFormats.dateTime(handover.getHandoverDate()));
        vo.setFromEmployeeId(ValueFormats.id(handover.getFromEmployeeId()));
        vo.setToEmployeeId(ValueFormats.id(handover.getToEmployeeId()));
        vo.setFromDeptId(ValueFormats.id(handover.getFromDeptId()));
        vo.setToDeptId(ValueFormats.id(handover.getToDeptId()));
        vo.setReason(handover.getReason());
        vo.setStatus(handover.getStatus());
        vo.setSubmittedBy(ValueFormats.id(handover.getSubmittedBy()));
        vo.setSubmittedAt(ValueFormats.dateTime(handover.getSubmittedAt()));
        vo.setConfirmedBy(ValueFormats.id(handover.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(handover.getConfirmedAt()));
        vo.setRemark(handover.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(handover.getCreatedAt()));
    }

    private ResourceHandoverLineVO toLineVO(ResourceHandoverLine line) {
        ResourceHandoverLineVO vo = new ResourceHandoverLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setHandoverId(ValueFormats.id(line.getHandoverId()));
        vo.setLineNo(line.getLineNo());
        vo.setResourceId(ValueFormats.id(line.getResourceId()));
        vo.setAllocationId(ValueFormats.id(line.getAllocationId()));
        vo.setHandoverQty(ValueFormats.decimal(line.getHandoverQty()));
        vo.setBeforeStatus(line.getBeforeStatus());
        vo.setAfterStatus(line.getAfterStatus());
        vo.setConditionNote(line.getConditionNote());
        vo.setReceiverConfirmed(line.getReceiverConfirmed());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    private static final class LineInput {

        private final int lineNo;

        private final Long resourceId;

        private final Long allocationId;

        private final BigDecimal handoverQty;

        private final String conditionNote;

        private LineInput(int lineNo, Long resourceId, Long allocationId, BigDecimal handoverQty,
                          String conditionNote) {
            this.lineNo = lineNo;
            this.resourceId = resourceId;
            this.allocationId = allocationId;
            this.handoverQty = handoverQty;
            this.conditionNote = conditionNote;
        }
    }
}
