package com.bory.dataproc.outbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

/**
 * 租户出网白名单 Mapper。
 *
 * <p>只有一条读取 SQL：策略在每次投递/执行时都要问「这个租户放开了哪些 host」，
 * 所以 {@code WHERE tenant_id=? AND status='0'} 必须走 (tenant_id, status) 前缀索引，
 * 且结果由服务层缓存 —— 每请求一次 DB 往返在出网链路上是纯浪费。
 *
 * @author bory
 */
public interface ApiOutboundAllowlistMapper extends BaseMapper<ApiOutboundAllowlist>
{
    /** 启用中的 host 模式（顺序稳定，便于缓存与排障对账） */
    @Select("SELECT host_pattern FROM api_outbound_allowlist"
            + " WHERE tenant_id = #{tenantId} AND status = '0'"
            + " ORDER BY host_pattern")
    List<String> selectEnabledPatterns(@Param("tenantId") String tenantId);

    /** 已登记租户清单（管理页筛选下拉，行数等于租户数，不需要分页） */
    @Select("SELECT DISTINCT tenant_id FROM api_outbound_allowlist ORDER BY tenant_id")
    List<String> selectDistinctTenants();

    /** 与任务表同一口径：审计时间取库时钟，多节点应用时钟会漂（见 api_outbound_gateway.sql 头注） */
    @Select("SELECT NOW(3)")
    Date selectDbNow();
}
