package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmFileRelation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目文件业务关联表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmFileRelationMapper extends BaseMapper<PmFileRelation>
{
}
