package com.bory.web.controller.sop;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.bory.sop.controller.SopReadController;
import com.bory.sop.controller.SopStandardController;

/**
 * SOP 阅读签收员工侧只读权限契约守卫：
 * sop:read:ack 仅放行候选生效版本与当前生效版本内容快照，不扩展到管理端点；
 * 管理列表/历史快照权限也不得反向扩大到员工侧只读端点。
 */
class SopReadPermissionContractTest
{
    private static final String READ_ACK = "sop:read:ack";
    private static final String STANDARD_LIST = "sop:standard:list";
    private static final String STANDARD_VERSION = "sop:standard:version";

    @Test
    void readAckGetsMinimalEffectiveReadEndpoints()
    {
        allows(SopReadController.class, "standards", READ_ACK);
        allows(SopReadController.class, "content", READ_ACK);
        allows(SopReadController.class, "ack", READ_ACK);
        noPerm(SopReadController.class, READ_ACK, "records", "pending");
    }

    @Test
    void readEndpointsDoNotUseManagementOrSnapshotPermissions()
    {
        noPerm(SopReadController.class, STANDARD_LIST, "standards", "content");
        noPerm(SopReadController.class, STANDARD_VERSION, "standards", "content");
        noPerm(SopReadController.class, "sop:standard:edit", "standards", "content");
    }

    @Test
    void readAckDoesNotExpandStandardManagementOrHistoryEndpoints()
    {
        noPerm(SopStandardController.class, READ_ACK,
                "list", "detail", "versions", "versionDetail", "content", "reviews",
                "add", "edit", "changeStatus", "createVersion", "saveSteps", "saveMedias",
                "updateVersionAttrs", "submit", "review", "publish", "suspend", "resume", "retire");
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
