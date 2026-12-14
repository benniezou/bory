package com.bory.hrm.person.service;

import java.time.LocalDate;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.EmploymentSaveDTO;

/**
 * 用工关系服务（spec §4.2 hr_employment，E1~E4）。
 * <p>
 * create 校验顺序：员工存在且 ACTIVE（本公司）→ 类型/来源白名单 → AGENCY/PERSON 结算联动 →
 * 期间重叠（countOverlap，半开区间）→ EMPLOYMENT 序列取号 → 落库（status=ACTIVE）。
 * endEmployment 仅允许结束 ACTIVE 关系：置 ENDED + end_date + termination_reason，
 * 不做物理删除；状态只能经结束动作流转，update 不得把 ENDED 改回 ACTIVE。
 * getActiveEmployment 供计划 B（劳务计价/结算）消费：ACTIVE 且覆盖指定日期的用工关系。
 * create/update/endEmployment 均以 Long operatorId 为末参（Ruling U），
 * 操作人落 BIGINT 审计列（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IEmploymentService
{
    /** 用工关系分页（本公司 + 可选 employeeId/employmentType/sourceType/employmentStatus 精确）。 */
    Page<HrEmployment> selectPage(Page<HrEmployment> page, HrEmployment query);

    /** 用工关系详情（校验公司归属）。 */
    HrEmployment getInfo(Long id);

    /** 新建用工关系（员工/白名单/结算联动/期间重叠校验 → 取号 → 落库，默认 ACTIVE）。 */
    HrEmployment create(EmploymentSaveDTO dto, Long operatorId);

    /**
     * 修改用工关系：只允许改 startDate/endDate/settlementPartyType/settlementPartyId；
     * employeeId/employmentNo/employmentType/sourceType/providerId 冻结沿用库值；
     * 改日期时以 excludeId=自身 重跑期间重叠校验；状态不得经本方法变更。
     */
    HrEmployment update(EmploymentSaveDTO dto, Long operatorId);

    /**
     * 结束用工关系：仅 ACTIVE 可结束，endDate 必须晚于 startDate（零长度不允许）；
     * 置 ENDED + end_date + termination_reason（不物理删除），
     * 以带 employment_status='ACTIVE' 条件的更新原子迁移状态。
     */
    void endEmployment(Long employmentId, LocalDate endDate, String reason, Long operatorId);

    /**
     * 查指定日期生效的用工关系（ACTIVE 且 start_date ≤ date &lt; end_date，end_date=NULL 长期有效）。
     * 供计划 B 劳务计价/结算消费；无则返回 null。
     */
    HrEmployment getActiveEmployment(Long companyId, Long employeeId, LocalDate date);
}
