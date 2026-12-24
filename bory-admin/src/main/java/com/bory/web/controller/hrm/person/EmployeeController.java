package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.dto.PersonDtos;
import com.bory.hrm.person.service.IEmployeeService;

/**
 * 员工统一身份主档Controller（spec §5.3）。
 * <p>
 * 员工主档全局唯一，工号由服务端按人员类别全局取号；出参一律 EmployeeVo（详情聚合
 * 主档 + 扩展资料，无账号字段、无 idNoHmac/证件原文，仅掩码——Ruling S/Q）。
 * 写操作操作人取登录态 getUserId()（Ruling L）。
 * 权限粒度：hrm:employee:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee")
public class EmployeeController extends BaseController
{
    @Autowired
    private IEmployeeService employeeService;

    @PreAuthorize("@ss.hasPermi('hrm:employee:list')")
    @GetMapping("/list")
    public TableDataInfo list(Employee query)
    {
        return getDataTable(employeeService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(employeeService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee:add')")
    @Log(title = "员工主档", businessType = BusinessType.INSERT, excludeParamNames = {
            "idNo", "idNoEncrypted", "idNoHmac", "bankAccountEncrypted", "diseaseHistory", "healthStatus"
    })
    @PostMapping
    public AjaxResult add(@Validated @RequestBody PersonDtos.EmployeeSaveDTO dto)
    {
        return success(employeeService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee:edit')")
    @Log(title = "员工主档", businessType = BusinessType.UPDATE, excludeParamNames = {
            "idNo", "idNoEncrypted", "idNoHmac", "bankAccountEncrypted", "diseaseHistory", "healthStatus"
    })
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody PersonDtos.EmployeeSaveDTO dto)
    {
        return success(employeeService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee:remove')")
    @Log(title = "员工主档", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        employeeService.remove(id, getUserId());
        return success();
    }
}
