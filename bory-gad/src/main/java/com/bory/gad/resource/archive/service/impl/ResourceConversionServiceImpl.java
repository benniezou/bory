package com.bory.gad.resource.archive.service.impl;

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
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceConversion;
import com.bory.gad.resource.archive.domain.ResourceConversionLine;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.dto.ResourceConversionActionRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionLineRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionQuery;
import com.bory.gad.resource.archive.dto.ResourceConversionUpsertRequest;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionLineMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionMapper;
import com.bory.gad.resource.archive.service.IResourceConversionService;
import com.bory.gad.resource.archive.vo.ResourceConversionLineVO;
import com.bory.gad.resource.archive.vo.ResourceConversionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资源管理形态转换编排（gad_resource_conversion / gad_resource_conversion_line）。
 *
 * <p>转换单独立走草稿→提交→审核→完成/取消流程；审核人不得为制单人。完成时保留原资源档案与原批次，
 * 按目标形态生成新资源档案（INDIVIDUAL 逐件新编码、BATCH/SHARED 单档案），并写 CREATE 版本、状态历史与转换明细。
 */
@Service
public class ResourceConversionServiceImpl implements IResourceConversionService {

    private static final String BIZ = ResourceConversionTxService.BIZ;

    private final ResourceConversionTxService txService;

    private final ResourceConversionMapper conversionMapper;

