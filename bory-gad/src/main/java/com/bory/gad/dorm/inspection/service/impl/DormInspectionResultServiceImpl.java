package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultReplaceRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.service.IDormInspectionResultService;
import com.bory.gad.dorm.inspection.vo.DormInspectionResultVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 宿舍检查结果明细编排：明细表无 company_id，归属经检查记录校验；
 * 仅草稿(DRAFT)检查记录可新增/修改/删除/整体替换结果明细；
 * 检查项目必须存在且归属同公司（关联计划时须属于该检查计划）；
 * 启用评分的项目必须具备得分且不超过最高分；FAIL 或需整改时必须填写问题描述；
 * 同一检查记录下检查项目结果唯一（批量替换做重复校验）。
 */
@Service
public class DormInspectionResultServiceImpl implements IDormInspectionResultService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION_RESULT;

    private static final String DRAFT_ONLY_MESSAGE = "仅草稿(DRAFT)状态的检查记录可维护结果明细";

    private final DormInspectionResultTxService txService;

    private final DormInspectionResultMapper resultMapper;

    private final DormInspectionMapper inspectionMapper;

    private final DormInspectionItemMapper itemMapper;

    private final DormInspectionPlanMapper planMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormInspectionResultServiceImpl(DormInspectionResultTxService txService,
                                           DormInspectionResultMapper resultMapper,
                                           DormInspectionMapper inspectionMapper,
                                           DormInspectionItemMapper itemMapper,
                                           DormInspectionPlanMapper planMapper,
                                           IdempotencyGuard idempotencyGuard,
                                           CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.resultMapper = resultMapper;
        this.inspectionMapper = inspectionMapper;
        this.itemMapper = itemMapper;
        this.planMapper = planMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormInspectionResultVO> page(DormInspectionResultQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormInspectionSupport.requireCompany(query.getCompanyId());
        Long inspectionId = ValueFormats.requireId(query.getInspectionId(), "检查记录ID");
        requireInspection(companyId, inspectionId);
        long pageNum = DormInspectionSupport.pageNum(query.getPageNum());
        long pageSize = DormInspectionSupport.pageSize(query.getPageSize());
        Page<DormInspectionResult> page = new Page<>(pageNum, pageSize);
        Integer rectificationRequired = query.getRectificationRequired() == null ? null
                : DormInspectionSupport.flag(query.getRectificationRequired(),
                DormInspectionConstants.FLAG_NO, "是否需整改");
        var wrapper = Wrappers.<DormInspectionResult>lambdaQuery()
                .eq(DormInspectionResult::getInspectionId, inspectionId)
                .eq(StringUtils.hasText(query.getResultValue()), DormInspectionResult::getResultValue,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getResultValue(),
                                DormInspectionConstants.RESULT_VALUES, "检查结果"))
                .eq(rectificationRequired != null, DormInspectionResult::getRectificationRequired,
                        rectificationRequired)
                .orderByAsc(DormInspectionResult::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormInspectionResult::getItemNameSnapshot, query.getKeyword().trim());
        }
        IPage<DormInspectionResult> source = resultMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormInspectionResultVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormInspectionResult> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormInspectionResultVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        Long resultId = ValueFormats.requireId(id, "检查结果明细ID");
        DormInspectionResult result = resultMapper.selectById(resultId);
        if (result == null) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        DormInspection inspection = inspectionMapper.selectById(result.getInspectionId());
        if (inspection == null || !resolvedCompanyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        return toVO(result);
    }

    @Override
    public String add(DormInspectionResultRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long inspectionId = ValueFormats.requireId(request.getInspectionId(), "检查记录ID");
        Long inspectionItemId = ValueFormats.requireId(request.getInspectionItemId(), "检查项目ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RESULT_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_ADD,
                DormInspectionSupport.str(companyId), DormInspectionSupport.str(inspectionId),
                DormInspectionSupport.str(inspectionItemId), request.getItemNameSnapshot(),
                request.getResultValue(), DormInspectionSupport.decimal(request.getScore()),
                request.getFindingDescription(),
                DormInspectionSupport.str(request.getRectificationRequired()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormInspection inspection = requireInspection(companyId, inspectionId);
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(inspection.getStatus())) {
            throw new ServiceException(DRAFT_ONLY_MESSAGE);
        }
        DormInspectionResult result = buildValidatedResult(companyId, inspection, request, inspectionItemId);
        assertItemUnique(inspectionId, inspectionItemId, null);
        Long id = txService.add(inspection, result, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormInspectionResultRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long resultId = ValueFormats.requireId(id, "检查结果明细ID");
        DormInspectionResult current = resultMapper.selectById(resultId);
        if (current == null) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        DormInspection inspection = inspectionMapper.selectById(current.getInspectionId());
        if (inspection == null || !companyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        if (request.getInspectionId() != null && !request.getInspectionId().equals(current.getInspectionId())) {
            throw new ServiceException("检查结果明细所属检查记录不允许修改");
        }
        Long inspectionItemId = ValueFormats.requireId(request.getInspectionItemId(), "检查项目ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RESULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_UPDATE,
                DormInspectionSupport.str(companyId), DormInspectionSupport.str(current.getInspectionId()),
                DormInspectionSupport.str(resultId), DormInspectionSupport.str(inspectionItemId),
                request.getItemNameSnapshot(), request.getResultValue(),
                DormInspectionSupport.decimal(request.getScore()), request.getFindingDescription(),
                DormInspectionSupport.str(request.getRectificationRequired()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(inspection.getStatus())) {
            throw new ServiceException(DRAFT_ONLY_MESSAGE);
        }
        DormInspectionResult patch = buildValidatedResult(companyId, inspection, request, inspectionItemId);
        assertItemUnique(current.getInspectionId(), inspectionItemId, resultId);
        patch.setId(current.getId());
        txService.update(inspection, current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long resultId = ValueFormats.requireId(id, "检查结果明细ID");
        DormInspectionResult result = resultMapper.selectById(resultId);
        if (result == null) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        DormInspection inspection = inspectionMapper.selectById(result.getInspectionId());
        if (inspection == null || !resolvedCompanyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查结果明细不存在或无权访问");
        }
        String reason = DormInspectionConstants.DEFAULT_RESULT_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_DELETE,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(result.getInspectionId()),
                DormInspectionSupport.str(resultId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(inspection.getStatus())) {
            throw new ServiceException(DRAFT_ONLY_MESSAGE);
        }
        txService.delete(inspection, result, reason, operator, key, fingerprint);
    }

    @Override
    public int replace(DormInspectionResultReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long inspectionId = ValueFormats.requireId(request.getInspectionId(), "检查记录ID");
        List<DormInspectionResultRequest> items = request.getItems() == null ? List.of() : request.getItems();
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RESULT_REPLACE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(DormInspectionConstants.ACTION_REPLACE);
        parts.add(DormInspectionSupport.str(companyId));
        parts.add(DormInspectionSupport.str(inspectionId));
        parts.add(DormInspectionSupport.str(items.size()));
        for (DormInspectionResultRequest item : items) {
            if (item == null) {
                throw new ServiceException("检查结果明细不能为空");
            }
            parts.add(DormInspectionSupport.str(item.getInspectionItemId()));
            parts.add(item.getItemNameSnapshot());
            parts.add(item.getResultValue());
            parts.add(DormInspectionSupport.decimal(item.getScore()));
            parts.add(item.getFindingDescription());
            parts.add(DormInspectionSupport.str(item.getRectificationRequired()));
        }
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            Long count = resultMapper.selectCount(Wrappers.<DormInspectionResult>lambdaQuery()
                    .eq(DormInspectionResult::getInspectionId, inspectionId));
            return count == null ? 0 : count.intValue();
        }
        DormInspection inspection = requireInspection(companyId, inspectionId);
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(inspection.getStatus())) {
            throw new ServiceException(DRAFT_ONLY_MESSAGE);
        }
        List<DormInspectionResult> results = new ArrayList<>();
        Set<Long> seenItems = new HashSet<>();
        for (DormInspectionResultRequest item : items) {
            if (item == null) {
                throw new ServiceException("检查结果明细不能为空");
            }
            Long inspectionItemId = ValueFormats.requireId(item.getInspectionItemId(), "检查项目ID");
            if (!seenItems.add(inspectionItemId)) {
                throw new ServiceException("检查项目结果重复：" + inspectionItemId);
            }
            results.add(buildValidatedResult(companyId, inspection, item, inspectionItemId));
        }
        return txService.replace(inspection, results, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormInspection requireInspection(Long companyId, Long inspectionId) {
        DormInspection inspection = inspectionMapper.selectById(inspectionId);
        if (inspection == null || !companyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查记录不存在或无权访问");
        }
        return inspection;
    }

    private DormInspectionItem resolveItem(Long companyId, DormInspection inspection, Long inspectionItemId) {
        DormInspectionItem item = itemMapper.selectById(inspectionItemId);
        if (item == null) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        DormInspectionPlan itemPlan = planMapper.selectById(item.getPlanId());
        if (itemPlan == null || !companyId.equals(itemPlan.getCompanyId())) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        if (inspection.getPlanId() != null && !inspection.getPlanId().equals(item.getPlanId())) {
            throw new ServiceException("检查项目不属于该检查计划");
        }
        return item;
    }

    private DormInspectionResult buildValidatedResult(Long companyId, DormInspection inspection,
                                                      DormInspectionResultRequest request, Long inspectionItemId) {
        DormInspectionItem item = resolveItem(companyId, inspection, inspectionItemId);
        String resultValue = DormInspectionSupport.normalizeRequired(request.getResultValue(),
                DormInspectionConstants.RESULT_VALUES, "检查结果");
        BigDecimal score = DormInspectionSupport.optionalNotNegative(request.getScore(), "得分");
        if (score != null && item.getMaxScore() != null && score.compareTo(item.getMaxScore()) > 0) {
            throw new ServiceException("得分不能超过检查项目最高分");
        }
        if (Integer.valueOf(DormInspectionConstants.FLAG_YES).equals(item.getScoringEnabled())
                && score == null) {
            throw new ServiceException("启用评分的检查项目必须填写得分");
        }
        String findingDescription = ValueFormats.trimToNull(request.getFindingDescription(),
                DormInspectionConstants.FINDING_DESC_MAX_LEN, "问题描述");
        if (DormInspectionConstants.RESULT_VALUE_FAIL.equals(resultValue) && findingDescription == null) {
            throw new ServiceException("检查结果为不合格(FAIL)时必须填写问题描述");
        }
        Integer rectificationRequired = DormInspectionSupport.flag(request.getRectificationRequired(),
                DormInspectionConstants.FLAG_NO, "是否需整改");
        if (rectificationRequired == DormInspectionConstants.FLAG_YES && findingDescription == null) {
            throw new ServiceException("需整改时必须填写问题描述");
        }
        String snapshot = ValueFormats.trimToNull(request.getItemNameSnapshot(),
                DormInspectionConstants.ITEM_NAME_MAX_LEN, "检查项目名称快照");
        if (snapshot == null) {
            snapshot = item.getItemName();
        }
        DormInspectionResult result = new DormInspectionResult();
        result.setInspectionItemId(inspectionItemId);
        result.setItemNameSnapshot(snapshot);
        result.setResultValue(resultValue);
        result.setScore(score);
        result.setFindingDescription(findingDescription);
        result.setRectificationRequired(rectificationRequired);
        return result;
    }

    private void assertItemUnique(Long inspectionId, Long inspectionItemId, Long excludeId) {
        Long count = resultMapper.selectCount(Wrappers.<DormInspectionResult>lambdaQuery()
                .eq(DormInspectionResult::getInspectionId, inspectionId)
                .eq(DormInspectionResult::getInspectionItemId, inspectionItemId)
                .ne(excludeId != null, DormInspectionResult::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("该检查项目结果已存在");
        }
    }

    private DormInspectionResultVO toVO(DormInspectionResult result) {
        DormInspectionResultVO vo = new DormInspectionResultVO();
        vo.setId(ValueFormats.id(result.getId()));
        vo.setInspectionId(ValueFormats.id(result.getInspectionId()));
        vo.setInspectionItemId(ValueFormats.id(result.getInspectionItemId()));
        vo.setItemNameSnapshot(result.getItemNameSnapshot());
        vo.setResultValue(result.getResultValue());
        vo.setScore(DormInspectionSupport.decimal(result.getScore()));
        vo.setFindingDescription(result.getFindingDescription());
        vo.setRectificationRequired(result.getRectificationRequired());
        vo.setCreatedAt(DormInspectionSupport.dateTime(result.getCreatedAt()));
        return vo;
    }
}
