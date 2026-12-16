package com.bory.qms.sampling.service.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.sampling.domain.SamplingPlan;
import com.bory.qms.sampling.domain.SamplingRule;
import com.bory.qms.sampling.mapper.SamplingPlanMapper;
import com.bory.qms.sampling.mapper.SamplingRuleMapper;
import com.bory.qms.sampling.service.ISamplingPlanService;
import com.bory.qms.sampling.service.SamplingCalculator;

/**
 * 自定义抽样方案服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class SamplingPlanServiceImpl implements ISamplingPlanService
{
    @Autowired
    private SamplingPlanMapper planMapper;

    @Autowired
    private SamplingRuleMapper ruleMapper;

    @Override
    public IPage<SamplingPlan> selectPage(Page<SamplingPlan> page, SamplingPlan query)
    {
        SamplingPlan q = query == null ? new SamplingPlan() : query;
        return planMapper.selectPage(page, new LambdaQueryWrapper<SamplingPlan>()
                .like(StringUtils.hasText(q.getSamplingCode()), SamplingPlan::getSamplingCode, q.getSamplingCode())
                .like(StringUtils.hasText(q.getSamplingName()), SamplingPlan::getSamplingName, q.getSamplingName())
                .eq(StringUtils.hasText(q.getStatus()), SamplingPlan::getStatus, q.getStatus())
                .orderByDesc(SamplingPlan::getSamplingCode)
                .orderByDesc(SamplingPlan::getVersionNo));
    }

    @Override
    public List<SamplingPlan> selectPublished()
    {
        return planMapper.selectList(new LambdaQueryWrapper<SamplingPlan>()
                .eq(SamplingPlan::getStatus, QualityStatus.PlanStatus.PUBLISHED)
                .orderByAsc(SamplingPlan::getSamplingCode)
                .orderByDesc(SamplingPlan::getVersionNo));
    }

    @Override
    public Map<String, Object> detail(Long planId)
    {
        SamplingPlan plan = loadPlan(planId);
        Map<String, Object> result = new HashMap<>();
        result.put("plan", plan);
        result.put("rules", selectRules(planId));
        return result;
    }

    @Override
    public List<SamplingRule> selectRules(Long planId)
    {
        return ruleMapper.selectList(new LambdaQueryWrapper<SamplingRule>()
                .eq(SamplingRule::getSamplingPlanId, planId)
                .orderByAsc(SamplingRule::getSortNo)
                .orderByAsc(SamplingRule::getLotQtyMin));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SamplingPlan plan, List<SamplingRule> rules, Long userId)
    {
        validatePlan(plan);
        validateRuleSet(rules);
        Long exists = planMapper.selectCount(new LambdaQueryWrapper<SamplingPlan>()
                .eq(SamplingPlan::getSamplingCode, plan.getSamplingCode()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("抽样方案编码已存在，如需改版请使用新版本功能：" + plan.getSamplingCode());
        }
        plan.setId(null);
        plan.setVersionNo(1);
        plan.setStatus(QualityStatus.PlanStatus.DRAFT);
        plan.setPublishedBy(null);
        plan.setPublishedAt(null);
        plan.setCreatedBy(userId);
        plan.setUpdatedBy(userId);
        planMapper.insert(plan);
        insertRules(plan.getId(), rules, userId);
        return plan.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SamplingPlan plan, List<SamplingRule> rules, Long userId)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("缺少抽样方案ID");
        }
        SamplingPlan exists = loadPlan(plan.getId());
        if (!QualityStatus.PlanStatus.DRAFT.equals(exists.getStatus()))
        {
            throw new ServiceException("已发布的抽样方案不可修改，请新建版本后再调整");
        }
        validatePlan(plan);
        validateRuleSet(rules);
        plan.setSamplingCode(exists.getSamplingCode());
        plan.setVersionNo(exists.getVersionNo());
        plan.setStatus(QualityStatus.PlanStatus.DRAFT);
        plan.setCreatedBy(exists.getCreatedBy());
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
        ruleMapper.delete(new LambdaQueryWrapper<SamplingRule>()
                .eq(SamplingRule::getSamplingPlanId, plan.getId()));
        insertRules(plan.getId(), rules, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        SamplingPlan plan = loadPlan(id);
        if (!QualityStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的抽样方案可以删除");
        }
        ruleMapper.delete(new LambdaQueryWrapper<SamplingRule>()
                .eq(SamplingRule::getSamplingPlanId, id));
        planMapper.deleteById(id);
    }

    @Override
    public void publish(Long id, Long userId)
    {
        SamplingPlan plan = loadPlan(id);
        if (!QualityStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的抽样方案可以发布");
        }
        validateRuleSet(selectRules(id));
        plan.setStatus(QualityStatus.PlanStatus.PUBLISHED);
        plan.setPublishedBy(userId);
        plan.setPublishedAt(new Date());
        if (plan.getEffectiveFrom() == null)
        {
            plan.setEffectiveFrom(new Date());
        }
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
    }

    @Override
    public void obsolete(Long id, Long userId)
    {
        SamplingPlan plan = loadPlan(id);
        if (!QualityStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
        {
            throw new ServiceException("只有已发布的抽样方案可以作废");
        }
        plan.setStatus(QualityStatus.PlanStatus.OBSOLETE);
        plan.setEffectiveTo(new Date());
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNewVersion(Long id, Long userId)
    {
        SamplingPlan source = loadPlan(id);
        Integer maxVersion = planMapper.selectList(new LambdaQueryWrapper<SamplingPlan>()
                .eq(SamplingPlan::getSamplingCode, source.getSamplingCode()))
                .stream().map(SamplingPlan::getVersionNo).max(Integer::compareTo).orElse(source.getVersionNo());

        SamplingPlan next = new SamplingPlan();
        next.setSamplingCode(source.getSamplingCode());
        next.setSamplingName(source.getSamplingName());
        next.setVersionNo(maxVersion + 1);
        next.setSamplingBasis(source.getSamplingBasis());
        next.setDescription(source.getDescription());
        next.setStatus(QualityStatus.PlanStatus.DRAFT);
        next.setEffectiveFrom(null);
        next.setEffectiveTo(null);
        next.setCreatedBy(userId);
        next.setUpdatedBy(userId);
        planMapper.insert(next);

        List<SamplingRule> rules = selectRules(id);
        for (SamplingRule rule : rules)
        {
            SamplingRule copy = new SamplingRule();
            copy.setSamplingPlanId(next.getId());
            copy.setRuleNo(rule.getRuleNo());
            copy.setLotQtyMin(rule.getLotQtyMin());
            copy.setLotQtyMax(rule.getLotQtyMax());
            copy.setSampleSizeMode(rule.getSampleSizeMode());
            copy.setSampleSizeValue(rule.getSampleSizeValue());
            copy.setMinSampleQty(rule.getMinSampleQty());
            copy.setMaxSampleQty(rule.getMaxSampleQty());
            copy.setAcceptQty(rule.getAcceptQty());
            copy.setRejectQty(rule.getRejectQty());
            copy.setAqlLevel(rule.getAqlLevel());
            copy.setRuleRemark(rule.getRuleRemark());
            copy.setSortNo(rule.getSortNo());
            copy.setCreatedBy(userId);
            ruleMapper.insert(copy);
        }
        return next.getId();
    }

    @Override
    public Map<String, Object> preview(Long planId, BigDecimal lotQty)
    {
        loadPlan(planId);
        List<SamplingRule> rules = selectRules(planId);
        SamplingCalculator.MatchResult match;
        try
        {
            match = SamplingCalculator.calculate(rules, lotQty);
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }
        SamplingRule rule = match.rule();
        Map<String, Object> result = new HashMap<>();
        result.put("ruleId", rule.getId());
        result.put("ruleNo", rule.getRuleNo());
        result.put("samplingMode", rule.getSampleSizeMode());
        result.put("sampleQty", match.sampleQty());
        result.put("acceptQty", rule.getAcceptQty());
        result.put("rejectQty", rule.getRejectQty());
        return result;
    }

    /**
     * 校验抽样规则集，将纯逻辑校验抛出的 IllegalArgumentException 统一转为业务异常（与 preview 口径一致）
     */
    private void validateRuleSet(List<SamplingRule> rules)
    {
        try
        {
            SamplingCalculator.validateRuleSet(rules);
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }
    }

    private SamplingPlan loadPlan(Long id)
    {
        SamplingPlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("抽样方案不存在：" + id);
        }
        return plan;
    }

    private void validatePlan(SamplingPlan plan)
    {
        if (plan == null || !StringUtils.hasText(plan.getSamplingCode()) || !StringUtils.hasText(plan.getSamplingName()))
        {
            throw new ServiceException("抽样方案编码与名称必填");
        }
    }

    private void insertRules(Long planId, List<SamplingRule> rules, Long userId)
    {
        int sort = 0;
        for (SamplingRule rule : rules)
        {
            rule.setId(null);
            rule.setSamplingPlanId(planId);
            rule.setCreatedBy(userId);
            if (rule.getSortNo() == null)
            {
                rule.setSortNo(sort);
            }
            sort++;
            ruleMapper.insert(rule);
        }
    }
}
