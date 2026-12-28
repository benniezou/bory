package com.bory.web.controller.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.web.controller.system.access.RoleController;
import com.bory.web.controller.system.access.UserController;
import com.bory.web.controller.system.org.DeptController;

/**
 * 系统下拉选项只读端点权限契约守卫：
 * /system/user|dept|role/options 仅返回最小字段，允许业务页面只读别名；
 * 业务别名不得扩展到系统管理列表/详情/写端点，且 DTO 不得夹带敏感或管理字段。
 */
class SystemOptionPermissionContractTest
{
    private static final String SOP_LIST = "sop:standard:list";
    private static final String PRINT_ISSUE = "sop:print:issue";
    private static final String ISSUE_ADD = "mes:esop:exception:add";
    private static final String ISSUE_ASSIGN = "mes:esop:exception:assign";

    @Test
    void optionsEndpointsAllowOwnPermissionAndBusinessReadAliases()
    {
        allows(UserController.class, "options", "system:user:list", SOP_LIST, PRINT_ISSUE, ISSUE_ADD, ISSUE_ASSIGN);
        allows(DeptController.class, "options", "system:dept:list", SOP_LIST);
        allows(RoleController.class, "options", "system:role:list", SOP_LIST);
    }

    @Test
    void businessAliasesDoNotExpandSystemManagementEndpoints()
    {
        noAlias(UserController.class,
                "list", "export", "importData", "getInfo", "add", "edit", "remove",
                "resetPwd", "changeStatus", "authRole", "insertAuthRole", "deptTree");
        noAlias(DeptController.class,
                "list", "excludeChild", "getInfo", "add", "edit", "updateSort", "remove");
        noAlias(RoleController.class,
                "list", "optionselect", "export", "getInfo", "add", "edit", "dataScope", "changeStatus",
                "remove", "allocatedList", "unallocatedList", "cancelAuthUser", "cancelAuthUserAll",
                "selectAuthUserAll", "deptTree");
    }

    @Test
    void optionsPayloadsExposeMinimalFieldsOnly()
    {
        assertEquals(Set.of("userId", "userName", "cnName", "jobCode", "deptId"),
                fieldNames(UserController.UserOption.class), "UserOption 仅允许最小字段集");
        assertEquals(Set.of("deptId", "parentId", "deptName"),
                fieldNames(DeptController.DeptOption.class), "DeptOption 仅允许最小字段集");
        assertEquals(Set.of("roleId", "roleKey", "roleName"),
                fieldNames(RoleController.RoleOption.class), "RoleOption 仅允许最小字段集");
    }

    private static Set<String> fieldNames(Class<?> type)
    {
        return Arrays.stream(type.getDeclaredFields())
                .map(Field::getName)
                .filter(name -> !name.startsWith("$"))
                .collect(Collectors.toSet());
    }

    private static PreAuthorize auth(Class<?> type, String methodName)
    {
        for (Method method : type.getDeclaredMethods())
        {
            if (method.getName().equals(methodName))
            {
                PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
                assertNotNull(preAuthorize, type.getSimpleName() + "#" + methodName + " 缺少 @PreAuthorize");
                return preAuthorize;
            }
        }
        throw new AssertionError(type.getSimpleName() + "#" + methodName + " 不存在");
    }

    private static void allows(Class<?> type, String methodName, String... perms)
    {
        String expr = auth(type, methodName).value();
        for (String perm : perms)
        {
            assertTrue(expr.contains("'" + perm + "'"),
                    type.getSimpleName() + "#" + methodName + " 缺少权限 " + perm + "，实际=" + expr);
        }
    }

    private static void noAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            for (String alias : new String[] { SOP_LIST, PRINT_ISSUE, ISSUE_ADD, ISSUE_ASSIGN })
            {
                assertFalse(expr.contains("'" + alias + "'"),
                        type.getSimpleName() + "#" + methodName + " 不应获得业务别名 " + alias + "，实际=" + expr);
            }
        }
    }
}
