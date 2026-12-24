package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectBudgetAllocation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目预算阶段及月度分配 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectBudgetAllocationMapper extends BaseMapper<ProjectBudgetAllocation>
{
}
