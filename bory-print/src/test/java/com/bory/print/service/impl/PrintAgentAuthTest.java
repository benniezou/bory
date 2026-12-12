package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.print.config.PrintProperties;
import com.bory.print.domain.PrintAgent;
import com.bory.print.mapper.PrintAgentMapper;

/**
 * 打印代理通道鉴权单测（Q111 / BORY-12-0325）：
 * 通道显式开关默认关闭（即使令牌正确也 403，且不再查库）；
 * agentCode 由请求方自报，必须与令牌所属注册代理绑定一致，错配/未注册/令牌不符一律 403；
 * 代理吊销后同一令牌立即失效；重置发号后旧令牌失效。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class PrintAgentAuthTest
{
    private static final String AGENT_CODE = "agent1";

    private static final String TOKEN = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Mock
    private PrintAgentMapper printAgentMapper;

    @Spy
    private PrintProperties printProperties = new PrintProperties();

    @InjectMocks
    private PrintAgentServiceImpl service;

    private PrintAgent registered;

    @BeforeEach
    void setUp()
    {
        registered = new PrintAgent();
        registered.setId(1L);
        registered.setAgentCode(AGENT_CODE);
        registered.setAgentName("车间一号机");
        registered.setTokenHash(sha256Hex(TOKEN));
        registered.setStatus(PrintAgent.STATUS_NORMAL);
    }

    @Test
    void defaultChannelClosedRejectsEvenValidToken()
    {
        // 显式开关默认关闭：不查库直接 403
        assertEquals(false, printProperties.isAgentEnabled());
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.authenticate(AGENT_CODE, TOKEN));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
        assertTrue(e.getMessage().contains("未启用"), e.getMessage());
        verify(printAgentMapper, never()).selectOne(any());
    }

    @Test
    void bindingRejectsAgentCodeNotOwningToken()
    {
        printProperties.setAgentEnabled(true);
        // 持 agent1 的令牌自报 agent2（查询误命中他行/越权冒用），绑定校验必须拒绝
        when(printAgentMapper.selectOne(any())).thenReturn(registered);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.authenticate("agent2", TOKEN));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
    }

    @Test
    void bindingRejectsUnknownTokenAndUnregisteredCode()
    {
        printProperties.setAgentEnabled(true);
        when(printAgentMapper.selectOne(any())).thenReturn(registered);
        ServiceException wrongToken = assertThrows(ServiceException.class,
                () -> service.authenticate(AGENT_CODE, "deadbeef"));
        assertEquals(HttpStatus.FORBIDDEN, wrongToken.getCode());

        when(printAgentMapper.selectOne(any())).thenReturn(null);
        ServiceException unregistered = assertThrows(ServiceException.class,
                () -> service.authenticate("ghost", TOKEN));
        assertEquals(HttpStatus.FORBIDDEN, unregistered.getCode());
    }

    @Test
    void revokedAgentRejectedAfterRevocation()
    {
        printProperties.setAgentEnabled(true);
        when(printAgentMapper.selectOne(any())).thenReturn(registered);

        assertNotNull(service.authenticate(AGENT_CODE, TOKEN));

        registered.setStatus(PrintAgent.STATUS_REVOKED);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.authenticate(AGENT_CODE, TOKEN));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
        assertTrue(e.getMessage().contains("吊销"), e.getMessage());
    }

    @Test
    void resetTokenInvalidatesOldToken()
    {
        printProperties.setAgentEnabled(true);
        when(printAgentMapper.selectOne(any())).thenReturn(registered);
        when(printAgentMapper.selectById(1L)).thenReturn(registered);

        withSecurityUser(() -> {
            String fresh = service.resetToken(1L);
            assertTrue(!fresh.equals(TOKEN));
            verify(printAgentMapper).updateById(registered);
            // 库内摘要已换新，旧令牌不再匹配
            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.authenticate(AGENT_CODE, TOKEN));
            assertEquals(HttpStatus.FORBIDDEN, e.getCode());
            assertNotNull(service.authenticate(AGENT_CODE, fresh));
        });
    }

    private static void withSecurityUser(Runnable action)
    {
        try
        {
            org.springframework.security.authentication.UsernamePasswordAuthenticationToken auth =
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            login(), null);
            org.springframework.security.core.context.SecurityContextHolder.getContext()
                    .setAuthentication(auth);
            action.run();
        }
        finally
        {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    private static com.bory.common.core.domain.model.LoginUser login()
    {
        com.bory.common.core.domain.entity.SysUser user =
                new com.bory.common.core.domain.entity.SysUser();
        user.setUserName("admin");
        return new com.bory.common.core.domain.model.LoginUser(user, null);
    }

    private static String sha256Hex(String raw)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }
}
