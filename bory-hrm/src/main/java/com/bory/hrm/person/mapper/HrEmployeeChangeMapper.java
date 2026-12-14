package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeChange;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 人事异动 Mapper（hr_employee_change）。
 * <p>
 * 单表读写（分页/按ID/insert）由 MyBatis-Plus BaseMapper 完成；XML 承载两条状态迁移：
 * approve（条件更新 DRAFT/PENDING → APPROVED，rows!=1 即拒绝）与
 * markExecuted（Ruling X 四参：回写 execute_status / execute_remark，推进 update_by/update_time）。
 * 该表<b>无 del_flag</b>（审计单不删除）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeChangeMapper extends BaseMapper<HrEmployeeChange>
{
    /**
     * 审批通过（条件迁移）：仅本公司且当前状态 ∈ {DRAFT, PENDING} 的单据可审批。
     *
     * @param changeId   异动单ID
     * @param companyId  公司ID（跨公司 ID 不可审批）
     * @param operatorId 审批人（approved_by / update_by）
     * @return 影响行数（!=1 即状态不可审批）
     */
    int approve(@Param("changeId") Long changeId,
            @Param("companyId") Long companyId,
            @Param("operatorId") Long operatorId);

    /**
     * 回写执行结果（Ruling X 四参）：execute_status ∈ {EXECUTED, FAILED}，
     * remark 为失败原因（服务层截断至 500 字），成功传 null。
     *
     * @param changeId   异动单ID
     * @param status     执行状态（EXECUTED/FAILED）
     * @param remark     执行备注（失败原因，可 null）
     * @param operatorId 操作人（update_by）
     */
    void markExecuted(@Param("changeId") Long changeId,
            @Param("status") String status,
            @Param("remark") String remark,
            @Param("operatorId") Long operatorId);
}
