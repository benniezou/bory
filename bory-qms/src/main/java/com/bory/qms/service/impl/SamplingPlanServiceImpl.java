package com.bory.qms.service.impl;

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
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmSamplingPlan;
import com.bory.qms.domain.QmSamplingRule;
import com.bory.qms.mapper.QmSamplingPlanMapper;
import com.bory.qms.mapper.QmSamplingRuleMapper;
import com.bory.qms.service.ISamplingPlanService;
import com.bory.qms.service.sampling.SamplingCalculator;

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
    private QmSamplingPlanMapper planMapper;

    @Autowired
    private QmSamplingRuleMapper ruleMapper;

    @Override
    public IPage<QmSamplingPlan> selectPage(Page<QmSamplingPlan> page, QmSamplingPlan query)
    {
        QmSamplingPlan q = query == null ? new QmSamplingPlan() : query;
        return planMapper.selectPage(page, new LambdaQueryWrapper<QmSamplingPlan>()
                .like(StringUtils.hasText(q.getSamplingCode()), QmSamplingPlan::getSamplingCode, q.getSamplingCode())
                .like(StringUtils.hasText(q.getSamplingName()), QmSamplingPlan::getSamplingName, q.getSamplingName())
                .eq(StringUtils.hasText(q.getStatus()), QmSamplingPlan::getStatus, q.getStatus())
                .orderByDesc(QmSamplingPlan::getSamplingCode)
                .orderByDesc(QmSamplingPlan::getVersionNo));
    }

    @Override
    public List<QmSamplingPlan> selectPublished()
    {
        return planMapper.selectList(new LambdaQueryWrapper<QmSamplingPlan>()
                .eq(QmSamplingPlan::getStatus, QmsStatus.PlanStatus.PUBLISHED)
                .orderByAsc(QmSamplingPlan::getSamplingCode)
                .orderByDesc(QmSamplingPlan::getVersionNo));
    }

    @Override
    public Map<String, Object> detail(Long planId)
    {
        QmSamplingPlan plan = loadPlan(planId);
        Map<String, Object> result = new HashMap<>();
        result.put("plan", plan);
        result.put("rules", selectRules(planId));
        return result;
    }

    @Override
    public List<QmSamplingRule> selectRules(Long planId)
    {
        return ruleMapper.selectList(new LambdaQueryWrapper<QmSamplingRule>()
                .eq(QmSamplingRule::getSamplingPlanId, planId)
                .orderByAsc(QmSamplingRule::getSortNo)
                .orderByAsc(QmSamplingRule::getLotQtyMin));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(QmSamplingPlan plan, List<QmSamplingRule> rules, Long userId)
    {
        validatePlan(plan);
        validateRuleSet(rules);
        Long exists = planMapper.selectCount(new LambdaQueryWrapper<QmSamplingPlan>()
                .eq(QmSamplingPlan::getSamplingCode, plan.getSamplingCode()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("抽样方案编码已存在，如需改版请使用新版本功能：" + plan.getSamplingCode());
        }
        plan.setId(null);
        plan.setVersionNo(1);
        plan.setStatus(QmsStatus.PlanStatus.DRAFT);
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
    public void update(QmSamplingPlan plan, List<QmSamplingRule> rules, Long userId)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("缺少抽样方案ID");
        }
        QmSamplingPlan exists = loadPlan(plan.getId());
        if (!QmsStatus.PlanStatus.DRAFT.equals(exists.getStatus()))
        {
            throw new ServiceException("已发布的抽样方案不可修改，请新建版本后再调整");
        }
        validatePlan(plan);
        validateRuleSet(rules);
        plan.setSamplingCode(exists.getSamplingCode());
        plan.setVersionNo(exists.getVersionNo());
        plan.setStatus(QmsStatus.PlanStatus.DRAFT);
        plan.setCreatedBy(exists.getCreatedBy());
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
        ruleMapper.delete(new LambdaQueryWrapper<QmSamplingRule>()
                .eq(QmSamplingRule::getSamplingPlanId, plan.getId()));
        insertRules(plan.getId(), rules, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        QmSamplingPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的抽样方案可以删除");
        }
        ruleMapper.delete(new LambdaQueryWrapper<QmSamplingRule>()
                .eq(QmSamplingRule::getSamplingPlanId, id));
        planMapper.deleteById(id);
    }

    @Override
    public void publish(Long id, Long userId)
    {
        QmSamplingPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的抽样方案可以发布");
        }
        validateRuleSet(selectRules(id));
        plan.setStatus(QmsStatus.PlanStatus.PUBLISHED);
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
        QmSamplingPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
        {
            throw new ServiceException("只有已发布的抽样方案可以作废");
        }
        plan.setStatus(QmsStatus.PlanStatus.OBSOLETE);
        plan.setEffectiveTo(new Date());
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNewVersion(Long id, Long userId)
    {
        QmSamplingPlan source = loadPlan(id);
        Integer maxVersion = planMapper.selectList(new LambdaQueryWrapper<QmSamplingPlan>()
                .eq(QmSamplingPlan::getSamplingCode, source.getSamplingCode()))
                .stream().map(QmSamplingPlan::getVersionNo).max(Integer::compareTo).orElse(source.getVersionNo());

        QmSamplingPlan next = new QmSamplingPlan();
        next.setSamplingCode(source.getSamplingCode());
        next.setSamplingName(source.getSamplingName());
        next.setVersionNo(maxVersion + 1);
        next.setSamplingBasis(source.getSamplingBasis());
        next.setDescription(source.getDescription());
        next.setStatus(QmsStatus.PlanStatus.DRAFT);
        next.setEffectiveFrom(null);
        next.setEffectiveTo(null);
        next.setCreatedBy(userId);
        next.setUpdatedBy(userId);
        planMapper.insert(next);

        List<QmSamplingRule> rules = selectRules(id);
        for (QmSamplingRule rule : rules)
        {
            QmSamplingRule copy = new QmSamplingRule();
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
        List<QmSamplingRule> rules = selectRules(planId);
        SamplingCalculator.MatchResult match;
        try
        {
            match = SamplingCalculator.calculate(rules, lotQty);
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }
        QmSamplingRule rule = match.rule();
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
    private void validateRuleSet(List<QmSamplingRule> rules)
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

    private QmSamplingPlan loadPlan(Long id)
    {
        QmSamplingPlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("抽样方案不存在：" + id);
        }
        return plan;
    }

    private void validatePlan(QmSamplingPlan plan)
    {
        if (plan == null || !StringUtils.hasText(plan.getSamplingCode()) || !StringUtils.hasText(plan.getSamplingName()))
        {
            throw new ServiceException("抽样方案编码与名称必填");
        }
    }

    private void insertRules(Long planId, List<QmSamplingRule> rules, Long userId)
    {
        int sort = 0;
        for (QmSamplingRule rule : rules)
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