    private final ResourceConversionLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceConversionServiceImpl(ResourceConversionTxService txService,
                                         ResourceConversionMapper conversionMapper,
                                         ResourceConversionLineMapper lineMapper,
                                         ResourceArchiveMapper archiveMapper,
                                         BusinessNumberGenerator numberGenerator,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.conversionMapper = conversionMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceConversionVO> page(ResourceConversionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ArchiveSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceConversion> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceConversion>lambdaQuery()
                .eq(ResourceConversion::getCompanyId, companyId)
                .eq(query.getSourceResourceId() != null,
                        ResourceConversion::getSourceResourceId, query.getSourceResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceConversion::getStatus,
                        ArchiveSupport.upperOrNull(query.getStatus()))
                .like(StringUtils.hasText(query.getKeyword()), ResourceConversion::getConversionNo,
                        ArchiveSupport.trimToNull(query.getKeyword()))
                .orderByDesc(ResourceConversion::getCreatedAt)
                .orderByDesc(ResourceConversion::getId);
        IPage<ResourceConversion> source = conversionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceConversionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(conversion -> {
            ResourceConversionVO vo = new ResourceConversionVO();
            fillVO(vo, conversion);
            return vo;
        }).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceConversionVO detail(Long companyId, Long id) {
        ResourceConversion conversion = requireAccessible(companyId, id, false);
        List<ResourceConversionLine> lines = lineMapper.selectList(
                Wrappers.<ResourceConversionLine>lambdaQuery()
                        .eq(ResourceConversionLine::getConversionId, conversion.getId())
                        .orderByAsc(ResourceConversionLine::getLineNo)
                        .orderByAsc(ResourceConversionLine::getId));
        ResourceConversionVO vo = new ResourceConversionVO();
        fillVO(vo, conversion);
        vo.setLines(lines == null ? new ArrayList<>()
                : lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceConversionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ArchiveSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceConversion conversion = buildFields(request);
        List<ResourceConversionLine> lines = normalizeLines(request.getLines(),
                conversion.getSourceResourceId());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_CREATE,
                ArchiveSupport.str(companyId), conversionFingerprint(conversion), linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ResourceArchive source = requireConversionSource(companyId, conversion.getSourceResourceId());
        assertSourceModeMatches(source, conversion.getSourceMode());
        String conversionNo = numberGenerator.next(ResourceArchiveConstants.NUMBER_CONVERSION, null);
        if (!StringUtils.hasText(conversionNo)) {
            throw new ServiceException("转换单号生成失败");
        }
        conversion.setCompanyId(companyId);
        conversion.setConversionNo(conversionNo);
        conversion.setStatus(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        conversion.setApplicantId(operator.getOperatorId());
        return String.valueOf(txService.create(conversion, lines, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceConversionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long id = ValueFormats.requireId(request.getId(), "转换单ID");
        Long companyId = ArchiveSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceConversion patch = buildFields(request);
        boolean replaceLines = request.getLines() != null;
        List<ResourceConversionLine> lines = replaceLines
                ? normalizeLines(request.getLines(), patch.getSourceResourceId()) : null;
        String key = idempotencyGuard.requireKey(rawKey);
        String linesFp = replaceLines ? linesFingerprint(lines) : "NULL";
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_UPDATE,
                ArchiveSupport.str(id), ArchiveSupport.str(companyId), conversionFingerprint(patch), linesFp));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceConversion current = requireAccessible(companyId, id, true);
        if (!ResourceArchiveConstants.CONVERSION_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的转换单允许修改，当前状态：" + current.getStatus());
        }
        ResourceArchive source = requireConversionSource(companyId, patch.getSourceResourceId());
        assertSourceModeMatches(source, patch.getSourceMode());
        patch.setId(current.getId());
        txService.update(current, patch, lines, replaceLines, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long conversionId = ValueFormats.requireId(id, "转换单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_SUBMIT,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(conversionId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceConversion current = requireAccessible(resolvedCompanyId, conversionId, true);
        if (!ResourceArchiveConstants.CONVERSION_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的转换单允许提交，当前状态：" + current.getStatus());
        }
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void review(Long companyId, Long id, ResourceConversionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long conversionId = ValueFormats.requireId(id, "转换单ID");
        boolean approved = resolveApproved(request);
        String reviewOpinion = ValueFormats.trimToNull(request.getReviewOpinion(),
                ResourceArchiveConstants.REASON_MAX_LEN, "审核意见");
        String resultStatus = approved ? ResourceArchiveConstants.CONVERSION_STATUS_APPROVED
                : ResourceArchiveConstants.CONVERSION_STATUS_REJECTED;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_REVIEW,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(conversionId), resultStatus,
                ArchiveSupport.str(reviewOpinion)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceConversion current = requireAccessible(resolvedCompanyId, conversionId, true);
        if (!ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交状态的转换单允许审核，当前状态：" + current.getStatus());
        }
        if (current.getApplicantId() != null
                && current.getApplicantId().equals(operator.getOperatorId())) {
            throw new ServiceException("审核人不得为制单人");
        }
        LocalDateTime now = LocalDateTime.now();
        ResourceConversion patch = new ResourceConversion();
        patch.setId(current.getId());
        patch.setStatus(resultStatus);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setReviewResult(resultStatus);
        txService.review(current, patch, reviewOpinion, operator, key, fingerprint);
    }

    @Override
    public List<String> complete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long conversionId = ValueFormats.requireId(id, "转换单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_COMPLETE,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(conversionId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return loadTargetCodes(replayed);
        }
        ResourceConversion current = requireAccessible(resolvedCompanyId, conversionId, true);
        if (!ResourceArchiveConstants.CONVERSION_STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审核通过状态的转换单允许完成，当前状态：" + current.getStatus());
        }
        ResourceArchive source = archiveMapper.selectById(current.getSourceResourceId());
        if (source == null || !resolvedCompanyId.equals(source.getCompanyId())) {
            throw new ServiceException("原资源档案不存在或无权访问");
        }
        BigDecimal targetQty = current.getTargetQty();
        if (targetQty == null || targetQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("转换目标数量必须大于 0");
        }
        String targetMode = current.getTargetMode();
        int targetCount;
        if (ResourceArchiveConstants.MODE_INDIVIDUAL.equals(targetMode)) {
            if (targetQty.stripTrailingZeros().scale() > 0) {
                throw new ServiceException("逐件转换目标数量必须为整数");
            }
            int count;
            try {
                count = targetQty.intValueExact();
            } catch (ArithmeticException ex) {
                throw new ServiceException("逐件转换目标数量超出允许范围");
            }
            if (count <= 0) {
                throw new ServiceException("转换目标数量必须大于 0");
            }
            if (count > ResourceArchiveConstants.MAX_CONVERT_TARGETS) {
                throw new ServiceException("单次逐件转换目标数量不能超过 "
                        + ResourceArchiveConstants.MAX_CONVERT_TARGETS);
            }
            targetCount = count;
        } else {
            targetCount = 1;
        }
        LocalDateTime now = LocalDateTime.now();
        List<ResourceArchive> targets = new ArrayList<>();
        List<ResourceVersion> versions = new ArrayList<>();
        List<ResourceStatusHistory> histories = new ArrayList<>();
        List<ResourceBatch> batches = new ArrayList<>();
        List<ResourceConversionLine> lines = new ArrayList<>();
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < targetCount; i++) {
            String code = numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null);
            if (!StringUtils.hasText(code)) {
                throw new ServiceException("资源编码生成失败");
            }
            BigDecimal qty = ResourceArchiveConstants.MODE_INDIVIDUAL.equals(targetMode)
                    ? BigDecimal.ONE : targetQty;
            ResourceArchive target = buildTarget(source, current, targetMode, qty, code);
            targets.add(target);
            codes.add(code);
            ResourceVersion version = new ResourceVersion();
            version.setAfterSnapshot(ArchiveSupport.resourceSnapshot(target, null));
            versions.add(version);
            histories.add(new ResourceStatusHistory());
            batches.add(ResourceArchiveConstants.MODE_BATCH.equals(targetMode)
                    ? ArchiveSupport.initialBatch(code, qty, source.getUnitCode()) : null);
            ResourceConversionLine line = new ResourceConversionLine();
            line.setLineNo(i + 1);
            line.setSourceResourceId(current.getSourceResourceId());
            line.setConvertedQty(qty);
            lines.add(line);
        }
        ResourceConversion patch = new ResourceConversion();
        patch.setId(current.getId());
        patch.setStatus(ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED);
        patch.setCompletedAt(now);
        txService.complete(current, patch, targets, versions, histories, batches, lines,
                operator, key, fingerprint);
        return codes;
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceConversionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long conversionId = ValueFormats.requireId(id, "转换单ID");
        String reason = ValueFormats.requireText(
                ArchiveSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "取消原因", ResourceArchiveConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceArchiveConstants.ACTION_CANCEL,
                ArchiveSupport.str(resolvedCompanyId), ArchiveSupport.str(conversionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceConversion current = requireAccessible(resolvedCompanyId, conversionId, true);
        if (!ResourceArchiveConstants.CONVERSION_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消转换单：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceConversion requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        Long conversionId = ValueFormats.requireId(id, "转换单ID");
        ResourceConversion conversion = conversionMapper.selectById(conversionId);
        if (conversion == null || !resolvedCompanyId.equals(conversion.getCompanyId())) {
            throw new ServiceException("资源转换单不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return conversion;
    }

    private ResourceArchive requireConversionSource(Long companyId, Long sourceResourceId) {
        ResourceArchive source = archiveMapper.selectById(sourceResourceId);
        if (source == null || !companyId.equals(source.getCompanyId())) {
            throw new ServiceException("原资源档案不存在或无权访问");
        }
        if (ResourceArchiveConstants.TERMINAL_STATUSES.contains(source.getStatus())) {
            throw new ServiceException("原资源档案已处于终态 " + source.getStatus() + "，不允许发起形态转换");
        }
        return source;
    }

    private static void assertSourceModeMatches(ResourceArchive source, String sourceMode) {
        if (source.getManagementMode() != null && !sourceMode.equals(source.getManagementMode())) {
            throw new ServiceException("原资源档案管理形态与转换来源形态不一致");
        }
    }

    private static ResourceConversion buildFields(ResourceConversionUpsertRequest request) {
        Long sourceResourceId = ValueFormats.requireId(request.getSourceResourceId(), "原资源档案ID");
        String sourceMode = ArchiveSupport.normalizeRequired(request.getSourceMode(),
                ResourceArchiveConstants.MANAGEMENT_MODES, "原管理形态");
        String targetMode = ArchiveSupport.normalizeRequired(request.getTargetMode(),
                ResourceArchiveConstants.MANAGEMENT_MODES, "目标管理形态");
        if (sourceMode.equals(targetMode)) {
            throw new ServiceException("原管理形态与目标管理形态不能相同");
        }
        if (request.getSourceQty() == null) {
            throw new ServiceException("转换来源数量不能为空");
        }
        BigDecimal sourceQty = ValueFormats.requirePositive(request.getSourceQty(), "转换来源数量");
        if (request.getTargetQty() == null) {
            throw new ServiceException("转换目标数量不能为空");
        }
        BigDecimal targetQty = ValueFormats.requirePositive(request.getTargetQty(), "转换目标数量");
        String conversionReason = ValueFormats.requireText(request.getConversionReason(), "转换原因",
                ResourceArchiveConstants.REASON_MAX_LEN);
        ResourceConversion conversion = new ResourceConversion();
        conversion.setSourceResourceId(sourceResourceId);
        conversion.setSourceMode(sourceMode);
        conversion.setTargetMode(targetMode);
        conversion.setSourceQty(sourceQty);
        conversion.setTargetQty(targetQty);
        conversion.setConversionReason(conversionReason);
        return conversion;
    }

    private static List<ResourceConversionLine> normalizeLines(List<ResourceConversionLineRequest> requests,
                                                              Long defaultSourceResourceId) {
        List<ResourceConversionLine> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        Set<Integer> lineNos = new HashSet<>();
        int index = 0;
        for (ResourceConversionLineRequest request : requests) {
            index++;
            if (request == null) {
                throw new ServiceException("转换明细不能为空");
            }
            int lineNo = request.getLineNo() == null ? index : request.getLineNo();
            if (lineNo <= 0) {
                throw new ServiceException("明细行号必须大于 0");
            }
            if (!lineNos.add(lineNo)) {
                throw new ServiceException("转换明细行号重复：" + lineNo);
            }
            Long lineSourceId = request.getSourceResourceId() == null ? defaultSourceResourceId
                    : ValueFormats.requireId(request.getSourceResourceId(), "明细原资源ID");
            if (request.getConvertedQty() == null) {
                throw new ServiceException("转换数量不能为空");
            }
            BigDecimal convertedQty = ValueFormats.requirePositive(request.getConvertedQty(), "转换数量");
            ResourceConversionLine line = new ResourceConversionLine();
            line.setLineNo(lineNo);
            line.setSourceResourceId(lineSourceId);
            line.setConvertedQty(convertedQty);
            result.add(line);
        }
        return result;
    }

    private static boolean resolveApproved(ResourceConversionActionRequest request) {
        Boolean approved = request.getApproved();
        Boolean fromDecision = null;
        String rawDecision = ArchiveSupport.upperOrNull(request.getDecision());
        if (rawDecision != null) {
            if (ResourceArchiveConstants.DECISION_APPROVE.equals(rawDecision)
                    || ResourceArchiveConstants.DECISION_APPROVED.equals(rawDecision)) {
                fromDecision = Boolean.TRUE;
            } else if (ResourceArchiveConstants.DECISION_REJECT.equals(rawDecision)
                    || ResourceArchiveConstants.DECISION_REJECTED.equals(rawDecision)) {
                fromDecision = Boolean.FALSE;
            } else {
                throw new ServiceException("审核结论不正确：" + rawDecision);
            }
        }
        if (approved == null && fromDecision == null) {
            throw new ServiceException("审核结论不能为空");
        }
        if (approved != null && fromDecision != null && !approved.equals(fromDecision)) {
            throw new ServiceException("审核结论不一致");
        }
        return approved != null ? approved : fromDecision;
    }

    private static ResourceArchive buildTarget(ResourceArchive source, ResourceConversion conversion,
                                               String targetMode, BigDecimal qty, String code) {
        ResourceArchive target = new ResourceArchive();
        target.setCompanyId(conversion.getCompanyId());
        target.setCategoryId(source.getCategoryId());
        target.setResourceCode(code);
        target.setResourceName(source.getResourceName());
        target.setManagementMode(targetMode);
        target.setBrand(source.getBrand());
        target.setModel(source.getModel());
        target.setSpecification(source.getSpecification());
        target.setAcquisitionType(source.getAcquisitionType() == null
                ? ResourceArchiveConstants.DEFAULT_ACQUISITION_TYPE : source.getAcquisitionType());
        target.setAcquisitionDate(source.getAcquisitionDate());
        target.setWarrantyStart(source.getWarrantyStart());
        target.setWarrantyEnd(source.getWarrantyEnd());
        target.setUsefulLifeMonths(source.getUsefulLifeMonths());
        target.setQuantity(qty);
        target.setUnitCode(source.getUnitCode());
        target.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        target.setManagerDeptId(source.getManagerDeptId());
        target.setManagerEmployeeId(source.getManagerEmployeeId());
        target.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        target.setVersionNo(1);
        target.setDescription(source.getDescription());
        target.setRemark(source.getRemark());
        return target;
    }

    private List<String> loadTargetCodes(Long conversionId) {
        List<ResourceConversionLine> lines = lineMapper.selectList(
                Wrappers.<ResourceConversionLine>lambdaQuery()
                        .eq(ResourceConversionLine::getConversionId, conversionId)
                        .orderByAsc(ResourceConversionLine::getLineNo));
        List<String> codes = new ArrayList<>();
        if (lines == null) {
            return codes;
        }
        for (ResourceConversionLine line : lines) {
            if (line.getTargetResourceId() == null) {
                continue;
            }
            ResourceArchive target = archiveMapper.selectById(line.getTargetResourceId());
            if (target != null && StringUtils.hasText(target.getResourceCode())) {
                codes.add(target.getResourceCode());
            }
        }
        return codes;
    }

    private static String conversionFingerprint(ResourceConversion conversion) {
        return String.join("|",
                ArchiveSupport.str(conversion.getSourceResourceId()),
                ArchiveSupport.str(conversion.getSourceMode()),
                ArchiveSupport.str(conversion.getTargetMode()),
                ValueFormats.decimal(conversion.getSourceQty()),
                ValueFormats.decimal(conversion.getTargetQty()),
                ArchiveSupport.str(conversion.getConversionReason()));
    }

    private static String linesFingerprint(List<ResourceConversionLine> lines) {
        List<String> items = new ArrayList<>();
        for (ResourceConversionLine line : lines) {
            items.add(String.join("|", ArchiveSupport.str(line.getLineNo()),
                    ArchiveSupport.str(line.getSourceResourceId()),
                    ValueFormats.decimal(line.getConvertedQty())));
        }
        return ArchiveSupport.listFingerprint(items);
    }

    private static void fillVO(ResourceConversionVO vo, ResourceConversion conversion) {
        vo.setId(ValueFormats.id(conversion.getId()));
        vo.setCompanyId(ValueFormats.id(conversion.getCompanyId()));
        vo.setConversionNo(conversion.getConversionNo());
        vo.setSourceResourceId(ValueFormats.id(conversion.getSourceResourceId()));
        vo.setSourceMode(conversion.getSourceMode());
        vo.setTargetMode(conversion.getTargetMode());
        vo.setSourceQty(ValueFormats.decimal(conversion.getSourceQty()));
        vo.setTargetQty(ValueFormats.decimal(conversion.getTargetQty()));
        vo.setConversionReason(conversion.getConversionReason());
        vo.setStatus(conversion.getStatus());
        vo.setApplicantId(ValueFormats.id(conversion.getApplicantId()));
        vo.setReviewerId(ValueFormats.id(conversion.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(conversion.getReviewedAt()));
        vo.setReviewResult(conversion.getReviewResult());
        vo.setCompletedAt(ValueFormats.dateTime(conversion.getCompletedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(conversion.getCreatedAt()));
    }

    private ResourceConversionLineVO toLineVO(ResourceConversionLine line) {
        ResourceConversionLineVO vo = new ResourceConversionLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setConversionId(ValueFormats.id(line.getConversionId()));
        vo.setLineNo(line.getLineNo());
        vo.setSourceResourceId(ValueFormats.id(line.getSourceResourceId()));
        vo.setTargetResourceId(ValueFormats.id(line.getTargetResourceId()));
        vo.setConvertedQty(ValueFormats.decimal(line.getConvertedQty()));
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }
}
