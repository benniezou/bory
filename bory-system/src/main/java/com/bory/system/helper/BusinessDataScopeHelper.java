package com.bory.system.helper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.mapper.SysDeptMapper;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 业务单据数据范围：把系统角色的 data_scope 落到业务表（无 dept_id 的单据按归属人所在部门）。
 * <p>管理员或任一启用角色为全部数据权限时不受限；其余账号只可见本人/本部门范围，
 * 解析结果为空时按失败关闭处理，列表返回 0 条、详情返回 403。</p>
 *
 * @author bory
 */
@Component
public class BusinessDataScopeHelper
{
    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysDeptService deptService;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private SysDeptMapper deptMapper;

    public BusinessDataScope currentScope()
    {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        SysUser user = loginUser == null ? null : loginUser.getUser();
        if (user == null || user.getUserId() == null)
        {
            return BusinessDataScope.deny();
        }
        Long userId = user.getUserId();
        if (SecurityUtils.isAdmin(userId))
        {
            return BusinessDataScope.allScope();
        }
        Set<Long> deptIds = new LinkedHashSet<>();
        List<Long> roleIds = roleService.selectRoleListByUserId(userId);
        if (roleIds != null)
        {
            for (Long roleId : roleIds)
            {
                SysRole role = roleService.selectRoleById(roleId);
                if (role == null || !UserConstants.ROLE_NORMAL.equals(role.getStatus()))
                {
                    continue;
                }
                String dataScope = role.getDataScope();
                if (Constants.Dept.DATA_SCOPE_ALL.equals(dataScope))
                {
                    return BusinessDataScope.allScope();
                }
                if (Constants.Dept.DATA_SCOPE_CUSTOM.equals(dataScope))
                {
                    List<Long> customDeptIds = deptService.selectDeptListByRoleId(roleId);
                    if (customDeptIds != null)
                    {
                        customDeptIds.stream().filter(java.util.Objects::nonNull).forEach(deptIds::add);
                    }
                }
                else if (Constants.Dept.DATA_SCOPE_DEPT.equals(dataScope))
                {
                    addDept(deptIds, user.getDeptId());
                }
                else if (Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD.equals(dataScope))
                {
                    addDeptAndChildren(deptIds, user.getDeptId());
                }
            }
        }
        return new BusinessDataScope(false, userId, user.getUserName(), deptIds);
    }

    public boolean canAccessRecord(Long ownerUserId, String createBy, Long deptId)
    {
        BusinessDataScope scope = currentScope();
        return scope.isAll() || scope.isSelf(ownerUserId, createBy) || scope.includesDept(deptId);
    }

    /**
     * 无部门列的单据（如采购订单）：按采购员/创建人所在部门判定。
     */
    public boolean canAccessOwnedRecord(Long ownerUserId, String createBy)
    {
        BusinessDataScope scope = currentScope();
        if (scope.isAll() || scope.isSelf(ownerUserId, createBy))
        {
            return true;
        }
        if (scope.getDeptIds().isEmpty())
        {
            return false;
        }
        if (ownerUserId != null)
        {
            SysUser owner = userService.selectUserById(ownerUserId);
            if (owner != null && scope.includesDept(owner.getDeptId()))
            {
                return true;
            }
        }
        if (StringUtils.isNotEmpty(createBy))
        {
            SysUser creator = userService.selectUserByUserName(createBy);
            if (creator != null && scope.includesDept(creator.getDeptId()))
            {
                return true;
            }
        }
        return false;
    }

    public void requireRecordAccess(Long ownerUserId, String createBy, Long deptId)
    {
        if (!canAccessRecord(ownerUserId, createBy, deptId))
        {
            throw new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN);
        }
    }

    public void requireOwnedRecordAccess(Long ownerUserId, String createBy)
    {
        if (!canAccessOwnedRecord(ownerUserId, createBy))
        {
            throw new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * 无部门列的单据列表范围：归属人本人、创建人本人，或归属人/创建人位于允许部门。
     */
    public <T> void applyOwnedScope(LambdaQueryWrapper<T> wrapper, SFunction<T, Long> ownerColumn,
                                    SFunction<T, String> createByColumn)
    {
        BusinessDataScope scope = currentScope();
        if (scope.isAll())
        {
            return;
        }
        if (scope.getUserId() == null)
        {
            wrapper.apply("1 = 0");
            return;
        }
        Long userId = scope.getUserId();
        String username = scope.getUsername();
        String deptIdCsv = scope.deptIdCsv();
        wrapper.and(w ->
        {
            w.eq(ownerColumn, userId);
            if (StringUtils.isNotEmpty(username))
            {
                w.or().eq(createByColumn, username);
            }
            if (StringUtils.isNotEmpty(deptIdCsv))
            {
                w.or().inSql(ownerColumn,
                        "select user_id from sys_user where del_flag = '0' and dept_id in (" + deptIdCsv + ")");
                w.or().inSql(createByColumn,
                        "select user_name from sys_user where del_flag = '0' and dept_id in (" + deptIdCsv + ")");
            }
        });
    }

    /**
     * 带部门列的单据列表范围：使用部门/负责人本人/创建人本人。
     */
    public <T> void applyDeptScope(LambdaQueryWrapper<T> wrapper, SFunction<T, Long> deptColumn,
                                   SFunction<T, String> createByColumn, SFunction<T, Long> custodianColumn)
    {
        applyDeptScope(wrapper, currentScope(), deptColumn, createByColumn, custodianColumn);
    }

    /**
     * 同一请求内多次查询复用一份范围快照，避免重复解析角色。
     */
    public <T> void applyDeptScope(LambdaQueryWrapper<T> wrapper, BusinessDataScope scope,
                                   SFunction<T, Long> deptColumn, SFunction<T, String> createByColumn,
                                   SFunction<T, Long> custodianColumn)
    {
        if (scope.isAll())
        {
            return;
        }
        if (scope.getUserId() == null)
        {
            wrapper.apply("1 = 0");
            return;
        }
        Long userId = scope.getUserId();
        String username = scope.getUsername();
        Set<Long> deptIds = scope.getDeptIds();
        wrapper.and(w ->
        {
            w.eq(custodianColumn, userId);
            if (StringUtils.isNotEmpty(username))
            {
                w.or().eq(createByColumn, username);
            }
            if (!deptIds.isEmpty())
            {
                w.or().in(deptColumn, deptIds);
            }
        });
    }

    private void addDept(Set<Long> deptIds, Long deptId)
    {
        if (deptId != null)
        {
            deptIds.add(deptId);
        }
    }

    private void addDeptAndChildren(Set<Long> deptIds, Long deptId)
    {
        addDept(deptIds, deptId);
        if (deptId == null)
        {
            return;
        }
        List<SysDept> children = deptMapper.selectChildrenDeptById(deptId);
        if (children == null)
        {
            return;
        }
        for (SysDept child : children)
        {
            if (child == null || child.getDeptId() == null)
            {
                continue;
            }
            if ("2".equals(child.getDelFlag()))
            {
                continue;
            }
            deptIds.add(child.getDeptId());
        }
    }
}
