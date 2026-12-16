package com.bory.qms.statuslog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.statuslog.domain.StatusLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量业务状态变更审计日志 Mapper，对应数据库表 qm_status_log
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface StatusLogMapper extends BaseMapper<StatusLog>
{
}
