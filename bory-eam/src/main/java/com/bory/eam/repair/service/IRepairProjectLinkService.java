package com.bory.eam.repair.service;

/**
 * 维修工单项目关联服务（project_id 下沉方案 A，EAM 域）。
 * <p>
 * EAM 的 sourceId 指点检记录、不是项目上游，故维修工单仅支持显式关联、无继承
 * （PM-G79）。准入矩阵与 CAS/留痕纪律同 MES/QMS：DRAFT/ACTIVE 可补关联/改关联/清空
 * （原因必填），ON_HOLD 仅补关联需例外授权审批单号，CANCELLED/CLOSED 拒绝；
 * md_equipment_repair 无 version 列，改指向用 project_id 等值 CAS，0 行即冲突（A04 LK13）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IRepairProjectLinkService
{
    /**
     * 后台补关联 / 改关联（NULL→A 为 BIND，A→B 为 REBIND）。
     *
     * @return 实际发生的变更类型（BIND/REBIND）
     */
    String changeProject(Long repairId, Long newProjectId, String changeReason, String approvalNo, String operator);

    /**
     * 清空项目关联（A→NULL，UNBIND）。
     */
    void unbindProject(Long repairId, String changeReason, String operator);
}
