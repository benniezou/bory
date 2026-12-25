package com.bory.eam.mold.domain.vo;

/**
 * 生产工单快照（模具上模校验用只读投影）。
 * <p>
 * 模具并入资产模块后不再直接引用 bory-production 的实体，本记录只是端口
 * {@code IMoldProductionQueryPort} 的数据载体，字段按上模校验所需最小集定义。
 * </p>
 *
 * @param id 工单ID
 * @param moNo 工单号
 * @param moStatus 工单状态（字典 erp_mo_status）
 * @param productId 产出物料ID
 * @author bory
 * @date 2026-12-05
 */
public record MoldProductionOrderView(Long id, String moNo, String moStatus, Long productId)
{
}
