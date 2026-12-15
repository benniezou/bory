package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.system.service.ISysUserService;

/**
 * 组织同步操作人解析与 hr_org 必填列豁免：无登录态按账号反查用户ID，查不到返回 null 由受控写入 fail-closed。
 */
class DispatchInfoOrgSyncOperatorTest
{
    @Test
    @DisplayName("有登录态时优先取当前登录用户ID，不查用户表")
    void resolveOperatorIdPrefersLoginUser() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        ISysUserService userService = mock(ISysUserService.class);
        setField(svc, "sysUserService", userService);
        DispatchInfo mapping = new DispatchInfo();
        mapping.setCreateBy("admin");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(77L);
            Object id = resolve(svc, "operator", mapping);
            assertEquals(77L, id);
        }
        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("无登录态(定时任务)时按执行人账号反查用户ID")
    void resolveOperatorIdFallsBackToOperatorUsername() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        ISysUserService userService = mock(ISysUserService.class);
        setField(svc, "sysUserService", userService);
        SysUser user = new SysUser();
        user.setUserId(88L);
        when(userService.selectUserByUserName("op")).thenReturn(user);
        DispatchInfo mapping = new DispatchInfo();
        mapping.setCreateBy("creator");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new RuntimeException("no login"));
            assertEquals(88L, resolve(svc, "op", mapping));
        }
    }

    @Test
    @DisplayName("执行人为空时回落配置创建人账号")
    void resolveOperatorIdFallsBackToMappingCreator() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        ISysUserService userService = mock(ISysUserService.class);
        setField(svc, "sysUserService", userService);
        SysUser user = new SysUser();
        user.setUserId(99L);
        when(userService.selectUserByUserName("creator")).thenReturn(user);
        DispatchInfo mapping = new DispatchInfo();
        mapping.setCreateBy("creator");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(null);
            assertEquals(99L, resolve(svc, null, mapping));
        }
    }

    @Test
    @DisplayName("无账号可反查、查无此人、用户服务缺失或查询异常时返回 null")
    void resolveOperatorIdReturnsNullWhenUnresolvable() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        ISysUserService userService = mock(ISysUserService.class);
        setField(svc, "sysUserService", userService);
        when(userService.selectUserByUserName(anyString())).thenReturn(null);
        when(userService.selectUserByUserName("boom")).thenThrow(new RuntimeException("db down"));
        DispatchInfo mapping = new DispatchInfo();
        mapping.setCreateBy(null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new RuntimeException("no login"));
            assertNull(resolve(svc, "ghost", mapping));
            assertNull(resolve(svc, "boom", mapping));
            assertNull(resolve(svc, null, mapping));
            assertNull(resolve(svc, "any", null));
        }

        DispatchInfoServiceImpl noService = new DispatchInfoServiceImpl();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenThrow(new RuntimeException("no login"));
            assertNull(resolve(noService, "op", mapping));
        }
    }

    @Test
    @DisplayName("目标表 hr_org 跳过通用目标必填列校验，不探测目标库元数据")
    void managedOrgSkipsRequiredColumnCheck() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        IDispatchSqlExecutorService sqlExecutor = mock(IDispatchSqlExecutorService.class);
        when(sqlExecutor.requiredInputColumns(any(), any(), any()))
                .thenThrow(new AssertionError("不应探测 hr_org 必填列"));
        setField(svc, "sqlExecutorService", sqlExecutor);

        DispatchInfo mapping = new DispatchInfo();
        mapping.setOperationType("INSERT");
        mapping.setTargetSourceName("DS-202611-00002");
        mapping.setTargetDatabase("aerps");
        mapping.setTargetTable("hr_org");
        mapping.setFieldRules("[{\"sourceField\":\"dept_id\",\"targetField\":\"id\",\"operationType\":\"NONE\"}]");

        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("missingTargetRequiredColumns", DispatchInfo.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> missing = (List<String>) m.invoke(svc, mapping);

        assertTrue(missing.isEmpty());
        verifyNoInteractions(sqlExecutor);
    }

    private static Object resolve(DispatchInfoServiceImpl svc, String operator, DispatchInfo mapping) throws Exception
    {
        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("resolveOperatorId", String.class, DispatchInfo.class);
        m.setAccessible(true);
        return m.invoke(svc, operator, mapping);
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
