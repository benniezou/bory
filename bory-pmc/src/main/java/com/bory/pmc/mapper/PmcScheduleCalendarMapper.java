package com.bory.pmc.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcScheduleCalendar;
import com.bory.pmc.domain.vo.PmcCalendarVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 工作日历 Mapper
 * <p>
 * 批量铺日历走 {@link #batchUpsert}：按唯一键 uk_pmc_calendar(site_id, calendar_date, shift_code, del_flag)
 * 冲突改（实测 SHOW INDEX 确认该键，班次参与唯一约束，即同一天不同班次可各自成行）。
 * 产能读取走 {@link #selectWorkCapacityBySiteDates} 一条聚合（同天多班次 WORK 相加，非 WORK 行打标），
 * 排程引擎与负荷视图共用。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcScheduleCalendarMapper extends BaseMapper<PmcScheduleCalendar>
{
    /**
     * 批量 upsert（单条 INSERT ... AS 行别名 ON DUPLICATE KEY UPDATE，MySQL 8.0.19+ 语法）。
     * 调用方需按 ≤500 行分片，id 由服务层 IdWorker 预生成；冲突时更新 day_type/capacity_qty 等，
     * capacity_qty=0 合法（该日该班次不排产）。
     */
    int batchUpsert(@Param("rows") List<PmcScheduleCalendar> rows);

    /**
     * 按车间×日期聚合 WORK 产能（同天多班次求和），restFlag=1 表示该日存在非 WORK 行（休息/节假日标记）。
     * siteIds 为空则统计区间内所有维护过日历的车间。
     */
    List<PmcCalendarVO.DayCapacity> selectWorkCapacityBySiteDates(@Param("siteIds") List<Long> siteIds,
            @Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /**
     * 删除日历行前清理同键（site_id + calendar_date + shift_code）的历史逻辑删除行，
     * 避免 uk_pmc_calendar 在 del_flag='2' 上互相冲突（删除→重建→再删除循环）
     */
    int purgeDeletedCalendarKeys(@Param("rows") List<PmcScheduleCalendar> rows);
}
