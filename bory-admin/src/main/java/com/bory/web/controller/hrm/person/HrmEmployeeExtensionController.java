package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.hrm.person.dto.HrmPersonDtos;
import com.bory.hrm.person.service.IEmployeeExtensionService;

/**
 * 员工扩展信息Controller（spec §5.3，hr_employee_extension）。
 * <p>
 * 一员工至多一行（uk_employee_extension(employee_id)）：GET 查询不存在返回 null，
 * PUT 按 employee_id upsert。公司归属由服务端上下文决定，操作人取登录态 getUserId()。
 * 权限粒度：hrm:employee-extension:query|edit。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-extension")
public class HrmEmployeeExtensionController extends BaseController
{
    @Autowired
    private IEmployeeExtensionService extensionService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-extension:query')")
    @GetMapping("/{employeeId}")
    public AjaxResult getInfo(@PathVariable Long employeeId)
    {
        return success(extensionService.getByEmployeeId(employeeId));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-extension:edit')")
    @Log(title = "员工扩展信息", businessType = BusinessType.UPDATE, excludeParamNames = {"bankAccountEncrypted"}, isSaveResponseData = false)
    @PutMapping
    public AjaxResult save(@Validated @RequestBody HrmPersonDtos.EmployeeExtensionSaveDTO dto)
    {
        return success(extensionService.save(dto, getUserId()));
    }
}
