package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.config.JdbcGuardProperties;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.mapper.DispatchSourceColumnMapper;
import com.bory.dataproc.mapper.DispatchSourceMapper;
import com.bory.dataproc.mapper.DispatchSourceTableMapper;
import com.bory.dataproc.support.JdbcUrlGuard;
import com.bory.system.helper.UserInfoHelper;
import com.bory.system.service.IBusinessCodeService;

/**
 * DispatchSourceServiceImpl 单测：
 * Q032/BORY-12-0074 密码加密（新增/修改写密文，空密码保持原列不动）；
 * Q114/BORY-12-0329 JDBC 护栏接线（危险 URL 保存/测试被拒、useSSL=true、testConnection 限流）。
 */
@ExtendWith(MockitoExtension.class)
class DispatchSourceServiceImplTest
{
    private static final String TEST_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock
    private DispatchSourceMapper sysSourceMapper;
    @Mock
    private DispatchSourceTableMapper sysSourceTableMapper;
    @Mock
    private DispatchSourceColumnMapper sysSourceColumnMapper;
    @Mock
    private UserInfoHelper userInfoHelper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Spy
    private CredentialCipher credentialCipher = new CredentialCipher(TEST_KEY);
    /** Q114：真实护栏实例（默认配置：仅内网/环回 + 内置 scheme 清单 + 黑名单） */
    @Spy
    private JdbcUrlGuard jdbcUrlGuard = new JdbcUrlGuard(new JdbcGuardProperties());
    @Spy
    private JdbcGuardProperties jdbcGuardProperties = new JdbcGuardProperties();

    @InjectMocks
    private DispatchSourceServiceImpl service;

    private DispatchSource source(String password)
    {
        DispatchSource s = new DispatchSource();
        s.setName("测试库");
        s.setDbType("MYSQL");
        s.setHost("10.0.0.1");
        s.setPort(3306);
        s.setUserName("reader");
        s.setPassword(password);
        return s;
    }

    @Test
    @DisplayName("新增：密码 ENC: 密文落库，可还原且非明文")
    void insertEncryptsPassword()
    {
        when(businessCodeService.generate(any())).thenReturn("DS20260001");
        when(sysSourceMapper.selectCount(any())).thenReturn(0L);
        when(sysSourceMapper.insert(any(DispatchSource.class))).thenReturn(1);
        assertEquals(1, service.insertDispatchSource(source("pwd-12345678")));
        ArgumentCaptor<DispatchSource> captor = ArgumentCaptor.forClass(DispatchSource.class);
        verify(sysSourceMapper).insert(captor.capture());
        String stored = captor.getValue().getPassword();
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertEquals("pwd-12345678", credentialCipher.decryptCompat(stored));
    }

    @Test
    @DisplayName("修改：空密码不覆盖原列；提交新密码加密落库")
    void updateKeepsBlankAndEncryptsNew()
    {
        when(sysSourceMapper.updateById(any(DispatchSource.class))).thenReturn(1);

        DispatchSource blank = source("");
        blank.setId(9L);
        assertEquals(1, service.updateDispatchSource(blank));

        DispatchSource fresh = source("rotated-pwd");
        fresh.setId(9L);
        assertEquals(1, service.updateDispatchSource(fresh));

        ArgumentCaptor<DispatchSource> captor = ArgumentCaptor.forClass(DispatchSource.class);
        verify(sysSourceMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        assertNull(captor.getAllValues().get(0).getPassword());
        String stored = captor.getAllValues().get(1).getPassword();
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertEquals("rotated-pwd", credentialCipher.decryptCompat(stored));
    }

    // ---------- Q114/BORY-12-0329：JDBC 护栏接线 ----------

    @Test
    @DisplayName("新增：登记含危险参数的 jdbcUrl 被拒，不落库")
    void insertRejectsDangerousJdbcUrl()
    {
        when(businessCodeService.generate(any())).thenReturn("DS20260002");
        when(sysSourceMapper.selectCount(any())).thenReturn(0L);

        DispatchSource s = source("pwd");
        s.setJdbcUrl("jdbc:mysql://10.0.0.1:3306/db?autoDeserialize=true&queryInterceptors=com.evil.Evil");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertDispatchSource(s));
        assertTrue(ex.getMessage().contains("不被允许"));
        verify(sysSourceMapper, never()).insert(any(DispatchSource.class));
    }

