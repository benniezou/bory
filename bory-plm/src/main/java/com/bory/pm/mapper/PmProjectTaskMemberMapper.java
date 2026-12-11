package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmProjectTaskMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目任务多人共同责任及协作关系 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmProjectTaskMemberMapper extends BaseMapper<PmProjectTaskMember>
{
}
