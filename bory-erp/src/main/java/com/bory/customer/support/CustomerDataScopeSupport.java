package com.bory.customer.support;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.customer.domain.Customer;

/**
 * 客户数据范围支持：仅 salesperson 受限，只能访问本人负责或公海池客户；
 * 具备 sales_manager/admin 角色或超级管理员权限的用户保持全量。
 */
public final class CustomerDataScopeSupport
{
    private static final String ROLE_SALESPERSON = "salesperson";

    private static final String ROLE_SALES_MANAGER = "sales_manager";

    private static final String ROLE_ADMIN = "admin";

    private static final String POOL_PUBLIC = "0";

    private CustomerDataScopeSupport()
    {
    }

    public static boolean isRestricted()
    {
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || loginUser.getUser() == null)
        {
            return false;
        }
        User user = loginUser.getUser();
        if (user.isAdmin())
        {
            return false;
        }
        Set<String> permissions = loginUser.getPermissions();
        if (permissions != null && permissions.contains(Constants.ALL_PERMISSION))
        {
            return false;
        }
        List<Role> roles = user.getRoles();
        if (roles == null || roles.isEmpty())
        {
            return false;
        }
        boolean salesperson = false;
        for (Role role : roles)
        {
            if (role == null || UserConstants.ROLE_DISABLE.equals(role.getStatus()))
            {
                continue;
            }
            String roleKey = role.getRoleKey();
            if (ROLE_ADMIN.equals(roleKey) || ROLE_SALES_MANAGER.equals(roleKey))
            {
                return false;
            }
            if (ROLE_SALESPERSON.equals(roleKey))
            {
                salesperson = true;
            }
        }
        return salesperson;
    }

    public static void applyScope(LambdaQueryWrapper<Customer> wrapper)
    {
        if (wrapper == null || !isRestricted())
        {
            return;
        }
        Long userId = currentUserId();
        if (userId == null)
        {
            wrapper.apply("1 = 0");
            return;
        }
        wrapper.and(w -> w.eq(Customer::getOwnerUserId, userId)
                .or()
                .isNull(Customer::getOwnerUserId)
                .eq(Customer::getPoolStatus, POOL_PUBLIC));
    }

    public static void assertAccessible(Customer customer)
    {
        if (!isRestricted())
        {
            return;
        }
        Long userId = currentUserId();
        boolean allowed = customer != null
                && (Objects.equals(userId, customer.getOwnerUserId())
                || (customer.getOwnerUserId() == null && POOL_PUBLIC.equals(customer.getPoolStatus())));
        if (!allowed)
        {
            throw new ServiceException("无权访问该客户数据", HttpStatus.FORBIDDEN);
        }
    }

    private static Long currentUserId()
    {
        LoginUser loginUser = currentLoginUser();
        return loginUser == null ? null : loginUser.getUserId();
    }

    private static LoginUser currentLoginUser()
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
