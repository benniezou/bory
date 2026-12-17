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
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemStatusRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.service.IDormInspectionItemService;
import com.bory.gad.dorm.inspection.vo.DormInspectionItemVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍检查项目编排：检查项目表无 company_id，公司归属经检查计划校验；
 * 同一计划内项目编码唯一；仅未关闭(非 CLOSED)的检查计划允许新增/修改/删除/启停项目；
 * 已被检查结果明细引用的项目不允许物理删除。
 */
@Service
public class DormInspectionItemServiceImpl implements IDormInspectionItemService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION_ITEM;

    private final DormInspectionItemTxService txService;

    private final DormInspectionItemMapper itemMapper;

    private final DormInspectionPlanMapper planMapper;

    private final DormInspectionResultMapper resultMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormInspectionItemServiceImpl(DormInspectionItemTxService txService,
                                         DormInspectionItemMapper itemMapper,
                                         DormInspectionPlanMapper planMapper,
                                         DormInspectionResultMapper resultMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.itemMapper = itemMapper;
        this.planMapper = planMapper;
        this.resultMapper = resultMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormInspectionItemVO> page(DormInspectionItemQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormInspectionSupport.requireCompany(query.getCompanyId());
        Long planId = ValueFormats.requireId(query.getPlanId(), "检查计划ID");
        requirePlan(companyId, planId);
        long pageNum = DormInspectionSupport.pageNum(query.getPageNum());
        long pageSize = DormInspectionSupport.pageSize(query.getPageSize());
        Page<DormInspectionItem> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormInspectionItem>lambdaQuery()
                .eq(DormInspectionItem::getPlanId, planId)
                .eq(StringUtils.hasText(query.getItemCategory()), DormInspectionItem::getItemCategory,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getItemCategory(),
                                DormInspectionConstants.ITEM_CATEGORIES, "项目分类"))
                .eq(StringUtils.hasText(query.getStatus()), DormInspectionItem::getStatus,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormInspectionConstants.ACTIVE_INACTIVE_STATUSES, "项目状态"))
                .orderByAsc(DormInspectionItem::getSortOrder)
                .orderByAsc(DormInspectionItem::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormInspectionItem::getItemCode, keyword)
                    .or().like(DormInspectionItem::getItemName, keyword));
        }
        IPage<DormInspectionItem> source = itemMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormInspectionItemVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormInspectionItem> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormInspectionItemVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        Long itemId = ValueFormats.requireId(id, "检查项目ID");
        DormInspectionItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        DormInspectionPlan plan = planMapper.selectById(item.getPlanId());
        if (plan == null || !resolvedCompanyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        return toVO(item);
    }

    @Override
    public String create(DormInspectionItemRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long planId = ValueFormats.requireId(request.getPlanId(), "检查计划ID");
        Fields fields = normalizeFields(request);
        String status = DormInspectionSupport.normalizeOptionalOrNull(request.getStatus(),
                DormInspectionConstants.ACTIVE_INACTIVE_STATUSES, "项目状态");
        if (status == null) {
            status = DormInspectionConstants.ACTIVE_STATUS_ACTIVE;
        }
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_ITEM_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_ADD, companyId, planId, null, fields,
                status, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormInspectionPlan plan = requirePlan(companyId, planId);
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许维护检查项目");
        }
        assertItemCodeUnique(planId, fields.itemCode, null);

        DormInspectionItem item = new DormInspectionItem();
        applyFields(item, fields);
        item.setStatus(status);
        Long id = txService.create(plan, item, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormInspectionItemRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long itemId = ValueFormats.requireId(id, "检查项目ID");
        Fields fields = normalizeFields(request);
        String status = DormInspectionSupport.normalizeOptionalOrNull(request.getStatus(),
                DormInspectionConstants.ACTIVE_INACTIVE_STATUSES, "项目状态");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_ITEM_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        DormInspectionItem current = itemMapper.selectById(itemId);
        Long planId = current == null ? request.getPlanId() : current.getPlanId();
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_UPDATE, companyId,
                planId, itemId, fields, status, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (current == null) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        DormInspectionPlan plan = planMapper.selectById(current.getPlanId());
        if (plan == null || !companyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        if (request.getPlanId() != null && !request.getPlanId().equals(current.getPlanId())) {
            throw new ServiceException("检查项目所属检查计划不允许修改");
        }
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许维护检查项目");
        }
        if (status != null && !status.equals(current.getStatus())) {
            throw new ServiceException("检查项目状态请通过状态变更接口维护");
        }
        assertItemCodeUnique(current.getPlanId(), fields.itemCode, current.getId());

        DormInspectionItem patch = DormInspectionSupport.copyItem(current);
        applyFields(patch, fields);
        txService.update(plan, current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long itemId = ValueFormats.requireId(id, "检查项目ID");
        String reason = DormInspectionConstants.DEFAULT_ITEM_DELETE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_DELETE,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(itemId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspectionItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        DormInspectionPlan plan = planMapper.selectById(item.getPlanId());
        if (plan == null || !resolvedCompanyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许维护检查项目");
        }
        Long refCount = resultMapper.selectCount(Wrappers.<DormInspectionResult>lambdaQuery()
                .eq(DormInspectionResult::getInspectionItemId, itemId));
        if (refCount != null && refCount > 0L) {
            throw new ServiceException("检查项目已被检查结果引用，不允许删除");
        }
        txService.delete(plan, item, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormInspectionItemStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long itemId = ValueFormats.requireId(id, "检查项目ID");
        String targetStatus = DormInspectionSupport.normalizeRequired(
                DormInspectionSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormInspectionConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_ITEM_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_STATUS,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(itemId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspectionItem current = itemMapper.selectById(itemId);
        if (current == null) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        DormInspectionPlan plan = planMapper.selectById(current.getPlanId());
        if (plan == null || !resolvedCompanyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查项目不存在或无权访问");
        }
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许维护检查项目");
        }
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("检查项目已处于该状态，不允许重复变更");
        }
        DormInspectionItem patch = DormInspectionSupport.copyItem(current);
        patch.setStatus(targetStatus);
        txService.changeStatus(plan, current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormInspectionPlan requirePlan(Long companyId, Long planId) {
        DormInspectionPlan plan = planMapper.selectById(planId);
        if (plan == null || !companyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查计划不存在或无权访问");
        }
        return plan;
    }

    private void assertItemCodeUnique(Long planId, String itemCode, Long excludeId) {
        Long count = itemMapper.selectCount(Wrappers.<DormInspectionItem>lambdaQuery()
                .eq(DormInspectionItem::getPlanId, planId)
                .eq(DormInspectionItem::getItemCode, itemCode)
                .ne(excludeId != null, DormInspectionItem::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("检查项目编码已存在");
        }
    }

    private static Fields normalizeFields(DormInspectionItemRequest request) {
        Fields fields = new Fields();
        fields.itemCode = ValueFormats.requireText(request.getItemCode(), "项目编码",
                DormInspectionConstants.ITEM_CODE_MAX_LEN);
        fields.itemName = ValueFormats.requireText(request.getItemName(), "项目名称",
                DormInspectionConstants.ITEM_NAME_MAX_LEN);
        fields.itemCategory = DormInspectionSupport.normalizeRequired(request.getItemCategory(),
                DormInspectionConstants.ITEM_CATEGORIES, "项目分类");
        fields.checkDescription = ValueFormats.trimToNull(request.getCheckDescription(),
                DormInspectionConstants.CHECK_DESC_MAX_LEN, "检查说明");
        fields.scoringEnabled = DormInspectionSupport.flag(request.getScoringEnabled(),
                DormInspectionConstants.FLAG_NO, "评分开关");
        BigDecimal maxScore = request.getMaxScore();
        if (fields.scoringEnabled == DormInspectionConstants.FLAG_YES) {
            if (maxScore == null) {
                throw new ServiceException("启用评分时必须设置最高分");
            }
            if (maxScore.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("最高分必须大于0");
            }
        } else if (maxScore != null && maxScore.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("最高分必须大于0");
        }
        fields.maxScore = maxScore;
        fields.requiredFlag = DormInspectionSupport.flag(request.getRequiredFlag(),
                DormInspectionConstants.FLAG_NO, "必检标记");
        fields.sortOrder = DormInspectionSupport.integerNotNegative(request.getSortOrder(), 0, "排序号");
        return fields;
    }

    private static void applyFields(DormInspectionItem item, Fields fields) {
        item.setItemCode(fields.itemCode);
        item.setItemName(fields.itemName);
        item.setItemCategory(fields.itemCategory);
        item.setCheckDescription(fields.checkDescription);
        item.setScoringEnabled(fields.scoringEnabled);
        item.setMaxScore(fields.maxScore);
        item.setRequiredFlag(fields.requiredFlag);
        item.setSortOrder(fields.sortOrder);
    }

    private static String fingerprint(String action, Long companyId, Long planId, Long itemId, Fields fields,
                                      String status, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormInspectionSupport.str(companyId),
                DormInspectionSupport.str(planId), DormInspectionSupport.str(itemId), fields.itemCode,
                fields.itemName, fields.itemCategory, fields.checkDescription,
                DormInspectionSupport.str(fields.scoringEnabled),
                DormInspectionSupport.decimal(fields.maxScore),
                DormInspectionSupport.str(fields.requiredFlag),
                DormInspectionSupport.str(fields.sortOrder), status, reason));
    }

    private DormInspectionItemVO toVO(DormInspectionItem item) {
        DormInspectionItemVO vo = new DormInspectionItemVO();
        vo.setId(ValueFormats.id(item.getId()));
        vo.setPlanId(ValueFormats.id(item.getPlanId()));
        vo.setItemCode(item.getItemCode());
        vo.setItemName(item.getItemName());
        vo.setItemCategory(item.getItemCategory());
        vo.setCheckDescription(item.getCheckDescription());
        vo.setScoringEnabled(item.getScoringEnabled());
        vo.setMaxScore(DormInspectionSupport.decimal(item.getMaxScore()));
        vo.setRequiredFlag(item.getRequiredFlag());
        vo.setSortOrder(item.getSortOrder());
        vo.setStatus(item.getStatus());
        vo.setCreatedAt(DormInspectionSupport.dateTime(item.getCreatedAt()));
        vo.setUpdatedAt(DormInspectionSupport.dateTime(item.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String itemCode;
        private String itemName;
        private String itemCategory;
        private String checkDescription;
        private Integer scoringEnabled;
        private BigDecimal maxScore;
        private Integer requiredFlag;
        private Integer sortOrder;
    }
}