    @Test
    @DisplayName("新增：jdbcUrl 主机在白名单外(公网)被拒")
    void insertRejectsHostOutsideWhitelist()
    {
        when(businessCodeService.generate(any())).thenReturn("DS20260003");
        when(sysSourceMapper.selectCount(any())).thenReturn(0L);

        DispatchSource s = source("pwd");
        s.setJdbcUrl("jdbc:mysql://203.0.113.9:3306/db");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertDispatchSource(s));
        assertTrue(ex.getMessage().contains("网络范围"));
        verify(sysSourceMapper, never()).insert(any(DispatchSource.class));
    }

    @Test
    @DisplayName("host/port 拼接路径：useSSL=true（Q114 由 false 收紧）")
    void buildJdbcUrlMysqlEnablesSsl() throws Exception
    {
        Method m = DispatchSourceServiceImpl.class.getDeclaredMethod("buildJdbcUrl", DispatchSource.class);
        m.setAccessible(true);
        String url = (String) m.invoke(service, source("pwd"));
        assertTrue(url.contains("useSSL=true"), url);
        assertFalse(url.contains("useSSL=false"), url);
        assertTrue(url.contains("connectionTimeZone=%2B08:00"), url);
    }

    @Test
    @DisplayName("测试连接：危险参数在到达 DriverManager 前即被拒")
    void testConnectionRejectsDangerousParamBeforeConnect()
    {
        DispatchSource s = source("pwd");
        s.setJdbcUrl("jdbc:mysql://10.0.0.1:3306/db?allowLoadLocalInfile=true");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.testConnection(s));
        assertTrue(ex.getMessage().contains("不被允许"));
    }

    @Test
    @DisplayName("测试连接：白名单外主机(公网)拒绝，不做实际建连")
    void testConnectionRejectsPublicHost()
    {
        DispatchSource s = source("pwd");
        s.setHost("8.8.8.8");
        s.setPort(3306);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.testConnection(s));
        assertTrue(ex.getMessage().contains("网络范围"));
    }

    @Test
    @DisplayName("测试连接：内网主机通过校验，进入建连阶段（失败也只报连接错误，非白名单拒绝）")
    void testConnectionAllowsInternalHostPastGuard()
    {
        DispatchSource s = source("pwd");
        s.setHost("127.0.0.1");
        s.setPort(3306);

        Map<String, Object> result = service.testConnection(s);
        // 本机 3306 是否有服务都不断言连通性，只断言护栏放行（否则消息会带"网络范围/清单"）
        assertEquals(Boolean.FALSE, result.get("success"));
        String message = String.valueOf(result.get("message"));
        assertFalse(message.contains("网络范围"), message);
        assertFalse(message.contains("清单"), message);
        assertTrue(message.startsWith("连接失败"), message);
    }

    @Test
    @DisplayName("测试连接：每用户每分钟限流，第 11 次请求被拒")
    void testConnectionRateLimitedPerUser()
    {
        DispatchSource s = new DispatchSource();
        s.setName("空类型"); // dbType 为空：护栏前早退，只消耗限流额度，不触网

        for (int i = 0; i < 10; i++)
        {
            Map<String, Object> result = service.testConnection(s);
            assertEquals(Boolean.FALSE, result.get("success"));
            assertEquals("请选择数据库类型", result.get("message"));
        }
        ServiceException ex = assertThrows(ServiceException.class, () -> service.testConnection(s));
        assertTrue(ex.getMessage().contains("过于频繁"));
    }
}
