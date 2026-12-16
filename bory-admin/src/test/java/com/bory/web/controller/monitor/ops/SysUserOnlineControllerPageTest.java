package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.system.domain.SysUserOnline;
import com.bory.system.service.ISysUserOnlineService;

/**
 * P4-039：在线用户列表改 SCAN + 分页，无过滤时只反序列化当前页。
 */
class SysUserOnlineControllerPageTest
{
    private RedisCache redisCache;
    private ISysUserOnlineService userOnlineService;
    private SysUserOnlineController controller;

    @BeforeEach
    void setUp()
    {
        redisCache = mock(RedisCache.class);
        userOnlineService = mock(ISysUserOnlineService.class);
        controller = new SysUserOnlineController();
        ReflectionTestUtils.setField(controller, "redisCache", redisCache);
        ReflectionTestUtils.setField(controller, "userOnlineService", userOnlineService);
    }

    @Test
    @DisplayName("无过滤分页：SCAN 键空间，仅反序列化当前页")
    void listPaginatesWithoutDeserializingAllSessions()
    {
        stubKeys("login_tokens:1", "login_tokens:2", "login_tokens:3", "login_tokens:4", "login_tokens:5");
        stubLoginUsers();
        stubOnlineConversion();

        TableDataInfo table = controller.list(null, null, 2, 2);

        assertEquals(5, table.getTotal());
        List<SysUserOnline> rows = (List<SysUserOnline>) table.getRows();
        assertEquals(2, rows.size());
        assertEquals("login_tokens:3", rows.get(0).getTokenId());
        assertEquals("login_tokens:2", rows.get(1).getTokenId());
        verify(redisCache).scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*");
        verify(redisCache, never()).keys(anyString());
        verify(redisCache, times(2)).getCacheObject(anyString());
    }

    @Test
    @DisplayName("每页上限 100，非法页码回退首页")
    void listCapsPageSizeAndFallsBackOnIllegalPage()
    {
        stubKeys("login_tokens:1", "login_tokens:2", "login_tokens:3", "login_tokens:4", "login_tokens:5");
        stubLoginUsers();
        stubOnlineConversion();

        TableDataInfo table = controller.list(null, null, 0, 1000);

        assertEquals(5, table.getTotal());
        assertEquals(5, table.getRows().size());
        verify(redisCache, times(5)).getCacheObject(anyString());
    }

    @Test
    @DisplayName("带过滤条件时全量扫描后按页切片，total 为过滤命中数")
    void listFiltersThenPaginates()
    {
        stubKeys("login_tokens:1", "login_tokens:2", "login_tokens:3");
        stubLoginUsers();
        when(userOnlineService.selectOnlineByIpaddr(eq("10.0.0.1"), any(LoginUser.class)))
                .thenAnswer(invocation -> {
                    LoginUser user = invocation.getArgument(1);
                    if ("login_tokens:3".equals(user.getToken()))
                    {
                        SysUserOnline online = new SysUserOnline();
                        online.setTokenId(user.getToken());
                        return online;
                    }
                    return null;
                });

        TableDataInfo table = controller.list("10.0.0.1", null, 1, 10);

        assertEquals(1, table.getTotal());
        List<SysUserOnline> rows = (List<SysUserOnline>) table.getRows();
        assertEquals(1, rows.size());
        assertEquals("login_tokens:3", rows.get(0).getTokenId());
        verify(redisCache, never()).keys(anyString());
    }

    private void stubKeys(String... keys)
    {
        when(redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*")).thenReturn(List.of(keys));
    }

    private void stubLoginUsers()
    {
        when(redisCache.getCacheObject(anyString())).thenAnswer(invocation -> loginUser(invocation.getArgument(0)));
    }

    private void stubOnlineConversion()
    {
        when(userOnlineService.loginUserToUserOnline(any(LoginUser.class))).thenAnswer(invocation -> {
            LoginUser user = invocation.getArgument(0);
            SysUserOnline online = new SysUserOnline();
            online.setTokenId(user.getToken());
            return online;
        });
    }

    private LoginUser loginUser(String token)
    {
        LoginUser user = new LoginUser();
        user.setToken(token);
        user.setUser(new SysUser());
        return user;
    }

    @Test
    @DisplayName("分页响应保留成功码与消息")
    void listReturnsSuccessMetadata()
    {
        stubKeys();
        TableDataInfo table = controller.list(null, null, 1, 10);

        assertNotNull(table.getRows());
        assertEquals(200, table.getCode());
        assertEquals("查询成功", table.getMsg());
    }
}
