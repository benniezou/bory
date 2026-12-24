package com.bory.customer.support;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.customer.domain.Customer;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CustomerDataScopeTestSupport
{
    private CustomerDataScopeTestSupport()
    {
    }

    public static void login(long userId, String... roleKeys)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        List<Role> roles = Arrays.stream(roleKeys).map(key -> {
            Role role = new Role();
            role.setRoleKey(key);
            role.setStatus("0");
            return role;
        }).toList();
        user.setRoles(roles);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }

    public static void inject(Object target, String fieldName, Object value)
    {
        Class<?> type = target.getClass();
        while (type != null)
        {
            try
            {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            }
            catch (NoSuchFieldException ignored)
            {
                type = type.getSuperclass();
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("Field not found: " + fieldName);
    }

    public static Customer customer(Long id, Long ownerUserId, String poolStatus)
    {
        Customer customer = new Customer();
        customer.setId(id);
        customer.setCustomerCode("C" + id);
        customer.setCustomerName("客户" + id);
        customer.setOwnerUserId(ownerUserId);
        customer.setPoolStatus(poolStatus);
        return customer;
    }
}
