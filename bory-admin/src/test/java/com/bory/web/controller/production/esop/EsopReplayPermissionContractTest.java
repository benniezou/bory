package com.bory.web.controller.production.esop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.sop.controller.SopStandardController;

/**
 * FE-07 权限契约守卫：菜单种子新增的按钮权限（replay:query / replay:simulate）必须能驱动对应后端端点；
 * 写端点不得因别名扩大授权，既有 v1 权限继续有效。
 */
class EsopReplayPermissionContractTest
{
    private static final String REPLAY_QUERY = "mes:esop:replay:query";
    private static final String REPLAY_SIMULATE = "mes:esop:replay:simulate";

    @Test
    void executionReadAliasesReplayQueryAndWritesStayIsolated() throws Exception
    {
        for (String m : new String[] { "getInfo", "list", "steps", "stepSubmits" })
        {
            allows(MesEsopExecutionController.class, m, "mes:esop:execution:list", REPLAY_QUERY);
        }
        noReplayAlias(MesEsopExecutionController.class,
                "open", "submitStep", "authorizeStep", "finish", "suspend", "resume", "abort");
    }

    @Test
    void evidenceReadAliasesReplayQueryAndWritesStayIsolated() throws Exception
    {
        allows(MesEsopEvidenceController.class, "listByExecution", "mes:esop:execution:list", REPLAY_QUERY);
        noReplayAlias(MesEsopEvidenceController.class, "register", "review", "voidEvidence");
    }

    @Test
    void matchReplayHistoryAndSimulationAliases()
    {
        allows(MesEsopMatchController.class, "test", "mes:esop:match:test", REPLAY_SIMULATE);
        allows(MesEsopMatchController.class, "execute", "mes:esop:match:execute");
        noReplayAlias(MesEsopMatchController.class, "execute");

        allows(MesEsopMatchController.class, "replay", "mes:esop:match:replay", REPLAY_QUERY);
        allows(MesEsopMatchController.class, "replayByBody", "mes:esop:match:replay", REPLAY_QUERY);
        for (String m : new String[] { "explanation", "candidates", "snapshot" })
        {
            allows(MesEsopMatchController.class, m, "mes:esop:match:query", "mes:esop:match:replay", REPLAY_QUERY);
        }
        allows(MesEsopMatchController.class, "detail", "mes:esop:match:query", REPLAY_QUERY);
        allows(MesEsopMatchController.class, "history", "mes:esop:match:history", REPLAY_QUERY);
    }

    @Test
    void issueReadAliasesReplayQueryAndWritesStayIsolated()
    {
        for (String m : new String[] { "list", "getInfo", "history" })
        {
            allows(MesEsopIssueController.class, m, "mes:esop:exception:list", REPLAY_QUERY);
        }
        noReplayAlias(MesEsopIssueController.class,
                "resumeCheck", "add", "assign", "process", "review", "close", "reopen");
    }

    @Test
    void sopVersionReadAliasesReplayQueryAndWritesStayIsolated()
    {
        allows(SopStandardController.class, "detail", "sop:standard:query", REPLAY_QUERY);
        allows(SopStandardController.class, "versionDetail", "sop:standard:query", REPLAY_QUERY);
        allows(SopStandardController.class, "content", "sop:standard:version", REPLAY_QUERY);
        noReplayAlias(SopStandardController.class,
                "list", "add", "edit", "changeStatus", "versions", "createVersion", "saveSteps", "saveMedias",
                "updateVersionAttrs", "submit", "review", "publish", "suspend", "resume", "retire", "reviews");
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

    private static void noReplayAlias(Class<?> type, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("replay"),
                    type.getSimpleName() + "#" + methodName + " 不应获得 FE-07 回放别名，实际=" + expr);
        }
    }
}
