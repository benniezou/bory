package com.bory.eam.overview.mapper;

import com.bory.eam.overview.domain.vo.EamTrendPointVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 设备统计聚合查询（工作台/统计页共用）。
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface EamStatisticsMapper
{
    /** 按状态统计设备数（status 为空统计总数） */
    Integer countEquipmentByStatus(@Param("status") String status);

    /** 设备总数 */
    Integer countEquipmentTotal();

    /** 近 N 月故障次数趋势（维修单按 create_time 归月；beginMonth 必填，yyyy-MM） */
    List<EamTrendPointVO> selectMonthlyFaultTrend(@Param("beginMonth") String beginMonth);

    /** 故障类型分布（fault_type，未填归 OTHER；区间边界均可为空） */
    List<Map<String, Object>> selectFaultTypeDistribution(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /** 车间维度统计：设备数/故障次数/停机分钟/维修中数（区间边界均可为空） */
    List<Map<String, Object>> selectWorkshopStatistics(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /** 保养完成率（按计划月份；beginMonth 必填 yyyy-MM，endMonth 可空） */
    List<Map<String, Object>> selectMaintenanceCompletionByMonth(@Param("beginMonth") String beginMonth,
            @Param("endMonth") String endMonth);

    /** 完工维修单停机分钟合计（区间边界均可为空） */
    Long sumDowntimeMinutes(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /** 完工维修单数（区间边界均可为空；MTTR/MTBF 分母） */
    Integer countCompletedRepairs(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /** 区间内全部维修单数（按报修时间 create_time；区间边界均可为空） */
    Integer countRepairs(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);
}
