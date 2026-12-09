package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmPatrolRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 生产定时巡检规则 Mapper，对应数据库表 md_equipment_patrol_rule
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmPatrolRuleMapper extends BaseMapper<QmPatrolRule>
{
}
