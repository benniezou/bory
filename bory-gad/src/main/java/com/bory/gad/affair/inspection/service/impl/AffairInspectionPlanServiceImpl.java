package com.bory.gad.affair.inspection.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.dto.InspectionItemInput;
import com.bory.gad.affair.inspection.dto.InspectionItemsReplaceRequest;
import com.bory.gad.affair.inspection.dto.InspectionPlanQuery;
import com.bory.gad.affair.inspection.dto.InspectionPlanUpsertRequest;
import com.bory.gad.affair.inspection.mapper.AffairInspectionPlanMapper;
import com.bory.gad.affair.inspection.service.IInspectionPlanService;
import com.bory.gad.affair.inspection.vo.InspectionItemVO;
import com.bory.gad.affair.inspection.vo.InspectionPlanVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 行政巡检计划与巡检项目编排（gad_admin_inspection_plan / gad_admin_inspection_item）。
 *
 * <p>新建默认 DRAFT、频次默认 AD_HOC；DRAFT → ACTIVE ⇄ SUSPENDED，ACTIVE/SUSPENDED → CLOSED；
 * 仅 DRAFT/ACTIVE/SUSPENDED 可修改计划与整单替换巡检项目；计划编码同公司唯一、项目编码同计划唯一。
 */
@Service
public class AffairInspectionPlanServiceImpl implements IInspectionPlanService {

    private static final String BIZ = InspectionTxService.BIZ_PLAN;

    private final InspectionTxService txService;

