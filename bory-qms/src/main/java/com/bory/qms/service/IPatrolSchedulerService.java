package com.bory.qms.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmPatrolRule;
import com.bory.qms.domain.QmPatrolSchedule;
import com.bory.qms.domain.dto.QmsDtos.PatrolGenerateDTO;

/**
 * 定时巡检排程服务（规则 CRUD、幂等生成排程、到期派发检验任务）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPatrolSchedulerService
{
    IPage<QmPatrolRule> selectRulePage(Page<QmPatrolRule> page, QmPatrolRule query);

    List<QmPatrolRule> selectEnabledRules();

    QmPatrolRule getRule(Long id);

    Long createRule(QmPatrolRule rule, Long userId);

    void updateRule(QmPatrolRule rule, Long userId);

    void deleteRule(Long id);

    IPage<QmPatrolSchedule> selectSchedulePage(Page<QmPatrolSchedule> page, QmPatrolSchedule query);

    /** 幂等生成排程（schedule_key = 规则+生产对象+计划时间），返回新增条数 */
    int generateSchedules(PatrolGenerateDTO dto, Long userId);

    /** 派发到期排程为检验任务，返回派发条数 */
    Map<String, Object> dispatchDue(Long userId);

    void skipSchedule(Long scheduleId, String reason, Long userId);

    /** 检验任务完成时回写排程完成状态 */
    void completeByTask(Long taskId);
}
