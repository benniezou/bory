package com.bory.material.service;

import java.util.Collection;

/**
 * 物料业务引用守卫（SPI）
 * <p>
 * 物料主数据删除、基本单位变更前，需要检查库存、采购、销售、生产等业务引用。
 * 引用查询分布在各业务模块（bory-erp / bory-mes），而 bory-plm 不反向依赖业务模块，
 * 因此由各业务模块实现本接口并注册为 Spring Bean，物料服务注入全部实现逐个询问。
 * 新增引用源只需新增一个实现，无需改动物料服务。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
public interface MaterialReferenceGuard
{
    /**
     * 检查一组物料是否存在业务引用
     *
     * @param materialIds 待检查的物料 ID 集合
     * @return 存在引用时返回阻断原因（面向用户展示）；无引用返回 null
     */
    String blockingReason(Collection<Long> materialIds);
}
