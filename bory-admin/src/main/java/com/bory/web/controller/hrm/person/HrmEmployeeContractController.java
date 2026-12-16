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
import com.bory.hrm.person.domain.HrEmployeeContract;
import com.bory.hrm.person.dto.HrmContractDtos;
import com.bory.hrm.person.service.IContractService;

/**
 * 劳动合同Controller（spec §4.2，标准五动作）。
 * <p>
 * 公司归属由服务端上下文决定，合同号服务端取号（"HT"+雪花ID）；
 * 写操作操作人取登录态 getUserId()（Ruling L/U）。
 * 权限粒度：hrm:employee-contract:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-contract")
public class HrmEmployeeContractController extends BaseController
{
    @Autowired
    private IContractService contractService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-contract:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeContract query)
    {
        return getDataTable(contractService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-contract:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(contractService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-contract:add')")
    @Log(title = "劳动合同", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmContractDtos.ContractSaveDTO dto)
    {
        return success(contractService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-contract:edit')")
    @Log(title = "劳动合同", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmContractDtos.ContractUpdateDTO dto)
    {
        return success(contractService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-contract:remove')")
    @Log(title = "劳动合同", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        contractService.remove(id, getUserId());
        return success();
    }
}
