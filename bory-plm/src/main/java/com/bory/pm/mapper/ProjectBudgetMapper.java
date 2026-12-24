package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectBudget;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目预算主表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectBudgetMapper extends BaseMapper<ProjectBudget>
{
}
