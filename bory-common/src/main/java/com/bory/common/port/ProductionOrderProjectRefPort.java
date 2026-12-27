package com.bory.common.port;

/**
 * 生产工单项目归属只读端口（project_id 下沉方案 A，QMS 上游继承用）。
 * <p>
 * 消费方定义形状、提供方（bory-mes）适配实现：QMS 检验任务显式继承只认
 * productionOrderId 上游（PM-G67 裁定，不取 sourceId），禁止 QMS 直读
 * production_order Mapper/实体（MES→QMS 已有源码边，反向必须走端口）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface ProductionOrderProjectRefPort
{
    /**
     * 读取生产工单当前关联的项目ID（pm_project.id）。
     *
     * @param orderId 生产工单ID
     * @return 项目ID；工单不存在、已删除或未关联项目返回 null
     */
    Long findProjectIdByOrderId(Long orderId);
}
