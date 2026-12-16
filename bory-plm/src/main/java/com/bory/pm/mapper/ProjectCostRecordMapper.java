package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectCostRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目实际成本记录表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectCostRecordMapper extends BaseMapper<ProjectCostRecord>
{
}
