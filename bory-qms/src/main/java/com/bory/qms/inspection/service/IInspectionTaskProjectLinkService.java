package com.bory.qms.inspection.service;

/**
 * 检验任务项目关联服务（project_id 下沉方案 A，QMS 域）。
 * <p>
 * 准入矩阵与 MES 同型（pm-spec §4.3）：DRAFT/ACTIVE 可补关联/改关联/清空（原因必填），
 * ON_HOLD 仅补关联需例外授权审批单号，CANCELLED/CLOSED 拒绝；变更一律
 * {@code UPDATE ... WHERE id=? AND project_id=原值} CAS（任务表无 version 列，A04 LK13），
 * 留痕经 {@code ProjectLinkChangeRecorder} 端口落 bus_project_link_change。
 * 继承只认 productionOrderId 上游（PM-G67，不取 sourceId），且仅在显式入口
 * {@link #inheritFromProductionOrder} 触发写库。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IInspectionTaskProjectLinkService
{
    /**
     * 后台补关联 / 改关联（NULL→A 为 BIND，A→B 为 REBIND）。
     *
     * @return 实际发生的变更类型（BIND/REBIND）
     */
    String changeProject(Long taskId, Long newProjectId, String changeReason, String approvalNo, String operator);

    /**
     * 清空项目关联（A→NULL，UNBIND）。
     */
    void unbindProject(Long taskId, String changeReason, String operator);

    /**
     * 显式继承上游生产工单的项目关联（唯一允许 SYSTEM 落 QMS 关联的入口）。
     *
     * @return 实际发生的变更类型（当前无关联为 BIND，已有关联不同值为 REBIND）
     */
    String inheritFromProductionOrder(Long taskId, String changeReason, String operator);
}
