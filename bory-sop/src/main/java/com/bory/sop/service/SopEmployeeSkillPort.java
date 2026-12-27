package com.bory.sop.service;

/**
 * 员工 SOP 资格查询端口（占位，铁律三/规格 §2 #13：资格权威在 prod_employee_skill，不重建）。
 * <p>SOP 培训表只是训练事实账；本端口由资格权威侧提供实现（装配层桥接），
 * bory-sop 不依赖 hrm/mes 模块，故一期只留接口不做默认实现。</p>
 */
public interface SopEmployeeSkillPort
{
    /**
     * 查询员工对某 SOP（或其编码）是否具备有效资格。
     *
     * @param employeeId 员工ID
     * @param sopId      SOP 主档ID
     * @return true=资格有效（权威口径含 valid_until 到点复检）
     */
    boolean isQualified(Long employeeId, Long sopId);
}
