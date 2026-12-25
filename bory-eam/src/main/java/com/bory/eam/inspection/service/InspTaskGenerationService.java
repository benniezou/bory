package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** 计划任务生成编排：到点生成、当天补生成、失败隔离、数据库唯一键幂等。 */
@Service
public class InspTaskGenerationService {

    private static final long LAZY_INTERVAL_MS = 30_000L;

    private final InspPlanMapper planMapper;
    private final InspPlanObjectMapper planObjectMapper;
    private final InspPlanScheduleMapper scheduleMapper;
    private final InspTaskGenerationLogMapper logMapper;
    private final InspPlanService planService;
    private final InspTaskTxService txService;
    private final InspSupport support;
    private final AtomicLong lastLazyRun = new AtomicLong(0L);

    public InspTaskGenerationService(InspPlanMapper planMapper, InspPlanObjectMapper planObjectMapper,
                                     InspPlanScheduleMapper scheduleMapper, InspTaskGenerationLogMapper logMapper,
                                     InspPlanService planService, InspTaskTxService txService,
                                     InspSupport support) {
        this.planMapper = planMapper;
        this.planObjectMapper = planObjectMapper;
        this.scheduleMapper = scheduleMapper;
        this.logMapper = logMapper;
        this.planService = planService;
        this.txService = txService;
        this.support = support;
    }

    /** 懒触发：查询/扫码进入时按 30 秒节流补生成今日已到点的任务。 */
    public void triggerDueGenerationIfNeeded() {
        long nowMs = System.currentTimeMillis();
        long last = lastLazyRun.get();
        if (nowMs - last < LAZY_INTERVAL_MS) return;
        if (!lastLazyRun.compareAndSet(last, nowMs)) return;
        try {
            generateDuePlans(null);
        } catch (Exception ignored) {
            // 懒触发生成失败不影响主查询；失败明细由生成日志记录
        }
    }

    public Map<String, Object> generatePlanTasks(Long planId, LocalDate startDate, LocalDate endDate, String slotFilter) {
        InspPlan plan = planService.requirePlan(planId);
        if (!InspConstants.PLAN_ACTIVE.equals(plan.getStatus())) {
            throw new ServiceException("仅启用中的计划可以生成任务");
        }
        if (!Integer.valueOf(1).equals(plan.getGenerationEnabled())) {
            throw new ServiceException("计划未开启自动生成任务");
        }
        LocalDate today = LocalDate.now();
        LocalDate start = startDate == null ? today : startDate;
        LocalDate end = endDate == null ? start : endDate;
        if (end.isBefore(start)) throw new ServiceException("结束日期不能早于开始日期");
        if (ChronoUnit.DAYS.between(start, end) > 92) {
            throw new ServiceException("单次生成日期范围不能超过 93 天");
        }
        // 不跨天补生成、不到点不生成：仅生成当天当前时刻及以前已到点的执行时刻
        LocalDate effStart = start.isBefore(today) ? today : start;
        LocalDate effEnd = end.isAfter(today) ? today : end;
        if (effStart.isAfter(effEnd)) {
            return emptyResult(plan, start, end);
        }
        return generateForPlan(plan, effStart, effEnd, slotFilter, LocalDateTime.now());
    }

