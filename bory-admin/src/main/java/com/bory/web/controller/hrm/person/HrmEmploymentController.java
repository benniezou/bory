package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos;
import com.bory.hrm.person.service.IEmploymentService;

/**
 * 用工关系Controller（spec §4.2，E1~E4）。
 * <p>
 * 标准动作 list/query/add/edit + 专用动作 end（PUT /hrm/employment/end，置 ENDED 不物理删除）。
 * 公司归属由服务端上下文决定，用工编号由服务端按 EMPLOYMENT 序列取号；
 * 写操作操作人取登录态 getUserId()（Ruling L/U）。
 * 权限粒度：hrm:employment:list|query|add|edit|end。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employment")
public class HrmEmploymentController extends BaseController
{
    @Autowired
    private IEmploymentService employmentService;

    @PreAuthorize("@ss.hasPermi('hrm:employment:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployment query)
    {
        return getDataTable(employmentService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(employmentService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employment:add')")
    @Log(title = "用工关系", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmPersonDtos.EmploymentSaveDTO dto)
    {
        return success(employmentService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employment:edit')")
    @Log(title = "用工关系", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmPersonDtos.EmploymentSaveDTO dto)
    {
        return success(employmentService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employment:end')")
    @Log(title = "用工关系结束", businessType = BusinessType.UPDATE)
    @PutMapping("/end")
    public AjaxResult end(@Validated @RequestBody HrmPersonDtos.EmploymentEndDTO dto)
    {
        employmentService.endEmployment(dto.getEmploymentId(), dto.getEndDate(), dto.getReason(), getUserId());
        return success();
    }
}
