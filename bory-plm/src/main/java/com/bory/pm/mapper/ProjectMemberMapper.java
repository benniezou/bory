package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.ProjectMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目成员表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface ProjectMemberMapper extends BaseMapper<ProjectMember>
{
}
