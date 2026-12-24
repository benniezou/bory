package com.bory.hrm.person.service;

import com.bory.hrm.person.domain.EmployeeExtension;
import com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO;
import com.bory.hrm.person.dto.PersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.vo.EmployeeExtensionVo;

/**
 * 员工扩展资料服务（独立表 hr_employee_extension，一对一员工，不含 company_id）。
 * <p>
 * 员工主档与扩展资料分表存储但统一收口：员工建档/修改通过 saveForEmployee 在同一事务内
 * 落库扩展资料；独立接口仍可按员工读写。证件原文/HMAC 与银行账号不出出参 VO，
 * 出参只回显 idNoMasked / bankAccountMasked。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
public interface IEmployeeExtensionService
{
    /** 按员工ID读取扩展实体（未登记返回 null；仅服务层内部使用，含敏感原文）。 */
    EmployeeExtension getByEmployeeId(Long employeeId);

    /** 按员工ID读取脱敏扩展 VO（未登记返回 null）。 */
    EmployeeExtensionVo getVoByEmployeeId(Long employeeId);

    /** 独立保存扩展信息：按 dto.employeeId 新增或更新，员工不存在则拒绝。 */
    EmployeeExtension save(EmployeeExtensionSaveDTO dto, Long operatorId);

    /**
     * 随员工主档同事务保存扩展资料：合并主档顶层证件/国籍与嵌套 extension，
     * 证件号/银行账号为空时保留原值，其余字段全量覆写（null 清空）。
     */
    EmployeeExtension saveForEmployee(Long employeeId, EmployeeSaveDTO dto, Long operatorId);

    /** 员工删除时逻辑删除扩展行。 */
    void deleteByEmployeeId(Long employeeId, Long operatorId);
}
