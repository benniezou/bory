package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmProjectTaskDependency;
import org.apache.ibatis.annotations.Mapper;

/**
 * 任务依赖表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmProjectTaskDependencyMapper extends BaseMapper<PmProjectTaskDependency>
{
}
