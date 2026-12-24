package com.bory.hrm.position.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.Position;

import org.apache.ibatis.annotations.Mapper;

/**
 * 岗位 Mapper。
 * <p>
 * 单表读写（分页/按ID/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成，
 * 不在 XML 里复制 MP 已覆盖的语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface PositionMapper extends BaseMapper<Position>
{
    /** 统计岗位被系统用户岗位关联（sys_user_post）引用的数量。 */
    long countUserPostByPositionId(Long positionId);

    long countEmployeeAssignmentByPositionId(Long positionId);
    long countPositionRelationByPositionId(Long positionId);
    long countOrgPositionByPositionId(Long positionId);
}
