package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.role.constants.RolePermissions;
import com.bory.gad.base.role.dto.RoleActionRequest;
import com.bory.gad.base.role.dto.RoleDataScopeRequest;
import com.bory.gad.base.role.dto.RolePermissionAssignRequest;
import com.bory.gad.base.role.dto.RoleQuery;
import com.bory.gad.base.role.dto.RoleUpsertRequest;
import com.bory.gad.base.role.service.IRoleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-01 行政角色与权限配置接口。
 *
 * <p>角色为全局定义（无公司列），companyId 仅用于审计与幂等归属：
 * 新增/修改从请求体取 companyId，状态动作与权限/数据范围配置从查询参数取 companyId。
 * 角色编码创建后不可修改；系统预置角色不可停用，仅允许修改角色名称与说明。
 */
@RestController
@RequestMapping("/gad/base/role")
public class GadRoleController extends BaseController {

    private final IRoleService roleService;

    public GadRoleController(IRoleService roleService) {
        this.roleService = roleService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(RoleQuery query) {
        return getDataTable(roleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(roleService.detail(id));
    }

    // ------------------------------------------------------------ 角色维护

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.ADD + "')")
    @Log(title = "GAD角色新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody RoleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(roleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.EDIT + "')")
    @Log(title = "GAD角色修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody RoleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        roleService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.ENABLE + "')")
    @Log(title = "GAD角色启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) RoleActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        roleService.enable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.DISABLE + "')")
    @Log(title = "GAD角色停用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) RoleActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        roleService.disable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 权限与数据范围

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.PERMISSION + "')")
    @Log(title = "GAD角色权限配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/permissions")
    public AjaxResult assignPermissions(@PathVariable("id") Long id,
                                        @RequestParam("companyId") Long companyId,
                                        @RequestBody RolePermissionAssignRequest request,
                                        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(roleService.assignPermissions(companyId, id, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + RolePermissions.SCOPE + "')")
    @Log(title = "GAD角色数据范围配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/data-scopes")
    public AjaxResult setDataScope(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody RoleDataScopeRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        roleService.setDataScope(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    private static String reasonOf(RoleActionRequest request) {
        return request == null ? null : request.getReason();
    }
}
