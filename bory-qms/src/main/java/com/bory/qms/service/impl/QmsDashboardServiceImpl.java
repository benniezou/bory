package com.bory.qms.service.impl;

import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.qms.capa.domain.Capa;
import com.bory.qms.capa.mapper.CapaMapper;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.Inspection.mapper.InspectionTaskMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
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
    private InspectionTaskMapper taskMapper;

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private QmQualityHoldMapper holdMapper;

    @Autowired
    private CapaMapper capaMapper;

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
        result.put("pendingTaskCount", taskMapper.selectCount(new LambdaQueryWrapper<InspectionTask>()
                .in(InspectionTask::getTaskStatus, QmsStatus.TaskStatus.PENDING, QmsStatus.TaskStatus.ASSIGNED)));
        result.put("inProgressTaskCount", taskMapper.selectCount(new LambdaQueryWrapper<InspectionTask>()
                .eq(InspectionTask::getTaskStatus, QmsStatus.TaskStatus.IN_PROGRESS)));
        result.put("completedTodayCount", taskMapper.selectCount(new LambdaQueryWrapper<InspectionTask>()
                .eq(InspectionTask::getTaskStatus, QmsStatus.TaskStatus.COMPLETED)
                .ge(InspectionTask::getCompletedAt, todayStart)));
        result.put("openNcrCount", ncrMapper.selectCount(new LambdaQueryWrapper<Nonconformance>()
                .notIn(Nonconformance::getNcrStatus, QmsStatus.NcrStatus.CLOSED, QmsStatus.NcrStatus.CANCELLED)));
        result.put("totalNcrCount", ncrMapper.selectCount(new LambdaQueryWrapper<>()));
        result.put("activeHoldCount", holdMapper.selectCount(new LambdaQueryWrapper<QmQualityHold>()
                .in(QmQualityHold::getHoldStatus, QmsStatus.HoldStatus.HELD, QmsStatus.HoldStatus.PARTIAL_RELEASE)));
        result.put("activeCapaCount", capaMapper.selectCount(new LambdaQueryWrapper<Capa>()
                .in(Capa::getCapaStatus, QmsStatus.CapaStatus.OPEN, QmsStatus.CapaStatus.ANALYZING,
                        QmsStatus.CapaStatus.ACTION, QmsStatus.CapaStatus.VERIFYING)));

        List<InspectionTask> urgentTasks = taskMapper.selectList(new LambdaQueryWrapper<InspectionTask>()
                .in(InspectionTask::getTaskStatus, QmsStatus.TaskStatus.PENDING, QmsStatus.TaskStatus.ASSIGNED)
                .in(InspectionTask::getPriority, "HIGH", "URGENT")
                .orderByAsc(InspectionTask::getDueAt)
                .last("limit 8"));
        result.put("urgentTasks", urgentTasks);

        List<Nonconformance> recentNcrs = ncrMapper.selectList(new LambdaQueryWrapper<Nonconformance>()
                .notIn(Nonconformance::getNcrStatus, QmsStatus.NcrStatus.CLOSED, QmsStatus.NcrStatus.CANCELLED)
                .orderByDesc(Nonconformance::getReportedAt)
                .last("limit 8"));
        result.put("recentNcrs", recentNcrs);
        return result;
    }
}