    private final AffairInspectionPlanMapper planMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public AffairInspectionPlanServiceImpl(InspectionTxService txService, AffairInspectionPlanMapper planMapper,
                                     IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.planMapper = planMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<InspectionPlanVO> page(InspectionPlanQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<AffairInspectionPlan> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<AffairInspectionPlan>lambdaQuery()
                .eq(AffairInspectionPlan::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getInspectionType()), AffairInspectionPlan::getInspectionType,
                        upperOrNull(query.getInspectionType()))
                .eq(StringUtils.hasText(query.getPlanStatus()), AffairInspectionPlan::getPlanStatus,
                        upperOrNull(query.getPlanStatus()))
                .eq(StringUtils.hasText(query.getFrequencyType()), AffairInspectionPlan::getFrequencyType,
                        upperOrNull(query.getFrequencyType()))
                .orderByDesc(AffairInspectionPlan::getCreatedAt)
                .orderByDesc(AffairInspectionPlan::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(AffairInspectionPlan::getPlanCode, kw).or().like(AffairInspectionPlan::getPlanName, kw));
        }
        IPage<AffairInspectionPlan> source = planMapper.selectPage(page, wrapper);
        Page<InspectionPlanVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public InspectionPlanVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requirePlan(company, id));
    }

    @Override
    public String create(InspectionPlanUpsertRequest request, String rawKey) {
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
        AffairInspectionPlan plan = new AffairInspectionPlan();
        plan.setCompanyId(companyId);
        applyPlanFields(plan, request);
        assertPlanCodeUnique(companyId, plan.getPlanCode(), null);
        plan.setPlanStatus(InspectionConstants.PLAN_STATUS_DRAFT);
        plan.setCreatedBy(operator.getOperatorId());
        return String.valueOf(txService.createPlan(plan, operator, key, fingerprint));
    }

    @Override
    public void update(Long companyIdRaw, Long id, InspectionPlanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw != null ? companyIdRaw : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long planId = ValueFormats.requireId(id, "巡检计划ID");
        String fingerprint = upsertFingerprint(InspectionConstants.ACTION_UPDATE, companyId, planId, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        AffairInspectionPlan current = requirePlan(companyId, planId);
        if (!InspectionConstants.PLAN_EDITABLE_STATUSES.contains(current.getPlanStatus())) {
            throw new ServiceException("已关闭的巡检计划不可修改，当前状态：" + current.getPlanStatus());
        }
        AffairInspectionPlan patch = new AffairInspectionPlan();
        patch.setId(current.getId());
        applyPlanFields(patch, request);
        assertPlanCodeUnique(companyId, patch.getPlanCode(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updatePlan(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyIdRaw, Long id, String targetStatus, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long planId = ValueFormats.requireId(id, "巡检计划ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeTargetStatus(targetStatus);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_STATUS,
                str(companyId), str(planId), target));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        AffairInspectionPlan current = requirePlan(companyId, planId);
        String fromStatus = current.getPlanStatus();
        if (!allowedTargets(fromStatus).contains(target)) {
            throw new ServiceException("巡检计划状态不能从 " + fromStatus + " 变更为 " + target);
        }
        txService.transitionPlan(companyId, planId, fromStatus, target, InspectionConstants.ACTION_STATUS,
                null, operator, key, fingerprint);
    }

    @Override
    public List<InspectionItemVO> items(Long companyId, Long planId) {
        Long company = requireCompany(companyId);
        Long id = ValueFormats.requireId(planId, "巡检计划ID");
        requirePlan(company, id);
        return mapItems(txService.listItems(id));
    }

    @Override
    public List<InspectionItemVO> replaceItems(Long companyIdRaw, Long planId, InspectionItemsReplaceRequest request,
                                               String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw != null ? companyIdRaw : request.getCompanyId());
        Long id = ValueFormats.requireId(planId, "巡检计划ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        List<AffairInspectionItem> items = buildItems(request);
        String fingerprint = itemsFingerprint(companyId, id, items);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return mapItems(txService.listItems(id));
        }
        AffairInspectionPlan plan = requirePlan(companyId, id);
        if (!InspectionConstants.PLAN_EDITABLE_STATUSES.contains(plan.getPlanStatus())) {
            throw new ServiceException("已关闭的巡检计划不可维护巡检项目，当前状态：" + plan.getPlanStatus());
        }
        txService.replaceItems(companyId, plan, items, operator, key, fingerprint);
        return mapItems(txService.listItems(id));
    }

    private List<AffairInspectionItem> buildItems(InspectionItemsReplaceRequest request) {
        List<InspectionItemInput> inputs = request.getItems() == null ? new ArrayList<>() : request.getItems();
        Set<String> seenCodes = new HashSet<>();
        List<AffairInspectionItem> items = new ArrayList<>();
        int index = 0;
        for (InspectionItemInput input : inputs) {
            index++;
            if (input == null) {
                throw new ServiceException("巡检项目内容不能为空");
            }
            String code = ValueFormats.requireText(input.getItemCode(), "检查项目编码", 64);
            if (!seenCodes.add(code)) {
                throw new ServiceException("检查项目编码重复：" + code);
            }
            AffairInspectionItem item = new AffairInspectionItem();
            item.setItemCode(code);
            item.setItemName(ValueFormats.requireText(input.getItemName(), "检查项目名称", 128));
            item.setItemDescription(ValueFormats.trimToNull(input.getItemDescription(), 1000, "检查要求"));
            item.setResultType(normalizeResultType(input.getResultType()));
            item.setRequiredFlag(normalizeFlag(input.getRequiredFlag(), "是否必检", 1));
            item.setFailureSeverity(normalizeSeverity(input.getFailureSeverity()));
            item.setSortOrder(input.getSortOrder() == null ? index : input.getSortOrder());
            item.setStatus(InspectionConstants.ITEM_STATUS_ACTIVE);
            items.add(item);
        }
        return items;
    }

    private void applyPlanFields(AffairInspectionPlan target, InspectionPlanUpsertRequest request) {
        target.setPlanCode(ValueFormats.requireText(request.getPlanCode(), "巡检计划编码", 64));
        target.setPlanName(ValueFormats.requireText(request.getPlanName(), "巡检计划名称", 128));
        target.setInspectionType(normalizeInspectionType(request.getInspectionType()));
        target.setFrequencyType(normalizeFrequencyType(request.getFrequencyType()));
        target.setSiteId(request.getSiteId());
        target.setLocationId(request.getLocationId());
        target.setResponsibleDepartmentId(request.getResponsibleDepartmentId());
        target.setResponsibleEmployeeId(request.getResponsibleEmployeeId());
        LocalDate from = request.getEffectiveFrom();
        LocalDate to = request.getEffectiveTo();
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("生效日期不能晚于失效日期");
        }
        target.setEffectiveFrom(from);
        target.setEffectiveTo(to);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private void assertPlanCodeUnique(Long companyId, String planCode, Long excludeId) {
        var wrapper = Wrappers.<AffairInspectionPlan>lambdaQuery()
                .eq(AffairInspectionPlan::getCompanyId, companyId)
                .eq(AffairInspectionPlan::getPlanCode, planCode);
        if (excludeId != null) {
            wrapper.ne(AffairInspectionPlan::getId, excludeId);
        }
        Long count = planMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("巡检计划编码已存在");
        }
    }

    private AffairInspectionPlan requirePlan(Long companyId, Long id) {
        Long planId = ValueFormats.requireId(id, "巡检计划ID");
        AffairInspectionPlan plan = txService.selectPlanInCompany(companyId, planId);
        if (plan == null) {
            throw new ServiceException("巡检计划不存在或无权访问");
        }
        return plan;
    }

    private static List<String> allowedTargets(String status) {
        if (InspectionConstants.PLAN_STATUS_DRAFT.equals(status)) {
            return Arrays.asList(InspectionConstants.PLAN_STATUS_ACTIVE);
        }
        if (InspectionConstants.PLAN_STATUS_ACTIVE.equals(status)) {
            return Arrays.asList(InspectionConstants.PLAN_STATUS_SUSPENDED, InspectionConstants.PLAN_STATUS_CLOSED);
        }
        if (InspectionConstants.PLAN_STATUS_SUSPENDED.equals(status)) {
            return Arrays.asList(InspectionConstants.PLAN_STATUS_ACTIVE, InspectionConstants.PLAN_STATUS_CLOSED);
        }
        return new ArrayList<>();
    }

    private String upsertFingerprint(String action, Long companyId, Long id, InspectionPlanUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                trim(request.getPlanCode()), trim(request.getPlanName()), trim(request.getInspectionType()),
                trim(request.getFrequencyType()), str(request.getSiteId()), str(request.getLocationId()),
                str(request.getResponsibleDepartmentId()), str(request.getResponsibleEmployeeId()),
                str(request.getEffectiveFrom()), str(request.getEffectiveTo()), trim(request.getRemark())));
    }

    private String itemsFingerprint(Long companyId, Long planId, List<AffairInspectionItem> items) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(InspectionConstants.ACTION_ITEM_REPLACE);
        parts.add(str(companyId));
        parts.add(str(planId));
        parts.add(String.valueOf(items.size()));
        for (AffairInspectionItem item : items) {
            parts.add(str(item.getItemCode()));
            parts.add(str(item.getItemName()));
            parts.add(str(item.getItemDescription()));
            parts.add(str(item.getResultType()));
            parts.add(str(item.getRequiredFlag()));
            parts.add(str(item.getFailureSeverity()));
            parts.add(str(item.getSortOrder()));
        }
        return RequestFingerprint.of(parts);
    }

    private List<InspectionItemVO> mapItems(List<AffairInspectionItem> items) {
        if (items == null) {
            return new ArrayList<>();
        }
        return items.stream().map(this::toItemVO).collect(Collectors.toList());
    }

    private InspectionPlanVO toVO(AffairInspectionPlan plan) {
        InspectionPlanVO vo = new InspectionPlanVO();
        vo.setId(ValueFormats.id(plan.getId()));
        vo.setCompanyId(ValueFormats.id(plan.getCompanyId()));
        vo.setSiteId(ValueFormats.id(plan.getSiteId()));
        vo.setPlanCode(plan.getPlanCode());
        vo.setPlanName(plan.getPlanName());
        vo.setInspectionType(plan.getInspectionType());
        vo.setLocationId(ValueFormats.id(plan.getLocationId()));
        vo.setFrequencyType(plan.getFrequencyType());
        vo.setResponsibleDepartmentId(ValueFormats.id(plan.getResponsibleDepartmentId()));
        vo.setResponsibleEmployeeId(ValueFormats.id(plan.getResponsibleEmployeeId()));
        vo.setEffectiveFrom(plan.getEffectiveFrom() == null ? null : plan.getEffectiveFrom().toString());
        vo.setEffectiveTo(plan.getEffectiveTo() == null ? null : plan.getEffectiveTo().toString());
        vo.setPlanStatus(plan.getPlanStatus());
        vo.setRemark(plan.getRemark());
        vo.setCreatedBy(ValueFormats.id(plan.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(plan.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(plan.getUpdatedAt()));
        return vo;
    }

    private InspectionItemVO toItemVO(AffairInspectionItem item) {
        InspectionItemVO vo = new InspectionItemVO();
        vo.setId(ValueFormats.id(item.getId()));
        vo.setPlanId(ValueFormats.id(item.getPlanId()));
        vo.setItemCode(item.getItemCode());
        vo.setItemName(item.getItemName());
        vo.setItemDescription(item.getItemDescription());
        vo.setResultType(item.getResultType());
        vo.setRequiredFlag(item.getRequiredFlag());
        vo.setFailureSeverity(item.getFailureSeverity());
        vo.setSortOrder(item.getSortOrder());
        vo.setStatus(item.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(item.getCreatedAt()));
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

    private static String normalizeFrequencyType(String value) {
        if (!StringUtils.hasText(value)) {
            return InspectionConstants.FREQUENCY_AD_HOC;
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.FREQUENCY_TYPES.contains(normalized)) {
            throw new ServiceException("巡检频次不正确，仅支持 DAILY/WEEKLY/MONTHLY/QUARTERLY/AD_HOC");
        }
        return normalized;
    }

    private static String normalizeTargetStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("目标状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.PLAN_STATUSES.contains(normalized)) {
            throw new ServiceException("目标巡检计划状态不正确，仅支持 DRAFT/ACTIVE/SUSPENDED/CLOSED");
        }
        return normalized;
    }

    private static String normalizeResultType(String value) {
        if (!StringUtils.hasText(value)) {
            return InspectionConstants.RESULT_TYPE_PASS_FAIL;
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.ITEM_RESULT_TYPES.contains(normalized)) {
            throw new ServiceException("检查结果类型不正确，仅支持 PASS_FAIL/YES_NO/NUMBER/TEXT");
        }
        return normalized;
    }

    private static String normalizeSeverity(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!InspectionConstants.FAILURE_SEVERITIES.contains(normalized)) {
            throw new ServiceException("问题严重程度不正确，仅支持 LOW/NORMAL/HIGH/CRITICAL");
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
