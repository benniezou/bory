package com.bory.hrm.position.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.position.domain.JobLevel;

import org.apache.ibatis.annotations.Mapper;

/**
 * 职级 Mapper。
 * <p>
 * 单表读写（分页/按ID/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成，
 * 不在 XML 里复制 MP 已覆盖的语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface JobLevelMapper extends BaseMapper<JobLevel>
{
    long countPositionReferences(@org.apache.ibatis.annotations.Param("levelId") Long levelId);
}
