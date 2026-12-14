package com.bory.hrm.position.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.HrOrgPosition;

import org.apache.ibatis.annotations.Mapper;

/**
 * 组织岗位编制 Mapper。
 * <p>
 * 单表读写（分页/按ID/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * uk_org_position(org_id, position_id, effective_start) 的并发唯一性由数据库兜底
 * （服务层不做 selectCount 预检，Ruling T）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrOrgPositionMapper extends BaseMapper<HrOrgPosition>
{
}
