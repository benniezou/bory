package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.OperationResource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工序资源要求 Mapper（Q091 / BORY-12-0170）。
 * <p>
 * 单表读写走 MyBatis-Plus；跨表事实（工艺工序存在性、按工序批量取资源要求）
 * 写在 OperationResourceMapper.xml。mes_routing_operation 未建实体，
 * 存在性校验只取计数不落对象，避免为工艺域再造半张表。
 * </p>
 *
 * @author bory
 * @date 2026-12-31
 */
@Mapper
public interface OperationResourceMapper extends BaseMapper<OperationResource>
{
    /**
     * mes_routing_operation 中存在该工序ID的行数（工艺工序存在性守卫）。
     */
    long countRoutingOperation(@Param("routingOperationId") Long routingOperationId);

    /**
     * 按工艺工序批量取资源要求（派工/报工校验的读取入口）。
     */
    List<OperationResource> selectByRoutingOperationIds(@Param("routingOperationIds") List<Long> routingOperationIds);
}
