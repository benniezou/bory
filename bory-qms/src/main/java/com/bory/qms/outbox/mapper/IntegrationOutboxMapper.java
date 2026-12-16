package com.bory.qms.outbox.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import org.apache.ibatis.annotations.Mapper;

/**
 * QMS与ERP跨模块事务事件发件箱 Mapper，对应数据库表 qm_integration_outbox
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface IntegrationOutboxMapper extends BaseMapper<IntegrationOutbox>
{
}
