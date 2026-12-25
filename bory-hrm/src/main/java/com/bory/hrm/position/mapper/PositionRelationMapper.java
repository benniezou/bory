package com.bory.hrm.position.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.PositionRelation;

import org.apache.ibatis.annotations.Mapper;

/**
 * 岗位上下级关系 Mapper。
 * <p>
 * 单表读写（分页/按ID/按岗位查询/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成，
 * 不在 XML 里复制 MP 已覆盖的语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@Mapper
public interface PositionRelationMapper extends BaseMapper<PositionRelation>
{
}
