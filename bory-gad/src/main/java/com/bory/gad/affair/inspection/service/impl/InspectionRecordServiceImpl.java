package com.bory.gad.affair.inspection.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.domain.InspectionRecord;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.domain.AffairInspectionResult;
import com.bory.gad.affair.inspection.dto.InspectionRecordActionRequest;
import com.bory.gad.affair.inspection.dto.InspectionRecordQuery;
import com.bory.gad.affair.inspection.dto.InspectionRecordUpsertRequest;
import com.bory.gad.affair.inspection.dto.InspectionResultInput;
import com.bory.gad.affair.inspection.mapper.InspectionRecordMapper;
import com.bory.gad.affair.inspection.service.IInspectionRecordService;
import com.bory.gad.affair.inspection.vo.InspectionRecordDetailVO;
import com.bory.gad.affair.inspection.vo.InspectionRecordVO;
import com.bory.gad.affair.inspection.vo.InspectionResultVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 行政巡检记录编排（gad_admin_inspection_record / gad_admin_inspection_result）。
 *
 * <p>记录：DRAFT（可改明细）→ COMPLETED（提交完成，校验必检项并自动生成整改记录）→ 复核（非巡检人本人）；
 * DRAFT 或未复核的 COMPLETED → CANCELLED。
 * 结果明细：FAIL 必填问题描述；仅 FAIL 可要求整改（rectification_required=1）。
 * 汇总规则：有 FAIL 则 FAIL，否则有 NOT_APPLICABLE 则 CONDITIONAL，否则 PASS。
 * 写操作成功后尽力追加业务历史（gad_admin_affair_history），历史失败不阻断主流程。
 */
@Service
public class InspectionRecordServiceImpl implements IInspectionRecordService {

    private static final Logger log = LoggerFactory.getLogger(InspectionRecordServiceImpl.class);

    private static final String BIZ = InspectionTxService.BIZ_RECORD;

    private final InspectionTxService txService;

    private final InspectionRecordMapper recordMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IAffairHistoryService historyService;

    private final ObjectMapper objectMapper;

