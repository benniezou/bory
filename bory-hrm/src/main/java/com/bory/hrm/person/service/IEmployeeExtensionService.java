package com.bory.hrm.person.service;

import com.bory.hrm.person.domain.HrEmployeeExtension;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeExtensionSaveDTO;

/**
 * 员工扩展信息服务（hr_employee_extension，uk_employee_extension(employee_id)）。
 * <p>
 * 一员工至多一行扩展信息；保存按 employee_id upsert。公司归属统一来自 HrmCompanyContext，
 * 写路径操作人必填（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IEmployeeExtensionService
{
    /** 按员工ID取扩展信息（校验公司归属），不存在返回 null。 */
    HrEmployeeExtension getByEmployeeId(Long employeeId);

    /** 保存扩展信息：按 employee_id 存在则稀疏更新，不存在则插入。 */
    HrEmployeeExtension save(EmployeeExtensionSaveDTO dto, Long operatorId);
}
