package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.TaskDeliverable;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目任务与交付物关系 Mapper
 *
 * @author bory
 * @date 2026-12-27
 */
@Mapper
public interface TaskDeliverableMapper extends BaseMapper<TaskDeliverable>
{
}
