package com.bory.web.controller.production.esop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.web.controller.production.resource.ProdEmployeeController;

/**
 * FE-04 现场工作台人员契约守卫：作业员工下拉与资格回显按页面权限 mes:esop:execution:list
 * 可读；人员档案其他读端点与全部写端点不得因该别名扩大授权。
 */
class EsopExecutionEmployeePermissionContractTest
{
    private static final String EXECUTION_LIST = "mes:esop:execution:list";

    @Test
    void executionPageCanReadEnabledEmployeeOptionsAndSkills()
    {
        allows(ProdEmployeeController.class, "list", "production:employee:list", EXECUTION_LIST);
        allows(ProdEmployeeController.class, "skillList", "production:employee:query", EXECUTION_LIST);
    }

    @Test
    void executionListAliasDoesNotExpandOtherEmployeeEndpoints()
    {
        noExecutionAlias(ProdEmployeeController.class,
                "getInfo", "skills", "add", "edit", "remove", "addSkill", "editSkill", "removeSkill");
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

    private static void noExecutionAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("esop"),
                    type.getSimpleName() + "#" + methodName + " 不应获得 ESOP 别名，实际=" + expr);
        }
    }
}
