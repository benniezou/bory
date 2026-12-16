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
import com.bory.hrm.person.domain.HrEmployeeAttachment;
import com.bory.hrm.person.dto.HrmAttachmentDtos;
import com.bory.hrm.person.service.IAttachmentService;

/**
 * 员工附件Controller（spec §4.2，标准五动作，仅元数据）。
 * <p>
 * V1 不深集成文件中心：上传走系统通用上传，本接口只登记/修改元数据；
 * edit 仅允许改文件名/密级/备注（路径/哈希不可改）；remove 为物理删除。
 * 写操作操作人取登录态 getUserId()（Ruling L/U）。
 * 权限粒度：hrm:employee-attachment:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-attachment")
public class HrmEmployeeAttachmentController extends BaseController
{
    @Autowired
    private IAttachmentService attachmentService;

    @PreAuthorize("@ss.hasPermi('hrm:employee-attachment:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrEmployeeAttachment query)
    {
        return getDataTable(attachmentService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-attachment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(attachmentService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-attachment:add')")
    @Log(title = "员工附件", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmAttachmentDtos.AttachmentSaveDTO dto)
    {
        return success(attachmentService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-attachment:edit')")
    @Log(title = "员工附件", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmAttachmentDtos.AttachmentUpdateDTO dto)
    {
        return success(attachmentService.update(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-attachment:remove')")
    @Log(title = "员工附件", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        attachmentService.remove(id, getUserId());
        return success();
    }
}
