package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectStatusLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目状态履历表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectStatusLogMapper extends BaseMapper<ProjectStatusLog>
{
}
