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
import com.bory.hrm.person.dto.PersonDtos;
import com.bory.hrm.person.service.IEmployeeExtensionService;
import com.bory.hrm.person.vo.EmployeeExtensionVo;

/**
 * 员工扩展信息Controller（spec §5.3，独立表 hr_employee_extension 读写）。
 * <p>
 * 员工扩展资料独立存储、不含 company_id；GET 返回脱敏 EmployeeExtensionVo
 * （未登记返回 null），PUT 新增或更新同一员工扩展行（员工不存在时拒绝）。
 * 证件号/银行账号仅回显掩码，绝不返回原文或 HMAC。
 * 操作人取登录态 getUserId()。权限粒度：hrm:employee-extension:query|edit。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-extension")
public class EmployeeExtensionController extends BaseController
{
    @Autowired
    private IEmployeeExtensionService extensionService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-extension:query')")
    @GetMapping("/{employeeId}")
    public AjaxResult getInfo(@PathVariable Long employeeId)
    {
        return success(extensionService.getVoByEmployeeId(employeeId));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-extension:edit')")
    @Log(title = "员工扩展信息", businessType = BusinessType.UPDATE, excludeParamNames = {
            "idNo", "idNoEncrypted", "idNoHmac", "bankAccountEncrypted", "diseaseHistory", "healthStatus"
    }, isSaveResponseData = false)
    @PutMapping
    public AjaxResult save(@Validated @RequestBody PersonDtos.EmployeeExtensionSaveDTO dto)
    {
        return success(EmployeeExtensionVo.from(extensionService.save(dto, getUserId())));
    }
}
