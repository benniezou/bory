package com.bory.qms.service.impl;

import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmCapa;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.domain.QmNonconformance;
import com.bory.qms.domain.QmPatrolSchedule;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.mapper.QmCapaMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
import com.bory.qms.mapper.QmNonconformanceMapper;
import com.bory.qms.mapper.QmPatrolScheduleMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.service.IQmsDashboardService;

/**
 * 质量工作台聚合实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QmsDashboardServiceImpl implements IQmsDashboardService
{
    @Autowired
    private QmInspectionTaskMapper taskMapper;

    @Autowired
    private QmNonconformanceMapper ncrMapper;

    @Autowired
    private QmQualityHoldMapper holdMapper;

    @Autowired
    private QmCapaMapper capaMapper;

    @Autowired
    private QmPatrolScheduleMapper patrolScheduleMapper;

    @Override
    public Map<String, Object> overview()
    {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        Date todayStart = calendar.getTime();

        Map<String, Object> result = new HashMap<>();
        result.put("pendingTaskCount", taskMapper.selectCount(new LambdaQueryWrapper<QmInspectionTask>()
                .in(QmInspectionTask::getTaskStatus, QmsStatus.TaskStatus.PENDING, QmsStatus.TaskStatus.ASSIGNED)));
        result.put("inProgressTaskCount", taskMapper.selectCount(new LambdaQueryWrapper<QmInspectionTask>()
                .eq(QmInspectionTask::getTaskStatus, QmsStatus.TaskStatus.IN_PROGRESS)));
        result.put("completedTodayCount", taskMapper.selectCount(new LambdaQueryWrapper<QmInspectionTask>()
                .eq(QmInspectionTask::getTaskStatus, QmsStatus.TaskStatus.COMPLETED)
                .ge(QmInspectionTask::getCompletedAt, todayStart)));
        result.put("openNcrCount", ncrMapper.selectCount(new LambdaQueryWrapper<QmNonconformance>()
                .notIn(QmNonconformance::getNcrStatus, QmsStatus.NcrStatus.CLOSED, QmsStatus.NcrStatus.CANCELLED)));
        result.put("totalNcrCount", ncrMapper.selectCount(new LambdaQueryWrapper<>()));
        result.put("activeHoldCount", holdMapper.selectCount(new LambdaQueryWrapper<QmQualityHold>()
                .in(QmQualityHold::getHoldStatus, QmsStatus.HoldStatus.HELD, QmsStatus.HoldStatus.PARTIAL_RELEASE)));
        result.put("activeCapaCount", capaMapper.selectCount(new LambdaQueryWrapper<QmCapa>()
                .in(QmCapa::getCapaStatus, QmsStatus.CapaStatus.OPEN, QmsStatus.CapaStatus.ANALYZING,
                        QmsStatus.CapaStatus.ACTION, QmsStatus.CapaStatus.VERIFYING)));
        result.put("pendingPatrolCount", patrolScheduleMapper.selectCount(new LambdaQueryWrapper<QmPatrolSchedule>()
                .eq(QmPatrolSchedule::getScheduleStatus, QmsStatus.PatrolStatus.PENDING)));

        List<QmInspectionTask> urgentTasks = taskMapper.selectList(new LambdaQueryWrapper<QmInspectionTask>()
                .in(QmInspectionTask::getTaskStatus, QmsStatus.TaskStatus.PENDING, QmsStatus.TaskStatus.ASSIGNED)
                .in(QmInspectionTask::getPriority, "HIGH", "URGENT")
                .orderByAsc(QmInspectionTask::getDueAt)
                .last("limit 8"));
        result.put("urgentTasks", urgentTasks);

        List<QmNonconformance> recentNcrs = ncrMapper.selectList(new LambdaQueryWrapper<QmNonconformance>()
                .notIn(QmNonconformance::getNcrStatus, QmsStatus.NcrStatus.CLOSED, QmsStatus.NcrStatus.CANCELLED)
                .orderByDesc(QmNonconformance::getReportedAt)
                .last("limit 8"));
        result.put("recentNcrs", recentNcrs);
        return result;
    }
}