    public InspectionRecordServiceImpl(InspectionTxService txService, InspectionRecordMapper recordMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver,
                                       BusinessNumberGenerator numberGenerator,
                                       IAffairHistoryService historyService, ObjectMapper objectMapper) {
        this.txService = txService;
        this.recordMapper = recordMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<InspectionRecordVO> page(InspectionRecordQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<InspectionRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<InspectionRecord>lambdaQuery()
                .eq(InspectionRecord::getCompanyId, companyId)
                .eq(query.getPlanId() != null, InspectionRecord::getPlanId, query.getPlanId())
                .eq(StringUtils.hasText(query.getRecordStatus()), InspectionRecord::getRecordStatus,
                        upperOrNull(query.getRecordStatus()))
                .eq(StringUtils.hasText(query.getInspectionResult()), InspectionRecord::getInspectionResult,
                        upperOrNull(query.getInspectionResult()))
                .eq(StringUtils.hasText(query.getInspectionType()), InspectionRecord::getInspectionType,
                        upperOrNull(query.getInspectionType()))
                .eq(query.getLocationId() != null, InspectionRecord::getLocationId, query.getLocationId())
                .eq(query.getInspectorId() != null, InspectionRecord::getInspectorId, query.getInspectorId())
                .ge(query.getInspectionFrom() != null, InspectionRecord::getInspectionAt, query.getInspectionFrom())
                .le(query.getInspectionTo() != null, InspectionRecord::getInspectionAt, query.getInspectionTo())
                .orderByDesc(InspectionRecord::getCreatedAt)
                .orderByDesc(InspectionRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(InspectionRecord::getInspectionNo, kw).or()
                    .like(InspectionRecord::getLocationSnapshot, kw));
        }
        IPage<InspectionRecord> source = recordMapper.selectPage(page, wrapper);
        Page<InspectionRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public InspectionRecordDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        InspectionRecord record = requireRecord(company, id);
        InspectionRecordDetailVO vo = new InspectionRecordDetailVO();
        fillVO(vo, record);
        List<AffairInspectionResult> results = txService.listResults(record.getId());
        vo.setResults(results == null ? new ArrayList<>()
                : results.stream().map(this::toResultVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 草稿维护

    @Override
    public String create(InspectionRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(InspectionConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        AffairInspectionPlan plan = resolvePlan(companyId, request.getPlanId(), true);
        InspectionRecord record = new InspectionRecord();
        record.setCompanyId(companyId);
        applyRecordHeader(record, request, plan);
        List<AffairInspectionResult> results = buildResults(plan, request.getResults());
        applySummary(record, results);
        record.setRecordStatus(InspectionConstants.RECORD_STATUS_DRAFT);
        record.setInspectorId(operator.getOperatorId());
        record.setInspectorName(operator.getOperatorName());
        record.setInspectionNo(numberGenerator.next(InspectionConstants.NUMBER_RECORD, companyId));
        Long id = txService.createRecord(record, results, operator, key, fingerprint);
        record.setId(id);
        recordHistory(companyId, id, AffairHistoryConstants.CHANGE_CREATE, null, record, null, operator);
        return String.valueOf(id);
    }

    @Override
    public void update(Long companyIdRaw, Long id, InspectionRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw != null ? companyIdRaw : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long recordId = ValueFormats.requireId(id, "巡检记录ID");
        String fingerprint = upsertFingerprint(InspectionConstants.ACTION_UPDATE, companyId, recordId, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRecord current = requireRecord(companyId, recordId);
        if (!InspectionConstants.RECORD_STATUS_DRAFT.equals(current.getRecordStatus())) {
            throw new ServiceException("仅草稿巡检记录可修改，当前状态：" + current.getRecordStatus());
        }
        AffairInspectionPlan plan = resolvePlan(companyId, request.getPlanId(), false);
        InspectionRecord patch = new InspectionRecord();
        patch.setId(current.getId());
        applyRecordHeader(patch, request, plan);
        List<AffairInspectionResult> results = buildResults(plan, request.getResults());
        applySummary(patch, results);
        txService.updateRecord(companyId, current, patch, results, operator, key, fingerprint);
        fillSnapshotFields(patch, current);
        recordHistory(companyId, recordId, AffairHistoryConstants.CHANGE_UPDATE, current, patch, null, operator);
    }

    // ------------------------------------------------------------ 流程动作

    @Override
    public void complete(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "巡检记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_COMPLETE,
                str(companyId), str(recordId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRecord current = requireRecord(companyId, recordId);
        if (!InspectionConstants.RECORD_STATUS_DRAFT.equals(current.getRecordStatus())) {
            throw new ServiceException("仅草稿巡检记录可提交完成，当前状态：" + current.getRecordStatus());
        }
        List<AffairInspectionResult> results = txService.listResults(recordId);
        if (results == null || results.isEmpty()) {
            throw new ServiceException("巡检记录至少需要一条检查结果");
        }
        AffairInspectionPlan plan = current.getPlanId() == null ? null : requirePlan(companyId, current.getPlanId());
        Set<Long> answeredItemIds = new HashSet<>();
        int problemCount = 0;
        boolean anyFail = false;
        boolean anyNotApplicable = false;
        for (AffairInspectionResult result : results) {
            String resultStatus = upperOrNull(result.getResultStatus());
            if (resultStatus == null || !InspectionConstants.RESULT_STATUSES.contains(resultStatus)) {
                throw new ServiceException("检查结果状态不正确，仅支持 PASS/FAIL/NOT_APPLICABLE");
            }
            if (InspectionConstants.RESULT_STATUS_FAIL.equals(resultStatus)
                    && !StringUtils.hasText(result.getProblemDescription())) {
                throw new ServiceException("不合格项必须填写问题描述");
            }
            int rectificationRequired = result.getRectificationRequired() == null
                    ? 0 : result.getRectificationRequired();
            if (rectificationRequired != 0 && rectificationRequired != 1) {
                throw new ServiceException("是否需要整改只能为 0 或 1");
            }
            if (rectificationRequired == 1 && !InspectionConstants.RESULT_STATUS_FAIL.equals(resultStatus)) {
                throw new ServiceException("仅不合格项可要求整改");
            }
            if (result.getInspectionItemId() != null) {
                answeredItemIds.add(result.getInspectionItemId());
            }
            if (InspectionConstants.RESULT_STATUS_FAIL.equals(resultStatus)) {
                anyFail = true;
                problemCount++;
            } else if (InspectionConstants.RESULT_STATUS_NOT_APPLICABLE.equals(resultStatus)) {
                anyNotApplicable = true;
            }
        }
        if (plan != null) {
            List<AffairInspectionItem> planItems = txService.listItems(plan.getId());
            List<String> missing = new ArrayList<>();
            if (planItems != null) {
                for (AffairInspectionItem item : planItems) {
                    if (InspectionConstants.ITEM_STATUS_ACTIVE.equals(item.getStatus())
                            && item.getRequiredFlag() != null && item.getRequiredFlag() == 1
                            && !answeredItemIds.contains(item.getId())) {
                        missing.add(StringUtils.hasText(item.getItemName()) ? item.getItemName()
                                : item.getItemCode());
                    }
                }
            }
            if (!missing.isEmpty()) {
                throw new ServiceException("缺少必检项目：" + String.join("、", missing));
            }
        }
        List<InspectionRectification> rectifications = new ArrayList<>();
        for (AffairInspectionResult result : results) {
            if (result.getRectificationRequired() != null && result.getRectificationRequired() == 1) {
                InspectionRectification rectification = new InspectionRectification();
                rectification.setRectificationNo(
                        numberGenerator.next(InspectionConstants.NUMBER_RECTIFICATION, companyId));
                rectification.setInspectionResultId(result.getId());
                String description = StringUtils.hasText(result.getProblemDescription())
                        ? result.getProblemDescription().trim()
                        : result.getItemNameSnapshot() + " 整改";
                rectification.setRectificationDescription(description);
                if (plan != null) {
                    rectification.setResponsibleDepartmentId(plan.getResponsibleDepartmentId());
                    rectification.setResponsibleEmployeeId(plan.getResponsibleEmployeeId());
                }
                rectification.setRectificationStatus(InspectionConstants.RECTIFICATION_OPEN);
                rectification.setCreatedBy(operator.getOperatorId());
                rectifications.add(rectification);
            }
        }
        InspectionRecord patch = new InspectionRecord();
        patch.setInspectionResult(anyFail ? InspectionConstants.INSPECTION_RESULT_FAIL
                : (anyNotApplicable ? InspectionConstants.INSPECTION_RESULT_CONDITIONAL
                : InspectionConstants.INSPECTION_RESULT_PASS));
        patch.setProblemCount(problemCount);
        patch.setRecordStatus(InspectionConstants.RECORD_STATUS_COMPLETED);
        txService.completeRecord(companyId, current, patch, rectifications, operator, key, fingerprint);
        fillSnapshotFields(patch, current);
        recordHistory(companyId, recordId, AffairHistoryConstants.CHANGE_SUBMIT, current, patch, null, operator);
    }

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "巡检记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_CONFIRM,
                str(companyId), str(recordId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRecord current = requireRecord(companyId, recordId);
        if (!InspectionConstants.RECORD_STATUS_COMPLETED.equals(current.getRecordStatus())) {
            throw new ServiceException("仅已完成的巡检记录可复核，当前状态：" + current.getRecordStatus());
        }
        if (current.getConfirmedBy() != null) {
            throw new ServiceException("巡检记录已复核，请勿重复复核");
        }
        if (operator.getOperatorId() != null && operator.getOperatorId().equals(current.getInspectorId())) {
            throw new ServiceException("复核人不能是巡检人本人，请交由他人复核");
        }
        InspectionRecord patch = new InspectionRecord();
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(LocalDateTime.now());
        txService.confirmRecord(companyId, recordId, patch, operator, key, fingerprint);
        fillSnapshotFields(patch, current);
        recordHistory(companyId, recordId, AffairHistoryConstants.CHANGE_CONFIRM, current, patch, null, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, InspectionRecordActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "巡检记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = ValueFormats.requireText(actionReason(request), "取消原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_CANCEL,
                str(companyId), str(recordId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRecord current = requireRecord(companyId, recordId);
        String fromStatus = current.getRecordStatus();
        if (InspectionConstants.RECORD_STATUS_COMPLETED.equals(fromStatus)) {
            if (current.getConfirmedBy() != null) {
                throw new ServiceException("已复核的巡检记录不可取消");
            }
        } else if (!InspectionConstants.RECORD_STATUS_DRAFT.equals(fromStatus)) {
            throw new ServiceException("当前状态不可取消，当前状态：" + fromStatus);
        }
        InspectionRecord patch = new InspectionRecord();
        patch.setRecordStatus(InspectionConstants.RECORD_STATUS_CANCELLED);
        txService.cancelRecord(companyId, recordId, fromStatus, patch, reason, operator, key, fingerprint);
        fillSnapshotFields(patch, current);
        recordHistory(companyId, recordId, AffairHistoryConstants.CHANGE_CANCEL, current, patch, reason, operator);
    }

    // ------------------------------------------------------------ 内部装配与校验

    private void applyRecordHeader(InspectionRecord target, InspectionRecordUpsertRequest request,
                                   AffairInspectionPlan plan) {
        String rawType = StringUtils.hasText(request.getInspectionType())
                ? request.getInspectionType() : (plan == null ? null : plan.getInspectionType());
        target.setPlanId(plan == null ? null : plan.getId());
        target.setInspectionType(normalizeInspectionType(rawType));
        Long locationId = request.getLocationId() != null
                ? request.getLocationId() : (plan == null ? null : plan.getLocationId());
        target.setLocationId(locationId);
        target.setLocationSnapshot(ValueFormats.trimToNull(request.getLocationSnapshot(), 500, "地点快照"));
        target.setInspectionAt(request.getInspectionAt() == null ? LocalDateTime.now() : request.getInspectionAt());
        target.setSummary(ValueFormats.trimToNull(request.getSummary(), 2000, "巡检总结"));
    }

    private List<AffairInspectionResult> buildResults(AffairInspectionPlan plan, List<InspectionResultInput> inputs) {
        List<AffairInspectionResult> results = new ArrayList<>();
        if (inputs == null) {
            return results;
        }
        Map<Long, AffairInspectionItem> planItemMap = new HashMap<>();
        if (plan != null) {
            List<AffairInspectionItem> planItems = txService.listItems(plan.getId());
            if (planItems != null) {
                for (AffairInspectionItem item : planItems) {
                    if (item.getId() != null) {
                        planItemMap.put(item.getId(), item);
                    }
                }
            }
        }
        for (InspectionResultInput input : inputs) {
            if (input == null) {
                throw new ServiceException("检查结果明细不能为空");
            }
            AffairInspectionResult result = new AffairInspectionResult();
            String resultStatus = normalizeResultStatus(input.getResultStatus());
            result.setResultStatus(resultStatus);
            Long itemId = input.getInspectionItemId();
            String itemName = ValueFormats.trimToNull(input.getItemNameSnapshot(), 128, "项目名称");
            if (itemId != null) {
                if (plan == null) {
                    throw new ServiceException("未关联巡检计划，不能指定检查项目");
                }
                AffairInspectionItem planItem = planItemMap.get(itemId);
                if (planItem == null) {
                    throw new ServiceException("巡检项目不存在或不属于关联的巡检计划");
                }
                if (itemName == null) {
                    itemName = planItem.getItemName();
                }
            }
            if (!StringUtils.hasText(itemName)) {
                throw new ServiceException("项目名称不能为空");
            }
            result.setInspectionItemId(itemId);
            result.setItemNameSnapshot(itemName);
            result.setResultValue(ValueFormats.trimToNull(input.getResultValue(), 500, "检查结果值"));
            String problem = ValueFormats.trimToNull(input.getProblemDescription(), 2000, "问题描述");
            if (InspectionConstants.RESULT_STATUS_FAIL.equals(resultStatus) && problem == null) {
                throw new ServiceException("不合格项必须填写问题描述");
            }
            result.setProblemDescription(problem);
            int rectificationRequired = normalizeFlag(input.getRectificationRequired(), "是否需要整改", 0);
            if (rectificationRequired == 1 && !InspectionConstants.RESULT_STATUS_FAIL.equals(resultStatus)) {
                throw new ServiceException("仅不合格项可要求整改");
            }
            result.setRectificationRequired(rectificationRequired);
            result.setFileRelationId(input.getFileRelationId());
            results.add(result);
        }
        return results;
    }

    private void applySummary(InspectionRecord record, List<AffairInspectionResult> results) {
        int problemCount = 0;
        boolean anyFail = false;
        boolean anyNotApplicable = false;
        for (AffairInspectionResult result : results) {
            if (InspectionConstants.RESULT_STATUS_FAIL.equals(result.getResultStatus())) {
                anyFail = true;
                problemCount++;
            } else if (InspectionConstants.RESULT_STATUS_NOT_APPLICABLE.equals(result.getResultStatus())) {
                anyNotApplicable = true;
            }
        }
        record.setProblemCount(problemCount);
        record.setInspectionResult(anyFail ? InspectionConstants.INSPECTION_RESULT_FAIL
                : (anyNotApplicable ? InspectionConstants.INSPECTION_RESULT_CONDITIONAL
                : InspectionConstants.INSPECTION_RESULT_PASS));
    }

    private InspectionRecord requireRecord(Long companyId, Long id) {
        Long recordId = ValueFormats.requireId(id, "巡检记录ID");
        InspectionRecord record = txService.selectRecordInCompany(companyId, recordId);
        if (record == null) {
            throw new ServiceException("巡检记录不存在或无权访问");
        }
        return record;
    }

    private AffairInspectionPlan requirePlan(Long companyId, Long planId) {
        AffairInspectionPlan plan = txService.selectPlanInCompany(companyId, planId);
        if (plan == null) {
            throw new ServiceException("巡检计划不存在或无权访问");
        }
        return plan;
    }

    private AffairInspectionPlan resolvePlan(Long companyId, Long planId, boolean rejectClosed) {
        if (planId == null) {
            return null;
        }
        AffairInspectionPlan plan = requirePlan(companyId, planId);
        if (rejectClosed && InspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getPlanStatus())) {
            throw new ServiceException("巡检计划已关闭，不能创建巡检记录");
        }
        return plan;
    }

    // ------------------------------------------------------------ 指纹/历史/视图

    private String upsertFingerprint(String action, Long companyId, Long recordId,
                                     InspectionRecordUpsertRequest request) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(str(companyId));
        parts.add(str(recordId));
        parts.add(str(request.getPlanId()));
        parts.add(trim(request.getInspectionType()));
        parts.add(str(request.getLocationId()));
        parts.add(trim(request.getLocationSnapshot()));
        parts.add(str(request.getInspectionAt()));
        parts.add(trim(request.getSummary()));
        List<InspectionResultInput> inputs = request.getResults();
        parts.add(inputs == null ? "0" : String.valueOf(inputs.size()));
        if (inputs != null) {
            for (InspectionResultInput input : inputs) {
                if (input == null) {
                    parts.add("null");
                    continue;
                }
                parts.add(str(input.getInspectionItemId()));
                parts.add(trim(input.getItemNameSnapshot()));
                parts.add(trim(input.getResultValue()));
                parts.add(trim(input.getResultStatus()));
                parts.add(trim(input.getProblemDescription()));
                parts.add(str(input.getRectificationRequired()));
                parts.add(str(input.getFileRelationId()));
            }
        }
        return RequestFingerprint.of(parts);
    }

    private void fillSnapshotFields(InspectionRecord target, InspectionRecord source) {
        target.setInspectionNo(source.getInspectionNo());
        if (target.getPlanId() == null) {
            target.setPlanId(source.getPlanId());
        }
        if (!StringUtils.hasText(target.getInspectionType())) {
            target.setInspectionType(source.getInspectionType());
        }
        if (target.getInspectionResult() == null) {
            target.setInspectionResult(source.getInspectionResult());
        }
        if (target.getProblemCount() == null) {
            target.setProblemCount(source.getProblemCount());
        }
        if (target.getRecordStatus() == null) {
            target.setRecordStatus(source.getRecordStatus());
        }
        if (target.getInspectorId() == null) {
            target.setInspectorId(source.getInspectorId());
        }
        if (target.getConfirmedBy() == null) {
            target.setConfirmedBy(source.getConfirmedBy());
        }
        if (target.getSummary() == null) {
            target.setSummary(source.getSummary());
        }
    }

    private void recordHistory(Long companyId, Long recordId, String changeType, InspectionRecord before,
                               InspectionRecord after, String reason, OperatorContext operator) {
        if (historyService == null) {
            return;
        }
        try {
            String beforeJson = before == null ? null : objectMapper.writeValueAsString(snapshot(before));
            String afterJson = objectMapper.writeValueAsString(snapshot(after));
            historyService.record(companyId, AffairHistoryConstants.BUSINESS_INSPECTION, recordId, changeType,
                    beforeJson, afterJson, reason, operator.getOperatorId());
        } catch (Exception ex) {
            log.warn("巡检记录业务历史记录失败，不阻断主流程: companyId={}, recordId={}, changeType={}",
                    companyId, recordId, changeType, ex);
        }
    }

    private Map<String, Object> snapshot(InspectionRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("inspectionNo", record.getInspectionNo());
        map.put("planId", ValueFormats.id(record.getPlanId()));
        map.put("inspectionType", record.getInspectionType());
        map.put("inspectionResult", record.getInspectionResult());
        map.put("problemCount", record.getProblemCount());
        map.put("recordStatus", record.getRecordStatus());
        map.put("inspectorId", ValueFormats.id(record.getInspectorId()));
        map.put("confirmedBy", ValueFormats.id(record.getConfirmedBy()));
        map.put("summary", record.getSummary());
        return map;
    }

    private InspectionRecordVO toVO(InspectionRecord record) {
        InspectionRecordVO vo = new InspectionRecordVO();
        fillVO(vo, record);
        return vo;
    }

    private void fillVO(InspectionRecordVO vo, InspectionRecord record) {
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setInspectionNo(record.getInspectionNo());
        vo.setPlanId(ValueFormats.id(record.getPlanId()));
        vo.setInspectionType(record.getInspectionType());
        vo.setLocationId(ValueFormats.id(record.getLocationId()));
        vo.setLocationSnapshot(record.getLocationSnapshot());
        vo.setInspectorId(ValueFormats.id(record.getInspectorId()));
        vo.setInspectorName(record.getInspectorName());
        vo.setInspectionAt(ValueFormats.dateTime(record.getInspectionAt()));
        vo.setInspectionResult(record.getInspectionResult());
        vo.setProblemCount(record.getProblemCount());
        vo.setRecordStatus(record.getRecordStatus());
        vo.setSummary(record.getSummary());
        vo.setConfirmedBy(ValueFormats.id(record.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(record.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
    }

    private InspectionResultVO toResultVO(AffairInspectionResult result) {
        InspectionResultVO vo = new InspectionResultVO();
        vo.setId(ValueFormats.id(result.getId()));
        vo.setInspectionRecordId(ValueFormats.id(result.getInspectionRecordId()));
        vo.setInspectionItemId(ValueFormats.id(result.getInspectionItemId()));
        vo.setItemNameSnapshot(result.getItemNameSnapshot());
        vo.setResultValue(result.getResultValue());
        vo.setResultStatus(result.getResultStatus());
        vo.setProblemDescription(result.getProblemDescription());
        vo.setRectificationRequired(result.getRectificationRequired());
        vo.setFileRelationId(ValueFormats.id(result.getFileRelationId()));
        vo.setCreatedAt(ValueFormats.dateTime(result.getCreatedAt()));
        return vo;
    }

    private static String normalizeInspectionType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("巡检类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.INSPECTION_TYPES.contains(normalized)) {
            throw new ServiceException("巡检类型不正确，仅支持 OFFICE_ENVIRONMENT/CLEANLINESS/SAFETY/PUBLIC_AREA/OTHER");
        }
        return normalized;
    }

    private static String normalizeResultStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("检查结果状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.RESULT_STATUSES.contains(normalized)) {
            throw new ServiceException("检查结果状态不正确，仅支持 PASS/FAIL/NOT_APPLICABLE");
        }
        return normalized;
    }

    private static int normalizeFlag(Integer value, String fieldName, int defaultValue) {
        int flag = value == null ? defaultValue : value;
        if (flag != 0 && flag != 1) {
            throw new ServiceException(fieldName + "只能为 0 或 1");
        }
        return flag;
    }

    private static String actionReason(InspectionRecordActionRequest request) {
        if (request == null) {
            return null;
        }
        if (StringUtils.hasText(request.getReason())) {
            return request.getReason();
        }
        if (StringUtils.hasText(request.getComment())) {
            return request.getComment();
        }
        return request.getRemark();
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
