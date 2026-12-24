package com.bory.crm.common.support;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.crm.common.mapper.CrmDataScopeMapper;

/**
 * CRM 数据范围校验：单条访问与列表查询共用同一套角色数据范围口径。
 *
 * <p>CRM 的负责人字段保存的是 HRM 员工ID，而 HRM 主档不含登录账号列，SELF 范围无法解析出当前员工，
 * 统一按 fail-closed（不可见）处理，避免越权或误配可见性。</p>
 */
@Component
public class CrmDataScopeSupport
{
    private final CrmDataScopeMapper dataScopeMapper;

    public CrmDataScopeSupport(CrmDataScopeMapper dataScopeMapper)
    {
        this.dataScopeMapper = dataScopeMapper;
    }

    public void assertAccessible(Long companyId, Long deptId, Long ownerEmployeeId, String permission)
    {
        if (!canAccess(companyId, deptId, permission))
        {
            throw new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * 将列表数据范围 SQL 写入查询对象的 params.dataScope，供 Mapper XML 的 {@code ${q.params.dataScope}} 拼接。
     */
    public void applyListScope(BaseEntity query, String deptAlias, String permission)
    {
        if (query == null)
        {
            return;
        }
        query.getParams().put("dataScope", buildListScope(deptAlias, permission));
    }

    private String buildListScope(String deptAlias, String permission)
    {
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || loginUser.getUser() == null)
        {
            return " AND 1 = 0";
        }
        User user = loginUser.getUser();
        if (user.isAdmin())
        {
            return "";
        }
        List<Role> roles = user.getRoles();
        if (roles == null || roles.isEmpty())
        {
            return " AND 1 = 0";
        }
        Set<Long> customRoleIds = new LinkedHashSet<>();
        List<String> conditions = new ArrayList<>();
        boolean all = false;
        boolean hasSelf = false;
        for (Role role : roles)
        {
            if (role == null || UserConstants.ROLE_DISABLE.equals(role.getStatus())
                    || !matchesPermission(role, permission))
            {
                continue;
            }
            String scope = role.getDataScope();
            if (Constants.Dept.DATA_SCOPE_ALL.equals(scope))
            {
                all = true;
                break;
            }
            if (Constants.Dept.DATA_SCOPE_CUSTOM.equals(scope))
            {
                if (role.getRoleId() != null)
                {
                    customRoleIds.add(role.getRoleId());
                }
            }
            else if (Constants.Dept.DATA_SCOPE_DEPT.equals(scope))
            {
                if (user.getDeptId() != null)
                {
                    conditions.add(deptAlias + ".dept_id = " + user.getDeptId());
                }
            }
            else if (Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD.equals(scope))
            {
                if (user.getDeptId() != null)
                {
                    conditions.add(deptAlias + ".dept_id IN (SELECT c.descendant_id FROM hr_org_closure c "
                            + "INNER JOIN hr_org o ON o.id = c.descendant_id AND o.company_id = c.company_id "
                            + "WHERE c.ancestor_id = " + user.getDeptId() + " AND o.del_flag = '0')");
                }
            }
            else if (Constants.Dept.DATA_SCOPE_SELF.equals(scope))
            {
                hasSelf = true;
            }
        }
        if (all)
        {
            return "";
        }
        if (!customRoleIds.isEmpty())
        {
            conditions.add(deptAlias + ".dept_id IN (SELECT dept_id FROM sys_role_dept WHERE role_id IN ("
                    + joinIds(customRoleIds) + "))");
        }
        if (hasSelf && conditions.isEmpty())
        {
            return " AND 1 = 0";
        }
        if (conditions.isEmpty())
        {
            return " AND 1 = 0";
        }
        return " AND (" + String.join(" OR ", conditions) + ")";
    }

    private boolean canAccess(Long companyId, Long deptId, String permission)
    {
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || loginUser.getUser() == null)
        {
            return false;
        }
        User user = loginUser.getUser();
        if (user.isAdmin())
        {
            return true;
        }
        List<Role> roles = user.getRoles();
        if (roles == null || roles.isEmpty())
        {
            return false;
        }
        for (Role role : roles)
        {
            if (role == null || UserConstants.ROLE_DISABLE.equals(role.getStatus())
                    || !matchesPermission(role, permission))
            {
                continue;
            }
            String scope = role.getDataScope();
            if (Constants.Dept.DATA_SCOPE_ALL.equals(scope))
            {
                return true;
            }
            if (Constants.Dept.DATA_SCOPE_CUSTOM.equals(scope))
            {
                if (deptId != null && dataScopeMapper.countRoleDept(role.getRoleId(), deptId) > 0)
                {
                    return true;
                }
            }
            else if (Constants.Dept.DATA_SCOPE_DEPT.equals(scope))
            {
                if (deptId != null && deptId.equals(user.getDeptId()))
                {
                    return true;
                }
            }
            else if (Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD.equals(scope))
            {
                if (deptId != null && user.getDeptId() != null
                        && dataScopeMapper.countDescendantDept(user.getDeptId(), deptId, companyId) > 0)
                {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean matchesPermission(Role role, String permission)
    {
        if (permission == null || permission.isBlank())
        {
            return true;
        }
        Set<String> permissions = role.getPermissions();
        if (permissions == null || permissions.isEmpty())
        {
            return false;
        }
        return permissions.contains(permission) || permissions.contains(Constants.ALL_PERMISSION);
    }

    private String joinIds(Set<Long> ids)
    {
        StringBuilder sb = new StringBuilder();
        for (Long id : ids)
        {
            if (sb.length() > 0)
            {
                sb.append(',');
            }
            sb.append(id);
        }
        return sb.toString();
    }

    private LoginUser currentLoginUser()
    {
        try
        {
            return SecurityUtils.getLoginUser();
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }
}
