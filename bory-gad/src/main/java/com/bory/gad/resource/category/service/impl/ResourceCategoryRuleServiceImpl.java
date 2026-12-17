package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.category.constants.ResourceRuleConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryRule;
import com.bory.gad.resource.category.domain.ResourceCategoryRuleHistory;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleHistoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleMapper;
import com.bory.gad.resource.category.service.IResourceCategoryRuleService;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleHistoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 分类业务规则编排（gad_resource_category_rule / rule_history）。
 *
 * <p>规则配置为版本化 JSON：新建/修改/启停均推进版本号并写入变更历史；
 * 启用中的规则不可直接修改，需先停用；启用时记录审核通过信息；历史只追加不覆盖。
 */
@Service
public class ResourceCategoryRuleServiceImpl implements IResourceCategoryRuleService {

    private static final String BIZ = ResourceCategoryRuleTxService.BIZ;

    private final ResourceCategoryRuleTxService txService;

    private final ResourceCategoryRuleMapper ruleMapper;

    private final ResourceCategoryRuleHistoryMapper historyMapper;

    private final ResourceCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceCategoryRuleServiceImpl(ResourceCategoryRuleTxService txService,
                                           ResourceCategoryRuleMapper ruleMapper,
                                           ResourceCategoryRuleHistoryMapper historyMapper,
                                           ResourceCategoryMapper categoryMapper,
                                           IdempotencyGuard idempotencyGuard,
                                           CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.ruleMapper = ruleMapper;
        this.historyMapper = historyMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ResourceCategoryRuleVO> page(ResourceCategoryRuleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceCategoryRule> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceCategoryRule>lambdaQuery()
                .eq(query.getCategoryId() != null, ResourceCategoryRule::getCategoryId,
                        query.getCategoryId())
                .eq(StringUtils.hasText(query.getRuleType()), ResourceCategoryRule::getRuleType,
                        ResourceSupport.upperOrNull(query.getRuleType()))
                .eq(StringUtils.hasText(query.getScopeType()), ResourceCategoryRule::getScopeType,
                        ResourceSupport.upperOrNull(query.getScopeType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceCategoryRule::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .eq(query.getCompanyId() != null, ResourceCategoryRule::getCompanyId,
                        query.getCompanyId())
                .orderByDesc(ResourceCategoryRule::getCreatedAt)
                .orderByDesc(ResourceCategoryRule::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceCategoryRule::getRuleCode, kw)
                    .or().like(ResourceCategoryRule::getRuleName, kw));
        }
        IPage<ResourceCategoryRule> source = ruleMapper.selectPage(page, wrapper);
        Page<ResourceCategoryRuleVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceCategoryRuleVO detail(Long id) {
        return toVO(requireRule(id));
    }

    @Override
    public List<ResourceCategoryRuleHistoryVO> history(Long id) {
        ResourceCategoryRule rule = requireRule(id);
        List<ResourceCategoryRuleHistory> rows = historyMapper.selectList(
                Wrappers.<ResourceCategoryRuleHistory>lambdaQuery()
                        .eq(ResourceCategoryRuleHistory::getRuleId, rule.getId())
                        .orderByDesc(ResourceCategoryRuleHistory::getOperatedAt)
                        .orderByDesc(ResourceCategoryRuleHistory::getVersionNo));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toHistoryVO).collect(Collectors.toList());
    }

    @Override
    public String create(ResourceCategoryRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(request.getCategoryId(), "资源分类ID");
        String ruleType = ResourceSupport.normalizeStatus(request.getRuleType(),
                ResourceRuleConstants.RULE_TYPES, "规则类型");
        String ruleCode = ValueFormats.requireText(request.getRuleCode(), "规则编码",
                ResourceRuleConstants.CODE_MAX_LEN);
        String ruleName = ValueFormats.requireText(request.getRuleName(), "规则名称",
                ResourceRuleConstants.NAME_MAX_LEN);
        String scopeType = normalizeRuleScopeType(request.getScopeType());
        String priorityLevel = ResourceSupport.normalizePriorityLevel(request.getPriorityLevel());
        String ruleConfig = ResourceSupport.requireJson(request.getRuleConfig(), "规则配置");
        ResourceSupport.validateEffectiveRange(request.getEffectiveFrom(), request.getEffectiveTo());
        String impactSnapshot = ResourceSupport.normalizeJsonOrNull(request.getImpactSnapshot(), "影响范围分析");
        String changeReason = ValueFormats.trimToNull(request.getChangeReason(),
                ResourceRuleConstants.REASON_MAX_LEN, "变更原因");
        if (changeReason == null) {
            changeReason = ResourceRuleConstants.DEFAULT_CREATE_REASON;
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceRuleConstants.ACTION_CREATE,
                ResourceSupport.str(categoryId), ruleType, ruleCode, ruleName, scopeType,
                ResourceSupport.str(request.getCompanyId()), priorityLevel, ruleConfig,
                ResourceSupport.str(request.getEffectiveFrom()), ResourceSupport.str(request.getEffectiveTo()),
                changeReason, ResourceSupport.str(impactSnapshot)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ResourceCategory category = requireCategory(categoryId);
        Long companyId = resolveRuleCompany(operator, scopeType, request.getCompanyId(), category);
        requireRuleCodeUnique(categoryId, ruleCode, null);
        ResourceCategoryRule rule = new ResourceCategoryRule();
        rule.setCategoryId(categoryId);
        rule.setRuleType(ruleType);
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setScopeType(scopeType);
        rule.setCompanyId(companyId);
        rule.setPriorityLevel(priorityLevel);
        rule.setRuleConfig(ruleConfig);
        rule.setVersionNo(1);
        rule.setEffectiveFrom(request.getEffectiveFrom());
        rule.setEffectiveTo(request.getEffectiveTo());
        rule.setStatus(ResourceRuleConstants.STATUS_DRAFT);
        rule.setCreatedBy(operator.getOperatorId());
        rule.setUpdatedBy(operator.getOperatorId());
        ResourceCategoryRuleHistory history = buildHistory(categoryId, 1, null, ruleConfig,
                impactSnapshot, changeReason, null, null, null);
        return String.valueOf(txService.create(rule, history, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceCategoryRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long ruleId = ValueFormats.requireId(request.getId(), "规则ID");
        String ruleType = ResourceSupport.normalizeStatus(request.getRuleType(),
                ResourceRuleConstants.RULE_TYPES, "规则类型");
        String ruleCode = ValueFormats.requireText(request.getRuleCode(), "规则编码",
                ResourceRuleConstants.CODE_MAX_LEN);
        String ruleName = ValueFormats.requireText(request.getRuleName(), "规则名称",
                ResourceRuleConstants.NAME_MAX_LEN);
        String scopeType = normalizeRuleScopeType(request.getScopeType());
        String priorityLevel = ResourceSupport.normalizePriorityLevel(request.getPriorityLevel());
        String ruleConfig = ResourceSupport.requireJson(request.getRuleConfig(), "规则配置");
        ResourceSupport.validateEffectiveRange(request.getEffectiveFrom(), request.getEffectiveTo());
        String impactSnapshot = ResourceSupport.normalizeJsonOrNull(request.getImpactSnapshot(), "影响范围分析");
        String changeReason = ValueFormats.requireText(request.getChangeReason(), "变更原因",
                ResourceRuleConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceRuleConstants.ACTION_UPDATE,
                ResourceSupport.str(ruleId), ResourceSupport.str(request.getCategoryId()), ruleType,
                ruleCode, ruleName, scopeType, ResourceSupport.str(request.getCompanyId()), priorityLevel,
                ruleConfig, ResourceSupport.str(request.getEffectiveFrom()),
                ResourceSupport.str(request.getEffectiveTo()), changeReason,
                ResourceSupport.str(impactSnapshot)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryRule current = requireRule(ruleId);
        if (request.getCategoryId() != null && !request.getCategoryId().equals(current.getCategoryId())) {
            throw new ServiceException("规则所属分类不允许修改");
        }
        ResourceCategory category = requireCategory(current.getCategoryId());
        if (current.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        Long companyId = resolveRuleCompany(operator, scopeType, request.getCompanyId(), category);
        if (ResourceRuleConstants.STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("启用规则不可直接修改，请停用后修改");
        }
        requireRuleCodeUnique(current.getCategoryId(), ruleCode, current.getId());
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        ResourceCategoryRule patch = new ResourceCategoryRule();
        patch.setId(current.getId());
        patch.setCategoryId(current.getCategoryId());
        patch.setRuleType(ruleType);
        patch.setRuleCode(ruleCode);
        patch.setRuleName(ruleName);
        patch.setScopeType(scopeType);
        patch.setCompanyId(companyId);
        patch.setPriorityLevel(priorityLevel);
        patch.setRuleConfig(ruleConfig);
        patch.setVersionNo(newVersion);
        patch.setEffectiveFrom(request.getEffectiveFrom());
        patch.setEffectiveTo(request.getEffectiveTo());
        patch.setStatus(current.getStatus());
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceCategoryRuleHistory history = buildHistory(current.getCategoryId(), newVersion,
                current.getRuleConfig(), ruleConfig, impactSnapshot, changeReason, null, null, null);
        txService.update(current, patch, history, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long ruleId = ValueFormats.requireId(id, "规则ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceRuleConstants.RULE_STATUSES, "规则目标状态");
        String changeReason = ValueFormats.requireText(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "变更原因", ResourceRuleConstants.REASON_MAX_LEN);
        String impactSnapshot = ResourceSupport.normalizeJsonOrNull(request.getImpactSnapshot(), "影响范围分析");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(ruleId), target, changeReason, ResourceSupport.str(impactSnapshot)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategoryRule current = requireRule(ruleId);
        if (current.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        ResourceCategory category = requireCategory(current.getCategoryId());
        if (category.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), category.getCompanyId());
        }
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("规则状态不能从 " + from + " 变更为 " + target);
        }
        String actionCode;
        if (ResourceRuleConstants.STATUS_DRAFT.equals(from)
                && ResourceRuleConstants.STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceRuleConstants.ACTION_ACTIVATE;
        } else if (ResourceRuleConstants.STATUS_ACTIVE.equals(from)
                && ResourceRuleConstants.STATUS_DISABLED.equals(target)) {
            actionCode = ResourceRuleConstants.ACTION_DISABLE;
        } else if (ResourceRuleConstants.STATUS_DISABLED.equals(from)
                && ResourceRuleConstants.STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceRuleConstants.ACTION_REACTIVATE;
        } else {
            throw new ServiceException("规则状态不允许从 " + from + " 变更为 " + target);
        }
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        ResourceCategoryRule patch = new ResourceCategoryRule();
        patch.setId(current.getId());
        patch.setStatus(target);
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        boolean approved = ResourceRuleConstants.STATUS_ACTIVE.equals(target);
        LocalDateTime now = LocalDateTime.now();
        ResourceCategoryRuleHistory history = buildHistory(current.getCategoryId(), newVersion,
                current.getRuleConfig(), current.getRuleConfig(), impactSnapshot, changeReason,
                approved ? operator.getOperatorId() : null,
                approved ? now : null,
                approved ? ResourceRuleConstants.REVIEW_APPROVED : null);
        txService.transition(current, patch, history, actionCode, operator, key, fingerprint);
    }

    private ResourceCategoryRule requireRule(Long id) {
        Long ruleId = ValueFormats.requireId(id, "规则ID");
        ResourceCategoryRule rule = ruleMapper.selectById(ruleId);
        if (rule == null) {
            throw new ServiceException("分类业务规则不存在或无权访问");
        }
        return rule;
    }

    private ResourceCategory requireCategory(Long categoryId) {
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在");
        }
        return category;
    }

    private static String normalizeRuleScopeType(String value) {
        String normalized = ResourceSupport.upperOrNull(value);
        if (normalized == null) {
            return ResourceRuleConstants.SCOPE_GROUP;
        }
        if (!ResourceRuleConstants.SCOPE_TYPES.contains(normalized)) {
            throw new ServiceException("规则适用范围不正确：" + normalized);
        }
        return normalized;
    }

    private Long resolveRuleCompany(OperatorContext operator, String scopeType, Long rawCompanyId,
                                    ResourceCategory category) {
        if (category.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), category.getCompanyId());
        }
        if (ResourceRuleConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        if (ResourceRuleConstants.SCOPE_CATEGORY.equals(scopeType)) {
            return category.getCompanyId();
        }
        if (rawCompanyId == null || rawCompanyId <= 0L) {
            throw new ServiceException("公司级规则必须指定公司ID");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), rawCompanyId);
        if (category.getCompanyId() != null && !category.getCompanyId().equals(rawCompanyId)) {
            throw new ServiceException("规则所属公司与分类所属公司不一致");
        }
        return rawCompanyId;
    }

    private void requireRuleCodeUnique(Long categoryId, String ruleCode, Long excludeId) {
        var wrapper = Wrappers.<ResourceCategoryRule>lambdaQuery()
                .eq(ResourceCategoryRule::getCategoryId, categoryId)
                .eq(ResourceCategoryRule::getRuleCode, ruleCode);
        if (excludeId != null) {
            wrapper.ne(ResourceCategoryRule::getId, excludeId);
        }
        Long count = ruleMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("同一分类下规则编码已存在");
        }
    }

    private static ResourceCategoryRuleHistory buildHistory(Long categoryId, int versionNo,
                                                            String beforeConfig, String afterConfig,
                                                            String impactSnapshot, String changeReason,
                                                            Long reviewerId, LocalDateTime reviewedAt,
                                                            String reviewResult) {
        ResourceCategoryRuleHistory history = new ResourceCategoryRuleHistory();
        history.setCategoryId(categoryId);
        history.setVersionNo(versionNo);
        history.setBeforeConfig(beforeConfig);
        history.setAfterConfig(afterConfig);
        history.setImpactSnapshot(impactSnapshot);
        history.setChangeReason(changeReason);
        history.setReviewerId(reviewerId);
        history.setReviewedAt(reviewedAt);
        history.setReviewResult(reviewResult);
        return history;
    }

    private ResourceCategoryRuleVO toVO(ResourceCategoryRule rule) {
        ResourceCategoryRuleVO vo = new ResourceCategoryRuleVO();
        vo.setId(ValueFormats.id(rule.getId()));
        vo.setCategoryId(ValueFormats.id(rule.getCategoryId()));
        vo.setRuleType(rule.getRuleType());
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());
        vo.setScopeType(rule.getScopeType());
        vo.setCompanyId(ValueFormats.id(rule.getCompanyId()));
        vo.setPriorityLevel(rule.getPriorityLevel());
        vo.setRuleConfig(rule.getRuleConfig());
        vo.setVersionNo(rule.getVersionNo());
        vo.setEffectiveFrom(ValueFormats.dateTime(rule.getEffectiveFrom()));
        vo.setEffectiveTo(ValueFormats.dateTime(rule.getEffectiveTo()));
        vo.setStatus(rule.getStatus());
        vo.setCreatedBy(ValueFormats.id(rule.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(rule.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(rule.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(rule.getUpdatedAt()));
        return vo;
    }

    private ResourceCategoryRuleHistoryVO toHistoryVO(ResourceCategoryRuleHistory history) {
        ResourceCategoryRuleHistoryVO vo = new ResourceCategoryRuleHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setRuleId(ValueFormats.id(history.getRuleId()));
        vo.setCategoryId(ValueFormats.id(history.getCategoryId()));
        vo.setVersionNo(history.getVersionNo());
        vo.setBeforeConfig(history.getBeforeConfig());
        vo.setAfterConfig(history.getAfterConfig());
        vo.setImpactSnapshot(history.getImpactSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setReviewerId(ValueFormats.id(history.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(history.getReviewedAt()));
        vo.setReviewResult(history.getReviewResult());
        vo.setReviewComment(history.getReviewComment());
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }
}
