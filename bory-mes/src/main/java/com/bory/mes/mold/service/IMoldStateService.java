package com.bory.mes.mold.service;

/**
 * 模具状态机服务（design §6.3：状态变更唯一入口）
 * <p>
 * 合法迁移表硬编码在实现类，任何状态变更都必须在事务内先锁模具行、校验迁移、
 * CAS 更新并写 mold_status_log。其他 Service 一律通过本接口改状态，
 * 禁止直接调用 MoldMapper.updateStatusCas。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldStateService
{
    /**
     * 变更模具状态。
     *
     * @param moldId     模具ID
     * @param target     目标状态
     * @param sourceType 来源：USAGE/MAINTENANCE/REPAIR/MANUAL
     * @param sourceId   来源单据ID（可空）
     * @param reason     变更原因（写状态日志）
     * @param operator   操作人用户名
     */
    void changeStatus(Long moldId, String target, String sourceType, Long sourceId, String reason, String operator);
}
