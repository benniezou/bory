package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmProjectBomLink;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目唯一BOM关联表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmProjectBomLinkMapper extends BaseMapper<PmProjectBomLink>
{
}
