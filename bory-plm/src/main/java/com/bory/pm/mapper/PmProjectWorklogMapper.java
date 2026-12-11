package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmProjectWorklog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目实际工时明细 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmProjectWorklogMapper extends BaseMapper<PmProjectWorklog>
{
}
