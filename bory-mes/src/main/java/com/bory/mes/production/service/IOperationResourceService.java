package com.bory.mes.production.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.OperationResource;

/**
 * 工序资源要求服务（Q091 / BORY-12-0170）。
 * <p>
 * 工艺路线工序对设备/模具的需求配置维护入口：保存时校验工艺工序存在、
 * 资源主档存在且未报废，编码/名称按主档落快照。
 * </p>
 *
 * @author bory
 * @date 2026-12-31
 */
public interface IOperationResourceService
{
    /**
     * 分页查询（工序/类型/编码/名称过滤）。
     */
    IPage<OperationResource> selectOperationResourcePage(Page<OperationResource> page, OperationResource query);

    /**
     * 详情。
     */
    OperationResource selectOperationResourceById(Long id);

    /**
     * 按工艺工序批量取资源要求（派工/报工校验读取入口）。
     */
    List<OperationResource> selectByRoutingOperationIds(List<Long> routingOperationIds);

    /**
     * 新建资源要求：工序存在 + 主档存在且未报废 + 同工序同资源去重，快照服务端覆盖写入。
     */
    OperationResource createOperationResource(OperationResource resource, String operator);

    /**
     * 修改资源要求（工序/类型/资源主档可改，重新走守卫并刷新快照）。
     */
    void updateOperationResource(OperationResource resource, String operator);

    /**
     * 批量物理删除资源要求。
     */
    int deleteOperationResourceByIds(Long[] ids);
}
