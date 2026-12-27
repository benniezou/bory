package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.TaskSopBinding;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目任务与SOP版本绑定 Mapper
 *
 * @author bory
 * @date 2026-12-27
 */
@Mapper
public interface TaskSopBindingMapper extends BaseMapper<TaskSopBinding>
{
}
