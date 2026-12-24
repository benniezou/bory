package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectBudgetChange;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目预算调整履历表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectBudgetChangeMapper extends BaseMapper<ProjectBudgetChange>
{
}
