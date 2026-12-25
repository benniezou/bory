package com.bory.eam.mold.service;

/**
 * 下模完成后的保养检查钩子（design §5.2 第 8 步）
 * <p>
 * 下模事务提交后（afterCommit）按实现逐个触发，用于检查是否需要按
 * COUNTER/OUTPUT_QTY 生成保养工单（009 保养计划接入实现）。
 * 实现方抛出的异常只记日志，不影响已完成的下模结果；006 阶段不提供实现。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldMaintenanceHook
{
    /**
     * 下模提交后触发一次保养计划检查。
     *
     * @param moldId   模具ID
     * @param usageId  使用记录ID
     * @param operator 操作人用户名
     */
    void onUsageFinished(Long moldId, Long usageId, String operator);
}
