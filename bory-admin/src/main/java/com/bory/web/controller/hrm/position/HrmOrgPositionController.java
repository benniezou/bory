package com.bory.web.controller.hrm.position;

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
import com.bory.hrm.position.domain.HrOrgPosition;
import com.bory.hrm.position.dto.HrmPositionDtos;
import com.bory.hrm.position.service.IOrgPositionService;

/**
 * 组织岗位编制Controller（标准五动作）。
 * <p>
 * 公司归属由服务端上下文决定；编制唯一键 (org, position, effectiveStart) 由 DB 兜底，
 * update 时三列冻结（服务端沿用库中原值）。写操作操作人取登录态 getUserId() 落审计（Ruling L/U）。
 * 权限粒度：hrm:org-position:list|query|add|edit|remove。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/org-position")
public class HrmOrgPositionController extends BaseController
{
    @Autowired
    private IOrgPositionService orgPositionService;

    @PreAuthorize("@ss.hasPermi('hrm:org-position:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrOrgPosition query)
    {
        return getDataTable(orgPositionService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:org-position:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(orgPositionService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:org-position:add')")
    @Log(title = "组织编制", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmPositionDtos.OrgPositionSaveDTO dto)
    {
        return success(orgPositionService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:org-position:edit')")
    @Log(title = "组织编制", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmPositionDtos.OrgPositionSaveDTO dto)
    {
        return success(orgPositionService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:org-position:remove')")
    @Log(title = "组织编制", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        orgPositionService.remove(id, getUserId());
        return success();
    }
}
