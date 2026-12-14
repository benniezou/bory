package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeChange;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 人事异动 Mapper（hr_employee_change）。
 * <p>
 * 单表读写（分页/按ID/insert）由 MyBatis-Plus BaseMapper 完成；XML 承载三条语句：
 * selectByIdForUpdate（执行入口行锁，company_id 守卫 + FOR UPDATE 串行化并发执行）、
 * approve（条件更新 DRAFT/PENDING → APPROVED，rows!=1 即拒绝）与
 * markExecuted（Ruling X 五参含 company_id 守卫 + 状态 CAS：仅 PENDING/FAILED 可推进，
 * 回写 execute_status / execute_remark，推进 update_by/update_time，rows!=1 即并发已推进）。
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
     * 按ID取异动单并加行锁（execute 入口）：company_id 守卫跨公司单据，
     * FOR UPDATE 使并发执行（双击/重试）串行化，后到请求读到已推进状态后被预检拒绝。
     *
     * @param changeId  异动单ID
     * @param companyId 公司ID（跨公司 ID 不可见）
     * @return 异动单（含全部列）；不存在或非本公司返回 null
     */
    HrEmployeeChange selectByIdForUpdate(@Param("changeId") Long changeId,
            @Param("companyId") Long companyId);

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
     * 回写执行结果（Ruling X 五参 + 状态 CAS）：execute_status=#{status}（EXECUTED/FAILED）、
     * execute_remark=#{remark}（失败原因，服务层截断至 500 字，成功传 null）；
     * WHERE 带 execute_status ∈ {PENDING, FAILED} 条件——已执行（EXECUTED）的单据不可再推进，
     * 调用方以返回行数 !=1 判定并发已推进并回滚本次写入。
     *
     * @param changeId   异动单ID
     * @param companyId  公司ID（WHERE 守卫，防跨公司 id 命中）
     * @param status     执行状态（EXECUTED/FAILED）
     * @param remark     执行备注（失败原因，可 null）
     * @param operatorId 操作人（update_by）
     * @return 影响行数（!=1 即状态已被并发推进）
     */
    int markExecuted(@Param("changeId") Long changeId,
            @Param("companyId") Long companyId,
            @Param("status") String status,
            @Param("remark") String remark,
            @Param("operatorId") Long operatorId);
}
