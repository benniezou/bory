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
import com.bory.qms.domain.QmInspectionPlan;
import com.bory.qms.domain.QmPatrolRule;
import com.bory.qms.domain.QmPatrolSchedule;
import com.bory.qms.domain.dto.QmsDtos.PatrolGenerateDTO;
import com.bory.qms.domain.dto.QmsDtos.TaskCreateDTO;
import com.bory.qms.mapper.QmPatrolRuleMapper;
import com.bory.qms.mapper.QmPatrolScheduleMapper;
import com.bory.qms.service.IInspectionPlanService;
import com.bory.qms.service.IInspectionTaskService;
import com.bory.qms.service.IPatrolSchedulerService;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 定时巡检排程服务实现
 * <p>
 * 生成排程以 schedule_key（规则+生产对象+计划分钟）幂等；派发时按规则绑定的
 * 已发布检验方案生成检验任务（来源 PATROL）。单个排程生成失败时标记 SKIPPED
 * 并在 skip_reason 记录失败原因，不静默吞错。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PatrolSchedulerServiceImpl implements IPatrolSchedulerService
{
    @Autowired
    private QmPatrolRuleMapper ruleMapper;

    @Autowired
    private QmPatrolScheduleMapper scheduleMapper;

    @Autowired
    private IInspectionPlanService planService;

    @Autowired
    private IInspectionTaskService taskService;

    @Autowired
    private IQmsStatusLogService statusLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmPatrolRule> selectRulePage(Page<QmPatrolRule> page, QmPatrolRule query)
    {
        QmPatrolRule q = query == null ? new QmPatrolRule() : query;
        return ruleMapper.selectPage(page, new LambdaQueryWrapper<QmPatrolRule>()
                .like(StringUtils.hasText(q.getRuleCode()), QmPatrolRule::getRuleCode, q.getRuleCode())
                .like(StringUtils.hasText(q.getRuleName()), QmPatrolRule::getRuleName, q.getRuleName())
                .eq(q.getEnabled() != null, QmPatrolRule::getEnabled, q.getEnabled())
                .eq(q.getInspectionPlanId() != null, QmPatrolRule::getInspectionPlanId, q.getInspectionPlanId())
                .orderByDesc(QmPatrolRule::getCreatedAt));
    }

    @Override
    public List<QmPatrolRule> selectEnabledRules()
    {
        return ruleMapper.selectList(new LambdaQueryWrapper<QmPatrolRule>()
                .eq(QmPatrolRule::getEnabled, 1)
                .orderByAsc(QmPatrolRule::getRuleCode));
    }

    @Override
    public QmPatrolRule getRule(Long id)
    {
        QmPatrolRule rule = id == null ? null : ruleMapper.selectById(id);
        if (rule == null)
        {
            throw new ServiceException("巡检规则不存在：" + id);
        }
        return rule;
    }

    @Override
    public Long createRule(QmPatrolRule rule, Long userId)
    {
        if (rule != null && !StringUtils.hasText(rule.getRuleCode()))
        {
            rule.setRuleCode(businessCodeService.generate(QmsStatus.CodeRule.PATROL));
        }
        validateRule(rule);
        Long exists = ruleMapper.selectCount(new LambdaQueryWrapper<QmPatrolRule>()
                .eq(QmPatrolRule::getRuleCode, rule.getRuleCode()));
        if (exists > 0)
        {
            throw new ServiceException("巡检规则编码已存在：" + rule.getRuleCode());
        }
        rule.setId(null);
        rule.setEnabled(rule.getEnabled() == null ? 1 : rule.getEnabled());
        rule.setCreatedBy(userId);
        rule.setUpdatedBy(userId);
        ruleMapper.insert(rule);
        return rule.getId();
    }

    @Override
    public void updateRule(QmPatrolRule rule, Long userId)
    {
        if (rule == null || rule.getId() == null)
        {
            throw new ServiceException("巡检规则ID必填");
        }
        QmPatrolRule existing = getRule(rule.getId());
        if (StringUtils.hasText(rule.getRuleCode()) && !rule.getRuleCode().equals(existing.getRuleCode()))
        {
            Long exists = ruleMapper.selectCount(new LambdaQueryWrapper<QmPatrolRule>()
                    .eq(QmPatrolRule::getRuleCode, rule.getRuleCode())
                    .ne(QmPatrolRule::getId, rule.getId()));
            if (exists > 0)
            {
                throw new ServiceException("巡检规则编码已存在：" + rule.getRuleCode());
            }
        }
        validateRule(rule);
        rule.setCreatedBy(existing.getCreatedBy());
        rule.setCreatedAt(existing.getCreatedAt());
        rule.setUpdatedBy(userId);
        rule.setUpdatedAt(new Date());
        ruleMapper.updateById(rule);
    }

    @Override
    public void deleteRule(Long id)
    {
        getRule(id);
        Long scheduleCount = scheduleMapper.selectCount(new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(QmPatrolSchedule::getPatrolRuleId, id));
        if (scheduleCount > 0)
        {
            throw new ServiceException("规则已生成排程，不能删除；请改为停用");
        }
        ruleMapper.deleteById(id);
    }

    @Override
    public IPage<QmPatrolSchedule> selectSchedulePage(Page<QmPatrolSchedule> page, QmPatrolSchedule query)
    {
        QmPatrolSchedule q = query == null ? new QmPatrolSchedule() : query;
        return scheduleMapper.selectPage(page, new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(q.getPatrolRuleId() != null, QmPatrolSchedule::getPatrolRuleId, q.getPatrolRuleId())
                .eq(q.getProductionOrderId() != null, QmPatrolSchedule::getProductionOrderId, q.getProductionOrderId())
                .eq(StringUtils.hasText(q.getScheduleStatus()), QmPatrolSchedule::getScheduleStatus, q.getScheduleStatus())
                .ge(q.getScheduledAt() != null, QmPatrolSchedule::getScheduledAt, q.getScheduledAt())
                .orderByAsc(QmPatrolSchedule::getScheduledAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateSchedules(PatrolGenerateDTO dto, Long userId)
    {
        if (dto == null || dto.getRuleId() == null)
        {
            throw new ServiceException("巡检规则ID必填");
        }
        QmPatrolRule rule = getRule(dto.getRuleId());
        if (!Integer.valueOf(1).equals(rule.getEnabled()))
        {
            throw new ServiceException("巡检规则已停用：" + rule.getRuleCode());
        }
        Date anchor = dto.getAnchorAt() == null ? new Date() : dto.getAnchorAt();
        if (rule.getEffectiveFrom() != null && anchor.before(rule.getEffectiveFrom()))
        {
            anchor = rule.getEffectiveFrom();
        }
        if (rule.getEffectiveTo() != null && anchor.after(rule.getEffectiveTo()))
        {
            throw new ServiceException("巡检规则已过生效期：" + rule.getRuleCode());
        }
        int interval = rule.getIntervalMinutes();
        int firstOffset = rule.getFirstDueOffsetMin() == null ? 0 : rule.getFirstDueOffsetMin();
        int grace = rule.getGraceMinutes() == null ? 0 : rule.getGraceMinutes();
        int horizonHours = dto.getHorizonHours() == null ? 24 : dto.getHorizonHours();
        if (horizonHours <= 0)
        {
            throw new ServiceException("排程生成窗口必须大于 0 小时");
        }
        long horizonMillis = horizonHours * 3600_000L;
        int created = 0;
        long offset = firstOffset * 60_000L;
        while (offset < horizonMillis)
        {
            Date scheduledAt = new Date(anchor.getTime() + offset);
            if (rule.getEffectiveTo() != null && scheduledAt.after(rule.getEffectiveTo()))
            {
                break;
            }
            String scheduleKey = buildKey(rule.getId(), dto, scheduledAt);
            Long exists = scheduleMapper.selectCount(new LambdaQueryWrapper<QmPatrolSchedule>()
                    .eq(QmPatrolSchedule::getScheduleKey, scheduleKey));
            if (exists == 0)
            {
                QmPatrolSchedule schedule = new QmPatrolSchedule();
                schedule.setScheduleKey(scheduleKey);
                schedule.setPatrolRuleId(rule.getId());
                schedule.setProductionOrderId(dto.getProductionOrderId());
                schedule.setProductionOperationId(dto.getProductionOperationId());
                schedule.setEquipmentId(dto.getEquipmentId() == null ? rule.getEquipmentId() : dto.getEquipmentId());
                schedule.setScheduledAt(scheduledAt);
                schedule.setDueAt(new Date(scheduledAt.getTime() + grace * 60_000L));
                schedule.setScheduleStatus(QmsStatus.PatrolStatus.PENDING);
                scheduleMapper.insert(schedule);
                created++;
            }
            offset += interval * 60_000L;
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> dispatchDue(Long userId)
    {
        Date now = new Date();
        List<QmPatrolSchedule> overdue = scheduleMapper.selectList(new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(QmPatrolSchedule::getScheduleStatus, QmsStatus.PatrolStatus.PENDING)
                .lt(QmPatrolSchedule::getDueAt, now));
        for (QmPatrolSchedule schedule : overdue)
        {
            String from = schedule.getScheduleStatus();
            schedule.setScheduleStatus(QmsStatus.PatrolStatus.OVERDUE);
            schedule.setUpdatedAt(now);
            scheduleMapper.updateById(schedule);
            statusLogService.log(QmsStatus.BusinessType.PATROL_SCHEDULE, schedule.getId(), from,
                    schedule.getScheduleStatus(), "超过最迟完成时间", userId);
        }

        List<QmPatrolSchedule> due = scheduleMapper.selectList(new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(QmPatrolSchedule::getScheduleStatus, QmsStatus.PatrolStatus.PENDING)
                .le(QmPatrolSchedule::getScheduledAt, now)
                .orderByAsc(QmPatrolSchedule::getScheduledAt));
        int dispatched = 0;
        int skipped = 0;
        for (QmPatrolSchedule schedule : due)
        {
            QmPatrolRule rule = ruleMapper.selectById(schedule.getPatrolRuleId());
            try
            {
                if (rule == null || !Integer.valueOf(1).equals(rule.getEnabled()))
                {
                    throw new ServiceException("巡检规则不存在或已停用");
                }
                Map<String, Object> planDetail = planService.detail(requirePlanId(rule));
                QmInspectionPlan plan = (QmInspectionPlan) planDetail.get("plan");
                if (!QmsStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
                {
                    throw new ServiceException("巡检规则绑定的检验方案未发布：" + plan.getPlanCode());
                }
                TaskCreateDTO dto = new TaskCreateDTO();
                dto.setInspectionType(plan.getInspectionType());
                dto.setSourceType(QmsStatus.SourceType.PATROL);
                dto.setSourceId(schedule.getProductionOrderId());
                dto.setSourceNoSnapshot(rule.getRuleCode());
                dto.setMaterialId(rule.getProductId());
                dto.setProductionOrderId(schedule.getProductionOrderId());
                dto.setProductionOperationId(schedule.getProductionOperationId());
                dto.setEquipmentId(schedule.getEquipmentId());
                dto.setPlanId(plan.getId());
                dto.setPatrolScheduleId(schedule.getId());
                dto.setPriority("NORMAL");
                dto.setPlannedAt(schedule.getScheduledAt());
                dto.setDueAt(schedule.getDueAt());
                // 巡检为定点活动，批量按 1 个活动批处理
                dto.setLotQty(BigDecimal.ONE);
                Long taskId = taskService.createTask(dto, userId);

                String from = schedule.getScheduleStatus();
                schedule.setScheduleStatus(QmsStatus.PatrolStatus.GENERATED);
                schedule.setInspectionTaskId(taskId);
                schedule.setGeneratedAt(new Date());
                schedule.setUpdatedAt(new Date());
                scheduleMapper.updateById(schedule);
                statusLogService.log(QmsStatus.BusinessType.PATROL_SCHEDULE, schedule.getId(), from,
                        schedule.getScheduleStatus(), "派发检验任务 " + taskId, userId);
                dispatched++;
            }
            catch (ServiceException e)
            {
                String from = schedule.getScheduleStatus();
                schedule.setScheduleStatus(QmsStatus.PatrolStatus.SKIPPED);
                schedule.setSkipReason(truncate("派发失败：" + e.getMessage()));
                schedule.setUpdatedAt(new Date());
                scheduleMapper.updateById(schedule);
                statusLogService.log(QmsStatus.BusinessType.PATROL_SCHEDULE, schedule.getId(), from,
                        schedule.getScheduleStatus(), schedule.getSkipReason(), userId);
                skipped++;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("dispatched", dispatched);
        result.put("skipped", skipped);
        result.put("overdue", overdue.size());
        return result;
    }

    @Override
    public void skipSchedule(Long scheduleId, String reason, Long userId)
    {
        QmPatrolSchedule schedule = scheduleId == null ? null : scheduleMapper.selectById(scheduleId);
        if (schedule == null)
        {
            throw new ServiceException("巡检排程不存在：" + scheduleId);
        }
        if (!QmsStatus.PatrolStatus.PENDING.equals(schedule.getScheduleStatus()))
        {
            throw new ServiceException("只有待派发排程可以跳过");
        }
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("跳过原因必填");
        }
        String from = schedule.getScheduleStatus();
        schedule.setScheduleStatus(QmsStatus.PatrolStatus.SKIPPED);
        schedule.setSkipReason(truncate(reason));
        schedule.setUpdatedAt(new Date());
        scheduleMapper.updateById(schedule);
        statusLogService.log(QmsStatus.BusinessType.PATROL_SCHEDULE, scheduleId, from,
                schedule.getScheduleStatus(), reason, userId);
    }

    @Override
    public void completeByTask(Long taskId)
    {
        QmPatrolSchedule schedule = scheduleMapper.selectOne(new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(QmPatrolSchedule::getInspectionTaskId, taskId)
                .last("limit 1"));
        if (schedule == null || !QmsStatus.PatrolStatus.GENERATED.equals(schedule.getScheduleStatus()))
        {
            return;
        }
        schedule.setScheduleStatus(QmsStatus.PatrolStatus.COMPLETED);
        schedule.setCompletedAt(new Date());
        schedule.setUpdatedAt(new Date());
        scheduleMapper.updateById(schedule);
    }

    private Long requirePlanId(QmPatrolRule rule)
    {
        if (rule.getInspectionPlanId() == null)
        {
            throw new ServiceException("巡检规则未绑定检验方案：" + rule.getRuleCode());
        }
        return rule.getInspectionPlanId();
    }

    private String buildKey(Long ruleId, PatrolGenerateDTO dto, Date scheduledAt)
    {
        long minute = scheduledAt.getTime() / 60_000L;
        return "PATROL:" + ruleId
                + ":" + (dto.getProductionOrderId() == null ? "0" : dto.getProductionOrderId())
                + ":" + (dto.getProductionOperationId() == null ? "0" : dto.getProductionOperationId())
                + ":" + (dto.getEquipmentId() == null ? "0" : dto.getEquipmentId())
                + ":" + minute;
    }

    private void validateRule(QmPatrolRule rule)
    {
        if (rule == null || !StringUtils.hasText(rule.getRuleCode()))
        {
            throw new ServiceException("巡检规则编码必填");
        }
        if (!StringUtils.hasText(rule.getRuleName()))
        {
            throw new ServiceException("巡检规则名称必填");
        }
        if (rule.getInspectionPlanId() == null)
        {
            throw new ServiceException("巡检规则必须绑定检验方案");
        }
        if (rule.getIntervalMinutes() == null || rule.getIntervalMinutes() <= 0)
        {
            throw new ServiceException("巡检间隔分钟数必须大于 0");
        }
        if (rule.getAnchorType() != null
                && !List.of("PRODUCTION_START", "SHIFT_START", "MANUAL_START").contains(rule.getAnchorType()))
        {
            throw new ServiceException("排程锚点类型非法：" + rule.getAnchorType());
        }
        if (rule.getFirstDueOffsetMin() != null && rule.getFirstDueOffsetMin() < 0)
        {
            throw new ServiceException("首次巡检偏移不能为负数");
        }
        if (rule.getGraceMinutes() != null && rule.getGraceMinutes() < 0)
        {
            throw new ServiceException("允许延迟分钟数不能为负数");
        }
    }

    private String truncate(String text)
    {
        if (text == null)
        {
            return null;
        }
        return text.length() > 500 ? text.substring(0, 500) : text;
    }
}
