package com.bory.web.controller.hrm.organization;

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
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.dto.HrmOrgDtos;
import com.bory.hrm.organization.service.IOrganizationService;

/**
 * 组织架构Controller（spec §5.1）。
 * <p>
 * 公司归属由服务端上下文决定；结构变更一律携带前端持有的 structureVersion 做乐观锁，
 * 操作人取登录态 getUserId() 落审计（Ruling G）。
 * 权限粒度按 spec §293：list/query/add/edit/remove + move/disable/version/root。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/organization")
public class HrmOrganizationController extends BaseController
{
    @Autowired
    private IOrganizationService organizationService;

    @PreAuthorize("@ss.hasPermi('hrm:organization:list')")
    @GetMapping("/list")
    public TableDataInfo list(HrOrg query)
    {
        return getDataTable(organizationService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:query')")
    @GetMapping("/tree")
    public AjaxResult tree()
    {
        return success(organizationService.listTree());
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:version')")
    @GetMapping("/version")
    public AjaxResult version()
    {
        return success(organizationService.currentVersion());
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(organizationService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:root')")
    @Log(title = "组织架构", businessType = BusinessType.INSERT)
    @PostMapping("/root")
    public AjaxResult createRoot()
    {
        return success(organizationService.createRoot(getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:add')")
    @Log(title = "组织架构", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HrmOrgDtos.OrgSaveDTO dto)
    {
        return success(organizationService.create(dto.toEntity(), dto.getStructureVersion(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:edit')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HrmOrgDtos.OrgSaveDTO dto)
    {
        return success(organizationService.update(dto.toEntity(), dto.getStructureVersion(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:move')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping("/move")
    public AjaxResult move(@RequestBody HrmOrgDtos.OrgMoveDTO dto)
    {
        organizationService.move(dto.getOrgId(), dto.getNewParentId(), dto.getStructureVersion(), getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:disable')")
    @Log(title = "组织架构", businessType = BusinessType.UPDATE)
    @PutMapping("/status")
    public AjaxResult changeStatus(@RequestBody HrmOrgDtos.OrgStatusDTO dto)
    {
        organizationService.changeStatus(dto.getOrgId(), dto.getStatus(), dto.getStructureVersion(), getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('hrm:organization:remove')")
    @Log(title = "组织架构", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        organizationService.delete(id, getUserId());
        return success();
    }
}
