package com.bory.eam.mapper;

import com.bory.eam.domain.vo.EamTrendPointVO;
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

    /** 故障类型分布（fault_type，未填归 OTHER） */
    List<Map<String, Object>> selectFaultTypeDistribution(@Param("beginTime") LocalDateTime beginTime);

    /** 车间维度统计：设备数/故障次数/停机分钟/维修中数 */
    List<Map<String, Object>> selectWorkshopStatistics(@Param("beginTime") LocalDateTime beginTime);

    /** 保养完成率（按计划月份；beginMonth 必填，yyyy-MM） */
    List<Map<String, Object>> selectMaintenanceCompletionByMonth(@Param("beginMonth") String beginMonth);

    /** 完工维修单停机分钟合计（beginTime 为空统计全量） */
    Long sumDowntimeMinutes(@Param("beginTime") LocalDateTime beginTime);

    /** 完工维修单数（beginTime 为空统计全量） */
    Integer countCompletedRepairs(@Param("beginTime") LocalDateTime beginTime);
}
