package com.bory.qms.statuslog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.statuslog.domain.QmsStatusLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量业务状态变更审计日志 Mapper，对应数据库表 qm_status_log
 *
 * 命名以 Qms 前缀区分，避免与 com.bory.common.support.mapper.StatusLogMapper 的默认 bean 名冲突
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmsStatusLogMapper extends BaseMapper<QmsStatusLog>
{
}
