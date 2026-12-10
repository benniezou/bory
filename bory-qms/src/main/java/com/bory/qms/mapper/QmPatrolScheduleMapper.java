package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmPatrolSchedule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定时巡检排程实例 Mapper，对应数据库表 md_equipment_patrol_schedule
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmPatrolScheduleMapper extends BaseMapper<QmPatrolSchedule>
{
}
