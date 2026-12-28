package com.bory.web.controller.sop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.sop.controller.SopPolicyController;
import com.bory.sop.controller.SopStandardController;
import com.bory.web.controller.production.esop.MesEsopApplicabilityController;

/**
 * SOP 页面权限契约守卫：
 * 编辑/提交/打印按钮所需的最小只读别名必须可用，且不得扩展到写端点或其他只读端点。
 */
class SopPermissionAliasContractTest
{
    private static final String QUERY = "sop:standard:query";
    private static final String EDIT = "sop:standard:edit";
    private static final String SUBMIT = "sop:standard:submit";
    private static final String APPROVE = "sop:standard:approve";
    private static final String PRINT = "sop:print:issue";
    private static final String RULE_LIST = "mes:esop:rule:list";
    private static final String REPLAY_QUERY = "mes:esop:replay:query";

    @Test
    void sopEditSubmitAndPrintReadAliasesAreAvailable()
    {
        allows(SopStandardController.class, "list", "sop:standard:list", RULE_LIST, PRINT);
        allows(SopStandardController.class, "detail", QUERY, EDIT, RULE_LIST, REPLAY_QUERY);
        allows(SopStandardController.class, "versionDetail", QUERY, EDIT, APPROVE, REPLAY_QUERY);
        allows(SopPolicyController.class, "detail", QUERY, EDIT, SUBMIT);
        allows(MesEsopApplicabilityController.class, "listBySop", QUERY, EDIT, RULE_LIST);
    }

    @Test
    void readAliasesDoNotExpandSopWriteOrSnapshotEndpoints()
    {
        noPerm(SopStandardController.class, PRINT,
                "detail", "versions", "versionDetail", "content", "reviews", "add", "edit", "changeStatus",
                "createVersion", "saveSteps", "saveMedias", "updateVersionAttrs", "submit", "review",
                "publish", "suspend", "resume", "retire");
        noPerm(SopStandardController.class, EDIT,
                "list", "versions", "content", "reviews", "add", "createVersion", "submit", "review",
                "publish", "suspend", "resume", "retire");
        noPerm(SopStandardController.class, SUBMIT,
                "list", "detail", "versions", "versionDetail", "content", "reviews", "add", "edit",
                "changeStatus", "createVersion", "saveSteps", "saveMedias", "updateVersionAttrs",
                "review", "publish", "suspend", "resume", "retire");
        noPerm(SopPolicyController.class, SUBMIT, "add", "edit");
        noPerm(MesEsopApplicabilityController.class, SUBMIT, "listBySop");
        noPerm(MesEsopApplicabilityController.class, PRINT, "listBySop");
        noPerm(SopStandardController.class, APPROVE,
                "list", "detail", "versions", "content", "reviews", "add", "edit", "changeStatus",
                "createVersion", "saveSteps", "saveMedias", "updateVersionAttrs", "submit",
                "publish", "suspend", "resume", "retire");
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

    private static void noPerm(Class<?> type, String perm, String... methodNames)
    {
        for (String methodName : methodNames)
        {
            String expr = auth(type, methodName).value();
            assertFalse(expr.contains("'" + perm + "'"),
                    type.getSimpleName() + "#" + methodName + " 不应包含权限 " + perm + "，实际=" + expr);
        }
    }
}
