package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectTask;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目任务表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectTaskMapper extends BaseMapper<ProjectTask>
{
}
