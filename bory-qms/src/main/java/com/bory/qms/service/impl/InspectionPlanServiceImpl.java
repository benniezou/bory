package com.bory.qms.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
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
import com.bory.qms.domain.QmInspectionItem;
import com.bory.qms.domain.QmInspectionPlan;
import com.bory.qms.domain.QmInspectionPlanItem;
import com.bory.qms.domain.QmInspectionPlanScope;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.mapper.QmInspectionItemMapper;
import com.bory.qms.mapper.QmInspectionPlanItemMapper;
import com.bory.qms.mapper.QmInspectionPlanMapper;
import com.bory.qms.mapper.QmInspectionPlanScopeMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
import com.bory.qms.service.IInspectionPlanService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 检验方案服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class InspectionPlanServiceImpl implements IInspectionPlanService
{
    @Autowired
    private QmInspectionPlanMapper planMapper;

    @Autowired
    private QmInspectionPlanScopeMapper scopeMapper;

    @Autowired
    private QmInspectionPlanItemMapper planItemMapper;

    @Autowired
    private QmInspectionItemMapper itemMasterMapper;

    @Autowired
    private QmInspectionTaskMapper taskMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmInspectionPlan> selectPage(Page<QmInspectionPlan> page, QmInspectionPlan query)
    {
        QmInspectionPlan q = query == null ? new QmInspectionPlan() : query;
        return planMapper.selectPage(page, new LambdaQueryWrapper<QmInspectionPlan>()
                .like(StringUtils.hasText(q.getPlanCode()), QmInspectionPlan::getPlanCode, q.getPlanCode())
                .like(StringUtils.hasText(q.getPlanName()), QmInspectionPlan::getPlanName, q.getPlanName())
                .eq(StringUtils.hasText(q.getInspectionType()), QmInspectionPlan::getInspectionType, q.getInspectionType())
                .eq(StringUtils.hasText(q.getTriggerMode()), QmInspectionPlan::getTriggerMode, q.getTriggerMode())
                .eq(StringUtils.hasText(q.getStatus()), QmInspectionPlan::getStatus, q.getStatus())
                .orderByDesc(QmInspectionPlan::getPlanCode)
                .orderByDesc(QmInspectionPlan::getVersionNo));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        QmInspectionPlan plan = loadPlan(id);
        Map<String, Object> result = new HashMap<>();
        result.put("plan", plan);
        result.put("scopes", selectScopes(id));
        result.put("items", selectItems(id));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(QmInspectionPlan plan, List<QmInspectionPlanScope> scopes,
            List<QmInspectionPlanItem> items, Long userId)
    {
        if (plan != null && !StringUtils.hasText(plan.getPlanCode()))
        {
            plan.setPlanCode(businessCodeService.generate(QmsStatus.CodeRule.PLAN));
        }
        validatePlan(plan);
        if (hasItems(items) == false)
        {
            throw new ServiceException("检验方案至少配置一个检验项目");
        }
        Long exists = planMapper.selectCount(new LambdaQueryWrapper<QmInspectionPlan>()
                .eq(QmInspectionPlan::getPlanCode, plan.getPlanCode()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("检验方案编码已存在，如需改版请使用新版本功能：" + plan.getPlanCode());
        }
        plan.setId(null);
        plan.setVersionNo(1);
        plan.setStatus(QmsStatus.PlanStatus.DRAFT);
        plan.setPublishedBy(null);
        plan.setPublishedAt(null);
        plan.setCreatedBy(userId);
        plan.setUpdatedBy(userId);
        planMapper.insert(plan);
        insertScopes(plan.getId(), scopes);
        insertItems(plan.getId(), items, userId);
        return plan.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(QmInspectionPlan plan, List<QmInspectionPlanScope> scopes,
            List<QmInspectionPlanItem> items, Long userId)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("缺少检验方案ID");
        }
        QmInspectionPlan exists = loadPlan(plan.getId());
        if (!QmsStatus.PlanStatus.DRAFT.equals(exists.getStatus()))
        {
            throw new ServiceException("已发布的检验方案不可修改，请新建版本后再调整");
        }
        validatePlan(plan);
        if (hasItems(items) == false)
        {
            throw new ServiceException("检验方案至少配置一个检验项目");
        }
        plan.setPlanCode(exists.getPlanCode());
        plan.setVersionNo(exists.getVersionNo());
        plan.setStatus(QmsStatus.PlanStatus.DRAFT);
        plan.setCreatedBy(exists.getCreatedBy());
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);
        scopeMapper.delete(new LambdaQueryWrapper<QmInspectionPlanScope>()
                .eq(QmInspectionPlanScope::getPlanId, plan.getId()));
        planItemMapper.delete(new LambdaQueryWrapper<QmInspectionPlanItem>()
                .eq(QmInspectionPlanItem::getPlanId, plan.getId()));
        insertScopes(plan.getId(), scopes);
        insertItems(plan.getId(), items, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        QmInspectionPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的检验方案可以删除");
        }
        scopeMapper.delete(new LambdaQueryWrapper<QmInspectionPlanScope>()
                .eq(QmInspectionPlanScope::getPlanId, id));
        planItemMapper.delete(new LambdaQueryWrapper<QmInspectionPlanItem>()
                .eq(QmInspectionPlanItem::getPlanId, id));
        planMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id, Long userId)
    {
        QmInspectionPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("只有草稿状态的检验方案可以发布");
        }
        if (selectItems(id).isEmpty())
        {
            throw new ServiceException("检验方案未配置检验项目，不能发布");
        }
        if (selectScopes(id).isEmpty())
        {
            throw new ServiceException("检验方案未配置适用范围，不能发布");
        }
        Date now = new Date();
        plan.setStatus(QmsStatus.PlanStatus.PUBLISHED);
        plan.setPublishedBy(userId);
        plan.setPublishedAt(now);
        if (plan.getEffectiveFrom() == null)
        {
            plan.setEffectiveFrom(now);
        }
        plan.setUpdatedBy(userId);
        planMapper.updateById(plan);

        List<QmInspectionPlan> actives = planMapper.selectList(new LambdaQueryWrapper<QmInspectionPlan>()
                .eq(QmInspectionPlan::getPlanCode, plan.getPlanCode())
                .eq(QmInspectionPlan::getStatus, QmsStatus.PlanStatus.PUBLISHED)
                .ne(QmInspectionPlan::getId, plan.getId()));
        for (QmInspectionPlan other : actives)
        {
            other.setStatus(QmsStatus.PlanStatus.OBSOLETE);
            other.setEffectiveTo(now);
            other.setUpdatedBy(userId);
            planMapper.updateById(other);
        }
    }

    @Override
    public void obsolete(Long id, Long userId)
    {
        QmInspectionPlan plan = loadPlan(id);
        if (!QmsStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
        {
            throw new ServiceException("只有已发布的检验方案可以作废");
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
        QmInspectionPlan source = loadPlan(id);
        Integer maxVersion = planMapper.selectList(new LambdaQueryWrapper<QmInspectionPlan>()
                .eq(QmInspectionPlan::getPlanCode, source.getPlanCode()))
                .stream().map(QmInspectionPlan::getVersionNo).max(Integer::compareTo).orElse(source.getVersionNo());

        QmInspectionPlan next = new QmInspectionPlan();
        next.setPlanCode(source.getPlanCode());
        next.setPlanName(source.getPlanName());
        next.setVersionNo(maxVersion + 1);
        next.setInspectionType(source.getInspectionType());
        next.setTriggerMode(source.getTriggerMode());
        next.setDescription(source.getDescription());
        next.setStatus(QmsStatus.PlanStatus.DRAFT);
        next.setCreatedBy(userId);
        next.setUpdatedBy(userId);
        planMapper.insert(next);

        for (QmInspectionPlanScope scope : selectScopes(id))
        {
            QmInspectionPlanScope copy = new QmInspectionPlanScope();
            copy.setPlanId(next.getId());
            copy.setScopeType(scope.getScopeType());
            copy.setScopeRefId(scope.getScopeRefId());
            copy.setPriorityNo(scope.getPriorityNo());
            scopeMapper.insert(copy);
        }
        for (QmInspectionPlanItem item : selectItems(id))
        {
            QmInspectionPlanItem copy = new QmInspectionPlanItem();
            copy.setPlanId(next.getId());
            copy.setInspectionItemId(item.getInspectionItemId());
            copy.setItemCodeSnapshot(item.getItemCodeSnapshot());
            copy.setItemNameSnapshot(item.getItemNameSnapshot());
            copy.setDataType(item.getDataType());
            copy.setJudgementType(item.getJudgementType());
            copy.setStandardText(item.getStandardText());
            copy.setTargetValue(item.getTargetValue());
            copy.setLowerLimit(item.getLowerLimit());
            copy.setUpperLimit(item.getUpperLimit());
            copy.setToleranceMinus(item.getToleranceMinus());
            copy.setTolerancePlus(item.getTolerancePlus());
            copy.setOptionValuesJson(item.getOptionValuesJson());
            copy.setUnitCode(item.getUnitCode());
            copy.setInspectionMethod(item.getInspectionMethod());
            copy.setInstrumentRequired(item.getInstrumentRequired());
            copy.setSamplingPlanId(item.getSamplingPlanId());
            copy.setRequiredFlag(item.getRequiredFlag());
            copy.setAllowNa(item.getAllowNa());
            copy.setSortNo(item.getSortNo());
            copy.setCreatedBy(userId);
            planItemMapper.insert(copy);
        }
        return next.getId();
    }

    @Override
    public List<QmInspectionPlanItem> selectItems(Long planId)
    {
        return planItemMapper.selectList(new LambdaQueryWrapper<QmInspectionPlanItem>()
                .eq(QmInspectionPlanItem::getPlanId, planId)
                .orderByAsc(QmInspectionPlanItem::getSortNo)
                .orderByAsc(QmInspectionPlanItem::getId));
    }

    @Override
    public List<QmInspectionPlanScope> selectScopes(Long planId)
    {
        return scopeMapper.selectList(new LambdaQueryWrapper<QmInspectionPlanScope>()
                .eq(QmInspectionPlanScope::getPlanId, planId)
                .orderByAsc(QmInspectionPlanScope::getPriorityNo)
                .orderByAsc(QmInspectionPlanScope::getId));
    }

    @Override
    public QmInspectionPlan findApplicablePlan(String inspectionType, Long materialId, Long productId,
            Long processId, Long supplierId, Long equipmentId)
    {
        if (!StringUtils.hasText(inspectionType))
        {
            throw new ServiceException("检验类型为空，无法匹配检验方案");
        }
        Date now = new Date();
        Map<String, Long> context = new HashMap<>();
        context.put("MATERIAL", materialId);
        context.put("PRODUCT", productId);
        context.put("PROCESS", processId);
        context.put("SUPPLIER", supplierId);
        context.put("EQUIPMENT", equipmentId);

        List<QmInspectionPlan> candidates = planMapper.selectList(new LambdaQueryWrapper<QmInspectionPlan>()
                .eq(QmInspectionPlan::getInspectionType, inspectionType)
                .eq(QmInspectionPlan::getStatus, QmsStatus.PlanStatus.PUBLISHED)
                .and(w -> w.isNull(QmInspectionPlan::getEffectiveFrom).or().le(QmInspectionPlan::getEffectiveFrom, now))
                .and(w -> w.isNull(QmInspectionPlan::getEffectiveTo).or().ge(QmInspectionPlan::getEffectiveTo, now)));

        List<PlanRank> ranks = new ArrayList<>();
        for (QmInspectionPlan plan : candidates)
        {
            PlanRank rank = null;
            for (QmInspectionPlanScope scope : selectScopes(plan.getId()))
            {
                Long ctxValue = context.get(scope.getScopeType());
                if (ctxValue == null)
                {
                    continue;
                }
                boolean wildcard = scope.getScopeRefId() == null || scope.getScopeRefId() == 0L;
                if (!wildcard && !ctxValue.equals(scope.getScopeRefId()))
                {
                    continue;
                }
                int priority = scope.getPriorityNo() == null ? 100 : scope.getPriorityNo();
                int specific = wildcard ? 1 : 0;
                if (rank == null || priority < rank.priority
                        || (priority == rank.priority && specific < rank.specific))
                {
                    rank = new PlanRank(plan, priority, specific);
                }
            }
            if (rank != null)
            {
                ranks.add(rank);
            }
        }
        if (ranks.isEmpty())
        {
            throw new ServiceException("未找到适用的已发布检验方案（类型=" + inspectionType + "），请先发布方案并配置适用范围");
        }
        ranks.sort(Comparator
                .comparingInt((PlanRank r) -> r.priority)
                .thenComparingInt(r -> r.specific)
                .thenComparing((PlanRank r) -> r.plan.getPublishedAt(), Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing((PlanRank r) -> r.plan.getVersionNo(), Comparator.reverseOrder()));
        return ranks.get(0).plan;
    }

    private static final class PlanRank
    {
        private final QmInspectionPlan plan;
        private final int priority;
        private final int specific;

        private PlanRank(QmInspectionPlan plan, int priority, int specific)
        {
            this.plan = plan;
            this.priority = priority;
            this.specific = specific;
        }
    }

    private QmInspectionPlan loadPlan(Long id)
    {
        QmInspectionPlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("检验方案不存在：" + id);
        }
        return plan;
    }

    private boolean hasItems(List<QmInspectionPlanItem> items)
    {
        return items != null && !items.isEmpty();
    }

    private void validatePlan(QmInspectionPlan plan)
    {
        if (plan == null || !StringUtils.hasText(plan.getPlanCode()) || !StringUtils.hasText(plan.getPlanName()))
        {
            throw new ServiceException("检验方案编码与名称必填");
        }
        if (!StringUtils.hasText(plan.getInspectionType()))
        {
            throw new ServiceException("检验类型必填");
        }
        if (StringUtils.hasText(plan.getTriggerMode()) == false)
        {
            plan.setTriggerMode("AUTO");
        }
    }

    private void insertScopes(Long planId, List<QmInspectionPlanScope> scopes)
    {
        if (scopes == null)
        {
            return;
        }
        for (QmInspectionPlanScope scope : scopes)
        {
            if (!StringUtils.hasText(scope.getScopeType()))
            {
                throw new ServiceException("适用范围类型必填");
            }
            scope.setId(null);
            scope.setPlanId(planId);
            if (scope.getScopeRefId() == null)
            {
                scope.setScopeRefId(0L);
            }
            if (scope.getPriorityNo() == null)
            {
                scope.setPriorityNo(100);
            }
            scopeMapper.insert(scope);
        }
    }

    private void insertItems(Long planId, List<QmInspectionPlanItem> items, Long userId)
    {
        int sort = 0;
        for (QmInspectionPlanItem item : items)
        {
            if (item.getInspectionItemId() == null)
            {
                throw new ServiceException("检验方案项目缺少检验项目ID");
            }
            QmInspectionItem master = itemMasterMapper.selectById(item.getInspectionItemId());
            if (master == null)
            {
                throw new ServiceException("检验项目不存在：" + item.getInspectionItemId());
            }
            if (!StringUtils.hasText(item.getItemCodeSnapshot()))
            {
                item.setItemCodeSnapshot(master.getItemCode());
            }
            if (!StringUtils.hasText(item.getItemNameSnapshot()))
            {
                item.setItemNameSnapshot(master.getItemName());
            }
            if (!StringUtils.hasText(item.getDataType()))
            {
                item.setDataType(master.getDataType());
            }
            if (!StringUtils.hasText(item.getJudgementType()))
            {
                throw new ServiceException("方案项目 " + item.getItemCodeSnapshot() + " 缺少判定方式");
            }
            normalizeLimits(item);
            if (QmsStatus.JudgementType.RANGE.equals(item.getJudgementType())
                    && item.getLowerLimit() == null && item.getUpperLimit() == null)
            {
                throw new ServiceException("范围判定项目 " + item.getItemCodeSnapshot() + " 必须配置上下限（或目标值+公差）");
            }
            if (QmsStatus.JudgementType.EXACT.equals(item.getJudgementType()) && item.getTargetValue() == null)
            {
                throw new ServiceException("精确值判定项目 " + item.getItemCodeSnapshot() + " 必须配置目标值");
            }
            if (QmsStatus.JudgementType.OPTIONS.equals(item.getJudgementType())
                    && !StringUtils.hasText(item.getOptionValuesJson()))
            {
                throw new ServiceException("选项判定项目 " + item.getItemCodeSnapshot() + " 必须配置选项 JSON");
            }
            item.setId(null);
            item.setPlanId(planId);
            if (item.getSortNo() == null)
            {
                item.setSortNo(sort);
            }
            if (item.getRequiredFlag() == null)
            {
                item.setRequiredFlag(1);
            }
            if (item.getAllowNa() == null)
            {
                item.setAllowNa(0);
            }
            if (item.getInstrumentRequired() == null)
            {
                item.setInstrumentRequired(0);
            }
            if (!StringUtils.hasText(item.getUnitCode()))
            {
                item.setUnitCode(master.getDefaultUnit());
            }
            if (!StringUtils.hasText(item.getInspectionMethod()))
            {
                item.setInspectionMethod(master.getDefaultMethod());
            }
            item.setCreatedBy(userId);
            sort++;
            planItemMapper.insert(item);
        }
    }

    private void normalizeLimits(QmInspectionPlanItem item)
    {
        if (QmsStatus.JudgementType.RANGE.equals(item.getJudgementType())
                && item.getTargetValue() != null
                && (item.getLowerLimit() == null || item.getUpperLimit() == null))
        {
            BigDecimal minus = item.getToleranceMinus() == null ? BigDecimal.ZERO : item.getToleranceMinus();
            BigDecimal plus = item.getTolerancePlus() == null ? BigDecimal.ZERO : item.getTolerancePlus();
            if (item.getLowerLimit() == null)
            {
                item.setLowerLimit(item.getTargetValue().subtract(minus));
            }
            if (item.getUpperLimit() == null)
            {
                item.setUpperLimit(item.getTargetValue().add(plus));
            }
        }
        if (item.getLowerLimit() != null && item.getUpperLimit() != null
                && item.getLowerLimit().compareTo(item.getUpperLimit()) > 0)
        {
            throw new ServiceException("方案项目 " + item.getItemCodeSnapshot() + " 的判定下限大于上限");
        }
    }
}
