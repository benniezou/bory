package com.bory.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.domain.CustomerChangeLog;

/**
 * 客户变更审计日志Mapper接口（库端触发器禁止 UPDATE / DELETE）
 *
 * @author bory
 * @date 2026-11-30
 */
public interface CustomerChangeLogMapper extends BaseMapper<CustomerChangeLog>
{
}
