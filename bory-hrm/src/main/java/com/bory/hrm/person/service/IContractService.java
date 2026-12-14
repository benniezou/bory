package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeContract;
import com.bory.hrm.person.dto.HrmContractDtos.ContractSaveDTO;
import com.bory.hrm.person.dto.HrmContractDtos.ContractUpdateDTO;

/**
 * 劳动合同服务（spec §4.2 hr_employee_contract）。
 * <p>
 * create 校验顺序：员工存在+本公司 → 用工关系存在+本公司+ACTIVE+员工匹配 →
 * 状态白名单（DDL 无 CHECK，口径 {DRAFT, SIGNED, ACTIVE, EXPIRED, TERMINATED}）→
 * 日期合法（end_date 有则 ≥ start_date）→ 取号 "HT"+雪花ID 落库（默认 DRAFT，提醒天数默认 30）。
 * update 冻结 employeeId/employmentId/contractNo/contractType，可改日期/状态/签署方/提醒天数/
 * 终止信息，以带 id+company_id 条件的稀疏更新落库（rows!=1 即拒绝）。
 * remove 逻辑删除（del_flag=2）并落审计，不物理删除。
 * create/update/remove 均以 Long operatorId 为末参（Ruling U/L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IContractService
{
    /** 合同分页（本公司 + 可选 employeeId/employmentId/contractStatus/contractType/endDate 精确）。 */
    Page<HrEmployeeContract> selectPage(Page<HrEmployeeContract> page, HrEmployeeContract query);

    /** 合同详情（校验公司归属）。 */
    HrEmployeeContract getInfo(Long id);

    /** 新建合同（校验链 → 取号 → 落库，默认 DRAFT）。 */
    HrEmployeeContract create(ContractSaveDTO dto, Long operatorId);

    /** 修改合同（employeeId/employmentId/contractNo 冻结；稀疏条件更新 rows==1）。 */
    HrEmployeeContract update(ContractUpdateDTO dto, Long operatorId);

    /** 删除合同（逻辑删除 del_flag=2，带审计）。 */
    void remove(Long id, Long operatorId);
}
