package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.PmFileAccessLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目文件访问审计表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface PmFileAccessLogMapper extends BaseMapper<PmFileAccessLog>
{
}
