package com.bory.web.controller.system.access;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.Dept;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.framework.web.service.UserPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.domain.UserRole;
import com.bory.system.service.IDeptService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;

/**
 * 角色信息
 * 
 * @author bory
 */
@RestController
@RequestMapping("/system/role")
public class RoleController extends BaseController
{
    @Autowired
    private IRoleService roleService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private UserPermissionService permissionService;

    @Autowired
    private IUserService userService;

    @Autowired
    private IDeptService deptService;

    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @GetMapping("/list")
    public TableDataInfo list(Role role)
    {
        Page<Role> page = startPage();
        return getDataTable(roleService.selectRolePage(page, role));
    }

    /**
     * 角色下拉选项（只返回最小字段；sop:standard:list 为 SOP 页面选择器只读别名，不扩展到角色管理端点）
     */
    @PreAuthorize("@ss.hasPermi('system:role:list') or @ss.hasPermi('sop:standard:list')")
    @GetMapping("/options")
    public TableDataInfo options(
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "200") int pageSize)
    {
        int safePageNum = Math.max(1, pageNum);
        int safePageSize = Math.max(1, Math.min(pageSize, 500));
        IPage<Role> page = roleService.selectRolePage(new Page<>(safePageNum, safePageSize), new Role());
        List<RoleOption> rows = page.getRecords().stream().map(RoleOption::from).toList();
        TableDataInfo table = new TableDataInfo(rows, page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    /** 角色下拉最小字段集（不返回数据范围/菜单树/审计字段）。 */
    public static class RoleOption
    {
        private final Long roleId;
        private final String roleKey;
        private final String roleName;

        private RoleOption(Long roleId, String roleKey, String roleName)
        {
            this.roleId = roleId;
            this.roleKey = roleKey;
            this.roleName = roleName;
        }

        static RoleOption from(Role role)
        {
            return new RoleOption(role.getRoleId(), role.getRoleKey(), role.getRoleName());
        }

        public Long getRoleId()
        {
            return roleId;
        }

        public String getRoleKey()
        {
            return roleKey;
        }

        public String getRoleName()
        {
            return roleName;
        }
    }

    @Log(title = "角色管理", businessType = BusinessType.EXPORT)
    @PreAuthorize("@ss.hasPermi('system:role:export')")
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Role role)
    {
        List<Role> list = roleService.selectRoleList(role);
        ExcelUtil<Role> util = new ExcelUtil<Role>(Role.class);
        util.exportExcel(response, list, "角色数据");
    }

    /**
     * 根据角色编号获取详细信息
     */
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    @GetMapping(value = "/{roleId}")
    public AjaxResult getInfo(@PathVariable Long roleId)
    {
        roleService.checkRoleDataScope(roleId);
        return success(roleService.selectRoleById(roleId));
    }

    /**
     * 新增角色
     */
    @PreAuthorize("@ss.hasPermi('system:role:add')")
    @Log(title = "角色管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "角色正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Validated @RequestBody Role role)
    {
        if (!roleService.checkRoleNameUnique(role))
        {
            return error("新增角色'" + role.getRoleName() + "'失败，角色名称已存在");
        }
        else if (!roleService.checkRoleKeyUnique(role))
        {
            return error("新增角色'" + role.getRoleName() + "'失败，角色权限已存在");
        }
        role.setCreateBy(getUsername());
        return toAjax(roleService.insertRole(role));

    }

    /**
     * 修改保存角色
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody Role role)
    {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        if (!roleService.checkRoleNameUnique(role))
        {
            return error("修改角色'" + role.getRoleName() + "'失败，角色名称已存在");
        }
        else if (!roleService.checkRoleKeyUnique(role))
        {
            return error("修改角色'" + role.getRoleName() + "'失败，角色权限已存在");
        }
        role.setUpdateBy(getUsername());
        Role oldRole = roleService.selectRoleById(role.getRoleId());
        if (roleService.updateRole(role) > 0)
        {
            // 角色状态/标识缓存在会话中，变更后必须让持有者重新登录；仅菜单权限变化时可原位刷新
            boolean securityContextChanged = oldRole == null
                    || (role.getStatus() != null && !role.getStatus().equals(oldRole.getStatus()))
                    || (role.getRoleKey() != null && !role.getRoleKey().equals(oldRole.getRoleKey()));
            if (securityContextChanged)
            {
                tokenService.delLoginUsersByRoleId(role.getRoleId());
            }
            else
            {
                tokenService.refreshPermissionByRoleId(role.getRoleId(), permissionService);
            }
            return success();
        }
        return error("修改角色'" + role.getRoleName() + "'失败，请联系管理员");
    }

    /**
     * 修改保存数据权限
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @PutMapping("/dataScope")
    public AjaxResult dataScope(@RequestBody Role role)
    {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        int rows = roleService.authDataScope(role);
        if (rows > 0)
        {
            // 数据范围缓存在会话角色中，变更后必须让持有者重新登录才能生效
            tokenService.delLoginUsersByRoleId(role.getRoleId());
        }
        return toAjax(rows);
    }

    /**
     * 状态修改
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody Role role)
    {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        role.setUpdateBy(getUsername());
        int rows = roleService.updateRoleStatus(role);
        if (rows > 0)
        {
            tokenService.delLoginUsersByRoleId(role.getRoleId());
        }
        return toAjax(rows);
    }

    /**
     * 删除角色
     */
    @PreAuthorize("@ss.hasPermi('system:role:remove')")
    @Log(title = "角色管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{roleIds}")
    public AjaxResult remove(@PathVariable Long[] roleIds)
    {
        return toAjax(roleService.deleteRoleByIds(roleIds));
    }

    /**
     * 获取角色选择框列表
     */
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    @GetMapping("/optionselect")
    public AjaxResult optionselect()
    {
        return success(roleService.selectRoleAll());
    }

    /**
     * 查询已分配用户角色列表
     */
    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @GetMapping("/authUser/allocatedList")
    public TableDataInfo allocatedList(User user)
    {
        Page<User> page = startPage();
        return getDataTable(userService.selectAllocatedPage(page, user));
    }

    /**
     * 查询未分配用户角色列表
     */
    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @GetMapping("/authUser/unallocatedList")
    public TableDataInfo unallocatedList(User user)
    {
        Page<User> page = startPage();
        return getDataTable(userService.selectUnallocatedPage(page, user));
    }

    /**
     * 取消授权用户
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @PutMapping("/authUser/cancel")
    public AjaxResult cancelAuthUser(@RequestBody UserRole userRole)
    {
        int rows = roleService.deleteAuthUser(userRole);
        if (rows > 0)
        {
            tokenService.delLoginUserByUserId(userRole.getUserId());
        }
        return toAjax(rows);
    }

    /**
     * 批量取消授权用户
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @PutMapping("/authUser/cancelAll")
    public AjaxResult cancelAuthUserAll(Long roleId, Long[] userIds)
    {
        int rows = roleService.deleteAuthUsers(roleId, userIds);
        if (rows > 0)
        {
            revokeUserSessions(userIds);
        }
        return toAjax(rows);
    }

    /**
     * 批量选择用户授权
     */
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @PutMapping("/authUser/selectAll")
    public AjaxResult selectAuthUserAll(Long roleId, Long[] userIds)
    {
        roleService.checkRoleDataScope(roleId);
        int rows = roleService.insertAuthUsers(roleId, userIds);
        if (rows > 0)
        {
            revokeUserSessions(userIds);
        }
        return toAjax(rows);
    }

    /**
     * 获取对应角色部门树列表
     */
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    @GetMapping(value = "/deptTree/{roleId}")
    public AjaxResult deptTree(@PathVariable("roleId") Long roleId)
    {
        AjaxResult ajax = AjaxResult.success();
        ajax.put("checkedKeys", deptService.selectDeptListByRoleId(roleId));
        ajax.put("depts", deptService.selectDeptTreeList(new Dept()));
        return ajax;
    }

    private void revokeUserSessions(Long[] userIds)
    {
        if (userIds == null)
        {
            return;
        }
        for (Long userId : userIds)
        {
            if (userId != null)
            {
                tokenService.delLoginUserByUserId(userId);
            }
        }
    }
}
