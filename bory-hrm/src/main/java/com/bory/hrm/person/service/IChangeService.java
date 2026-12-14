package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeChange;
import com.bory.hrm.person.dto.HrmPersonDtos.ChangeSaveDTO;

/**
 * 人事异动服务（spec §4.2 hr_employee_change，审批/执行双轨）。
 * <p>
 * change_type ∈ {TRANSFER, PROMOTION, DEMOTION, TERMINATION, OTHER}；
 * create 落 DRAFT + PENDING（change_no 服务端生成 "CH"+雪花ID）；
 * approve 以条件更新 DRAFT/PENDING → APPROVED（rows!=1 即「不可审批」）；
 * execute 仅 APPROVED + PENDING/FAILED 可执行（FAILED 可重试；入口 FOR UPDATE 行锁 +
 * markExecuted CAS 防并发双执行），执行语义：
 * <ul>
 *   <li>TRANSFER/PROMOTION/DEMOTION：解析 after_snapshot.assignment（startDate 必填且=生效日）→
 *       校验组织 ACTIVE + 本公司 → 校验用工关系 ACTIVE 且员工匹配 →
 *       PRIMARY 同期无其他 ACTIVE 主职 → closePrimary（end_date=生效日前一天，rows!=1 即拒绝）→
 *       写 before_snapshot（旧任职 JSON）→ 插入新任职（change_id 关联）</li>
 *   <li>TERMINATION：结束该员工 ACTIVE 用工关系（SET end_date=生效日，条件更新），不物理删除</li>
 *   <li>OTHER：仅记录快照</li>
 * </ul>
 * 失败口径：业务校验/快照异常 → execute_status=FAILED + execute_remark（截断 500），
 * 可重新发起；DB 级异常不捕获，整体回滚且状态停留 PENDING 以便重试。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IChangeService
{
    /** 异动分页（本公司 + 可选 employeeId/changeType/approvalStatus/executeStatus 精确）。 */
    Page<HrEmployeeChange> selectPage(Page<HrEmployeeChange> page, HrEmployeeChange query);

    /** 异动详情（校验公司归属）。 */
    HrEmployeeChange getInfo(Long id);

    /** 新建异动单（员工存在+本公司、类型白名单、生效日期必填，默认 DRAFT + PENDING）。 */
    HrEmployeeChange create(ChangeSaveDTO dto, Long operatorId);

    /** 审批通过：条件更新 DRAFT/PENDING → APPROVED，rows!=1 抛「异动单当前状态不可审批」。 */
    void approve(Long changeId, Long operatorId);

    /**
     * 执行异动：先全部校验、后写库；业务失败置 FAILED + remark（≤500），
     * DB 级异常不捕获（整体回滚、状态停留 PENDING 可重试）。
     */
    void execute(Long changeId, Long operatorId);
}
