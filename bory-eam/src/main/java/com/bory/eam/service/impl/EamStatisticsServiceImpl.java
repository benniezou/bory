package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.vo.EamDashboardSummaryVO;
import com.bory.eam.domain.vo.EamStatisticsSummaryVO;
import com.bory.eam.domain.vo.EamTrendPointVO;
import com.bory.eam.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamCalibrationRecordMapper;
import com.bory.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.eam.mapper.EamStatisticsMapper;
import com.bory.eam.service.IEamCalibrationRecordService;
import com.bory.eam.service.IEamStatisticsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 设备统计服务实现：基于统计聚合 Mapper 组装工作台与统计页数据。
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class EamStatisticsServiceImpl implements IEamStatisticsService
{
    /** 趋势月数（工作台近 6 月） */
    private static final int TREND_MONTHS = 6;

    /** 校准临期窗口天数 */
    private static final int CALIBRATION_WARNING_DAYS = 30;

    /** 月份格式 */
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    @Autowired
    private EamStatisticsMapper statisticsMapper;

    @Autowired
    private AssetRepairRecordMapper repairRecordMapper;

    @Autowired
    private EamMaintenanceTaskMapper maintenanceTaskMapper;

    @Autowired
    private EamCalibrationRecordMapper calibrationRecordMapper;

    @Autowired
    private IEamCalibrationRecordService calibrationRecordService;

    @Override
    public EamDashboardSummaryVO dashboardSummary()
    {
        EamDashboardSummaryVO vo = new EamDashboardSummaryVO();
        int total = statisticsMapper.countEquipmentTotal();
        int running = statisticsMapper.countEquipmentByStatus("RUNNING");
        int standby = statisticsMapper.countEquipmentByStatus("STANDBY");
        int repairing = statisticsMapper.countEquipmentByStatus("REPAIRING");
        int maintenance = statisticsMapper.countEquipmentByStatus("MAINTENANCE");
        int scrapped = statisticsMapper.countEquipmentByStatus("SCRAPPED");
        vo.setTotal(total);
        vo.setRunning(running);
        vo.setStandby(standby);
        vo.setRepairing(repairing);
        vo.setMaintenance(maintenance);
        vo.setScrapped(scrapped);
        vo.setHealthyRate(rate(total - repairing - maintenance - scrapped, total));

        String beginMonth = LocalDate.now().minusMonths(TREND_MONTHS - 1).format(MONTH_FORMATTER);
        vo.setTrend(fillTrend(statisticsMapper.selectMonthlyFaultTrend(beginMonth), beginMonth, TREND_MONTHS));

        // MTTR：近 6 月已完结工单平均停机分钟；MTBF：以“统计期小时×在用设备数 - 停机/60”近似
        LocalDateTime begin = LocalDate.now().minusMonths(TREND_MONTHS - 1).withDayOfMonth(1).atStartOfDay();
        long downtime = statisticsMapper.sumDowntimeMinutes(begin);
        int completed = statisticsMapper.countCompletedRepairs(begin);
        vo.setMttrMinutes(divideOrZero(downtime, completed));
        long periodHours = Duration.between(begin, LocalDateTime.now()).toHours();
        long runningHours = Math.max(periodHours * running - downtime / 60, 0);
        vo.setMtbfHours(divideOrZero(runningHours, completed));

        LocalDate today = LocalDate.now();
        // 校准预警：next_cal_date <= 今天+30（含已过期）
        vo.setCalibrationWarning(calibrationRecordMapper.selectCount(new LambdaQueryWrapper<EamCalibrationRecord>()
                .le(EamCalibrationRecord::getNextCalDate, today.plusDays(CALIBRATION_WARNING_DAYS))).intValue());
        List<EamMaintenanceTask> overdue = maintenanceTaskMapper.selectList(new LambdaQueryWrapper<EamMaintenanceTask>()
                .lt(EamMaintenanceTask::getPlanDate, today)
                .ne(EamMaintenanceTask::getStatus, "COMPLETED")
                .orderByAsc(EamMaintenanceTask::getPlanDate)
                .last("LIMIT 10"));
        vo.setOverdueMaintenance(overdue.size());
        vo.setOverdueTasks(overdue);
        vo.setPendingRepairs(repairRecordMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .in(AssetRepairRecord::getRepairStatus, "PENDING", "REPAIRING")
                .orderByDesc(AssetRepairRecord::getGmtCreate)
                .last("LIMIT 10")));
        vo.setWorkshopStats(statisticsMapper.selectWorkshopStatistics(begin));
        return vo;
    }

    @Override
    public EamStatisticsSummaryVO statisticsSummary(LocalDate beginDate, LocalDate endDate)
    {
        LocalDate begin = beginDate != null ? beginDate : LocalDate.now().minusMonths(12);
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDateTime beginTime = begin.atStartOfDay();
        EamStatisticsSummaryVO vo = new EamStatisticsSummaryVO();
        int completed = statisticsMapper.countCompletedRepairs(beginTime);
        long downtime = statisticsMapper.sumDowntimeMinutes(beginTime);
        vo.setTotalFaults(completed);
        vo.setTotalDowntimeMinutes(downtime);
        vo.setMttrMinutes(divideOrZero(downtime, completed));
        int running = statisticsMapper.countEquipmentByStatus("RUNNING");
        long periodHours = Duration.between(beginTime, end.atTime(23, 59, 59)).toHours();
        vo.setMtbfHours(divideOrZero(Math.max(periodHours * running - downtime / 60, 0), completed));
        int total = statisticsMapper.countEquipmentTotal();
        vo.setHealthyRate(rate(running, total));
        vo.setFaultTypeDistribution(statisticsMapper.selectFaultTypeDistribution(beginTime));
        vo.setWorkshopStats(statisticsMapper.selectWorkshopStatistics(beginTime));
        vo.setMaintenanceCompletion(statisticsMapper.selectMaintenanceCompletionByMonth(begin.format(MONTH_FORMATTER)));

        // 校准到期分布：复用台账服务的状态口径（VALID/EXPIRING_SOON/EXPIRED）
        LocalDate today = LocalDate.now();
        Map<String, Integer> calDist = new LinkedHashMap<>();
        for (EamCalibrationRecord c : calibrationRecordMapper.selectList(null))
        {
            calDist.merge(calibrationRecordService.resolveStatus(c.getNextCalDate(), today), 1, Integer::sum);
        }
        vo.setCalibrationDistribution(calDist.entrySet().stream()
                .map(e -> Map.<String, Object>of("name", e.getKey(), "value", e.getValue()))
                .collect(Collectors.toList()));
        return vo;
    }

    /**
     * 百分比（保留 1 位小数），分母为 0 返回 0。
     */
    private BigDecimal rate(int numerator, int total)
    {
        return total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    /**
     * 除法（保留 1 位小数），分子非正或分母为 0 返回 0。
     */
    private BigDecimal divideOrZero(long numerator, long denominator)
    {
        return denominator == 0 || numerator <= 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    /**
     * 补齐连续月份趋势：缺失月份以 0 故障填充。
     */
    private List<EamTrendPointVO> fillTrend(List<EamTrendPointVO> raw, String beginMonth, int months)
    {
        Map<String, EamTrendPointVO> map = new HashMap<>();
        if (raw != null)
        {
            raw.forEach(p -> map.put(p.getMonth(), p));
        }
        List<EamTrendPointVO> filled = new ArrayList<>();
        LocalDate cursor = LocalDate.parse(beginMonth + "-01");
        for (int i = 0; i < months; i++)
        {
            String month = cursor.format(MONTH_FORMATTER);
            EamTrendPointVO point = map.getOrDefault(month, new EamTrendPointVO());
            if (point.getMonth() == null)
            {
                point.setMonth(month);
            }
            if (point.getFaultCount() == null)
            {
                point.setFaultCount(0);
            }
            filled.add(point);
            cursor = cursor.plusMonths(1);
        }
        return filled;
    }
}