    private Map<String, Object> emptyResult(InspPlan plan, LocalDate start, LocalDate end) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("planId", String.valueOf(plan.getId()));
        result.put("startDate", start.toString());
        result.put("endDate", end.toString());
        result.put("success", 0);
        result.put("skipped", 0);
        result.put("failed", 0);
        result.put("errors", new ArrayList<>());
        return result;
    }

    private Map<String, Object> generateForPlan(InspPlan plan, LocalDate start, LocalDate end,
                                                String slotFilter, LocalDateTime now) {
        Long planId = plan.getId();
        String slot = StringUtils.hasText(slotFilter) ? support.upper(slotFilter) : null;
        List<InspPlanObject> objects = planObjectMapper.selectList(Wrappers.<InspPlanObject>lambdaQuery()
                .eq(InspPlanObject::getPlanId, planId).eq(InspPlanObject::getEnabled, 1)
                .orderByAsc(InspPlanObject::getId));
        List<InspPlanSchedule> schedules = scheduleMapper.selectList(Wrappers.<InspPlanSchedule>lambdaQuery()
                .eq(InspPlanSchedule::getPlanId, planId).eq(InspPlanSchedule::getEnabled, 1)
                .orderByAsc(InspPlanSchedule::getId));
        int success = 0;
        int skipped = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();
        LocalDate day = start;
        while (!day.isAfter(end)) {
            if (plan.getStartDate() != null && day.isBefore(plan.getStartDate())) {
                day = day.plusDays(1);
                continue;
            }
            if (plan.getEndDate() != null && day.isAfter(plan.getEndDate())) break;
            for (InspPlanObject object : objects) {
                if (object.getEffectiveFrom() != null && day.isBefore(object.getEffectiveFrom())) continue;
                if (object.getEffectiveTo() != null && day.isAfter(object.getEffectiveTo())) continue;
                for (InspPlanSchedule schedule : schedules) {
                    List<LocalTime> times = planService.occurrencesOn(schedule, day);
                    int grace = schedule.getGraceMinutes() == null ? InspConstants.GRACE_DEFAULT_MINUTES : schedule.getGraceMinutes();
                    for (LocalTime time : times) {
                        LocalDateTime scheduledAt = day.atTime(time);
                        if (scheduledAt.isAfter(now)) continue;
                        String hhmm = String.format("%02d%02d", time.getHour(), time.getMinute());
                        if (slot != null && !slot.equals(hhmm)) continue;
                        String key = "GEN:" + plan.getId() + ":" + object.getId() + ":" + day + ":" + hhmm;
                        LocalDateTime dueAt = scheduledAt.plusMinutes(grace);
                        try {
                            Long taskId = txService.generateOne(plan, object, schedule, day, hhmm, scheduledAt, dueAt);
                            if (taskId == null) skipped++; else success++;
                        } catch (DuplicateKeyException ex) {
                            txService.recordSkipped(plan, object, key, day, hhmm);
                            skipped++;
                        } catch (Exception ex) {
                            failed++;
                            errors.add(day + "/" + object.getObjectNameSnapshot() + "：" + ex.getMessage());
                            txService.recordFailure(plan, object, key, day, hhmm, ex.getMessage());
                        }
                    }
                }
            }
            day = day.plusDays(1);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("planId", String.valueOf(plan.getId()));
        result.put("startDate", start.toString());
        result.put("endDate", end.toString());
        result.put("success", success);
        result.put("skipped", skipped);
        result.put("failed", failed);
        result.put("errors", errors);
        return result;
    }

    public Map<String, Object> generateDuePlans(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalDate day = date == null ? today : date;
        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("date", day.toString());
        empty.put("planCount", 0);
        empty.put("success", 0);
        empty.put("skipped", 0);
        empty.put("failed", 0);
        empty.put("errors", new ArrayList<>());
        if (!day.equals(today)) {
            return empty;
        }
        List<InspPlan> plans = planMapper.selectList(Wrappers.<InspPlan>lambdaQuery()
                .eq(InspPlan::getStatus, InspConstants.PLAN_ACTIVE)
                .eq(InspPlan::getGenerationEnabled, 1)
                .le(InspPlan::getStartDate, day)
                .and(w -> w.isNull(InspPlan::getEndDate).or().ge(InspPlan::getEndDate, day)));
        LocalDateTime now = LocalDateTime.now();
        int success = 0;
        int skipped = 0;
        int failed = 0;
        List<String> planErrors = new ArrayList<>();
        for (InspPlan plan : plans) {
            try {
                Map<String, Object> one = generateForPlan(plan, day, day, null, now);
                success += (Integer) one.get("success");
                skipped += (Integer) one.get("skipped");
                failed += (Integer) one.get("failed");
                @SuppressWarnings("unchecked")
                List<String> errs = (List<String>) one.get("errors");
                if (errs != null) planErrors.addAll(errs);
            } catch (Exception ex) {
                failed++;
                planErrors.add(plan.getPlanCode() + "：" + ex.getMessage());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", day.toString());
        result.put("planCount", plans.size());
        result.put("success", success);
        result.put("skipped", skipped);
        result.put("failed", failed);
        result.put("errors", planErrors);
        return result;
    }

    public IPage<InspTaskGenerationLog> pageLogs(Integer pageNum, Integer pageSize, Long planId,
                                                 String status, LocalDate date) {
        return logMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspTaskGenerationLog>lambdaQuery()
                        .eq(planId != null, InspTaskGenerationLog::getPlanId, planId)
                        .eq(StringUtils.hasText(status), InspTaskGenerationLog::getGenerationStatus, support.upper(status))
                        .eq(date != null, InspTaskGenerationLog::getScheduledDate, date)
                        .orderByDesc(InspTaskGenerationLog::getId));
    }
}
