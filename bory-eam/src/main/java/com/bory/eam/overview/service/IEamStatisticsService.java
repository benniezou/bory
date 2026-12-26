package com.bory.eam.overview.service;

import com.bory.eam.overview.domain.vo.EamDashboardSummaryVO;
import com.bory.eam.overview.domain.vo.EamStatisticsSummaryVO;
import java.time.LocalDate;

/**
 * 设备统计服务：工作台汇总与统计页汇总。
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IEamStatisticsService
{
    /**
     * 工作台汇总：状态分布、健康率、MTBF/MTTR、校准预警、逾期保养、近 6 月趋势、车间统计与待办。
     *
     * @return 工作台汇总数据
     */
    EamDashboardSummaryVO dashboardSummary();

    /**
     * 统计页汇总。
     *
     * @param beginDate 统计开始日期（为空默认近 12 个月）
     * @param endDate   统计结束日期（为空默认今天）
     * @return 统计汇总数据
     */
    EamStatisticsSummaryVO statisticsSummary(LocalDate beginDate, LocalDate endDate);
}
