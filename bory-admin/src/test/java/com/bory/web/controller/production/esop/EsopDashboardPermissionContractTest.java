package com.bory.web.controller.production.esop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * FE-08 看板权限契约守卫：看板页通过分页 total 计数读取匹配次数，
 * dashboard:query 必须能访问对应只读列表端点；写端点及其他详情/回放端点不得因该别名扩大授权。
 */
class EsopDashboardPermissionContractTest
{
    private static final String DASHBOARD_VIEW = "mes:esop:dashboard:view";
    private static final String DASHBOARD_QUERY = "mes:esop:dashboard:query";

    @Test
    void dashboardDataEndpointsKeepViewAndQuerySplit()
    {
        allows(MesEsopDashboardController.class, "summary", DASHBOARD_VIEW);
        noPerm(MesEsopDashboardController.class, "summary", DASHBOARD_QUERY);

        for (String m : new String[] { "executionMetrics", "executionTrend", "issueMetrics", "coverage" })
        {
            allows(MesEsopDashboardController.class, m, DASHBOARD_QUERY);
            noPerm(MesEsopDashboardController.class, m, DASHBOARD_VIEW);
        }
    }

    @Test
    void dashboardCountEndpointsAcceptQueryAlias()
    {
        allows(MesEsopExecutionController.class, "list", "mes:esop:execution:list", "mes:esop:replay:query", DASHBOARD_QUERY);
        allows(MesEsopMatchController.class, "history", "mes:esop:match:history", "mes:esop:replay:query", DASHBOARD_QUERY);
        allows(MesEsopIssueController.class, "list", "mes:esop:exception:list", "mes:esop:replay:query", DASHBOARD_QUERY);
    }

    @Test
    void dashboardQueryAliasDoesNotExpandOtherEndpoints()
    {
        noDashboardAlias(MesEsopExecutionController.class,
                "open", "submitStep", "authorizeStep", "finish", "suspend", "resume", "abort",
                "getInfo", "steps", "stepSubmits");
        noDashboardAlias(MesEsopEvidenceController.class, "register", "review", "voidEvidence", "listByExecution");
        noDashboardAlias(MesEsopMatchController.class,
                "test", "execute", "replay", "replayByBody", "explanation", "candidates", "snapshot", "detail");
        noDashboardAlias(MesEsopIssueController.class,
                "getInfo", "history", "resumeCheck", "add", "assign", "process", "review", "close", "reopen");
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

    private static void noPerm(Class<?> type, String methodName, String perm)
    {
        String expr = auth(type, methodName).value();
        assertFalse(expr.contains("'" + perm + "'"),
                type.getSimpleName() + "#" + methodName + " 不应包含权限 " + perm + "，实际=" + expr);
    }

    private static void noDashboardAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("dashboard"),
                    type.getSimpleName() + "#" + methodName + " 不应获得看板别名，实际=" + expr);
        }
    }
}
