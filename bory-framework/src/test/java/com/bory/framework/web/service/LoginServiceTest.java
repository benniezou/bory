package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.domain.Logininfor;
import com.bory.system.service.IConfigService;
import com.bory.system.service.ILogininforService;
import com.bory.system.service.IUserService;

/**
 * 登录前置校验：口令/用户名长度超限须返回明确范围文案，不得与“用户不存在/密码错误”混淆。
 */
class LoginServiceTest
{
    private static ScheduledExecutorService executor;

    @BeforeAll
    static void initSpringUtils()
    {
        // StaticApplicationContext 会预置 messageSource 单例，这里用 GenericApplicationContext 自行装配
        GenericApplicationContext context = new GenericApplicationContext();
        executor = Executors.newSingleThreadScheduledExecutor();
        context.getBeanFactory().registerSingleton("scheduledExecutorService", executor);
        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasename("i18n/messages");
        messageSource.setDefaultEncoding("UTF-8");
        context.getBeanFactory().registerSingleton("messageSource", messageSource);
        context.getBeanFactory().registerSingleton("sysLogininforService", new NoopLogininforService());
        new SpringUtils().postProcessBeanFactory(context.getBeanFactory());
        // AsyncFactory.recordLogininfor 在调用期读取请求头，补一个最小请求上下文
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @AfterAll
    static void shutdown()
    {
        RequestContextHolder.resetRequestAttributes();
        executor.shutdownNow();
    }

    @Test
    void overLengthPasswordReportsExplicitRange()
    {
        LoginService service = preCheckService();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.loginPreCheck("admin", "x".repeat(33)));
        assertEquals("密码长度须在5到32个字符之间", ex.getMessage());
    }

    @Test
    void maxLengthPasswordPassesPreCheck()
    {
        LoginService service = preCheckService();
        assertDoesNotThrow(() -> service.loginPreCheck("admin", "x".repeat(PasswordPolicy.MAX_LENGTH)));
    }

    @Test
    void everyPasswordAcceptedByPasswordPolicyPassesPreCheck()
    {
        LoginService service = preCheckService();
        for (int length = PasswordPolicy.MIN_LENGTH; length <= PasswordPolicy.MAX_LENGTH; length++)
        {
            String password = "Ab1!" + "x".repeat(length - 4);
            assertNull(PasswordPolicy.check(password), "设置侧必须接受该长度: " + length);
            assertDoesNotThrow(() -> service.loginPreCheck("admin", password),
                    "设置侧允许的密码必须通过登录前置校验: length=" + length);
        }
    }

    @Test
    void legacyMinLengthPasswordStillPassesPreCheck()
    {
        LoginService service = preCheckService();
        assertDoesNotThrow(() -> service.loginPreCheck("admin", "abcde"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.loginPreCheck("admin", "abcd"));
        assertEquals("密码长度须在5到32个字符之间", ex.getMessage());
    }

    @Test
    void overLengthUsernameReportsExplicitRange()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new LoginService().loginPreCheck("u".repeat(25), "valid1"));
        assertEquals("用户名长度须在2到20个字符之间", ex.getMessage());
    }

    @Test
    void productionMessagesContainExplicitKeys() throws IOException
    {
        Path prod = Path.of("../bory-admin/src/main/resources/i18n/messages.properties");
        assertTrue(Files.exists(prod), "未找到生产 i18n 文件: " + prod.toAbsolutePath());
        // 键名是 ASCII，按 ISO-8859-1 解码可避开生产文件编码差异
        String text = new String(Files.readAllBytes(prod), StandardCharsets.ISO_8859_1);
        assertTrue(text.contains("user.password.length.invalid="), "生产 messages.properties 缺少 user.password.length.invalid");
        assertTrue(text.contains("user.username.length.invalid="), "生产 messages.properties 缺少 user.username.length.invalid");
    }

    @Test
    void successfulLoginErasesPasswordBeforeTokenCreation()
    {
        User user = new User();
        user.setUserId(2L);
        user.setUserName("tester");
        user.setPassword("$2a$10$abcdefghijklmnopqrstuv");

        LoginUser loginUser = new LoginUser(2L, 100L, user, Set.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        CapturingTokenService tokenService = new CapturingTokenService();

        LoginService service = new LoginService();
        ReflectionTestUtils.setField(service, "tokenService", tokenService);
        ReflectionTestUtils.setField(service, "authenticationManager", (AuthenticationManager) token -> authentication);
        ReflectionTestUtils.setField(service, "redisCache", new RedisCache());
        ReflectionTestUtils.setField(service, "userService", stub(IUserService.class));
        ReflectionTestUtils.setField(service, "configService", configServiceWithoutCaptcha());

        service.login("tester", "valid1", null, null);

        assertNull(tokenService.captured.getUser().getPassword(), "认证成功后应在写入令牌缓存前清除密码散列");
        assertEquals(2L, tokenService.captured.getUserId());
    }

    private static LoginService preCheckService()
    {
        LoginService service = new LoginService();
        ReflectionTestUtils.setField(service, "configService", configServiceWithoutCaptcha());
        return service;
    }

    private static IConfigService configServiceWithoutCaptcha()
    {
        return (IConfigService) Proxy.newProxyInstance(
                IConfigService.class.getClassLoader(),
                new Class<?>[] { IConfigService.class },
                (proxy, method, args) -> {
                    if ("selectCaptchaEnabled".equals(method.getName()))
                    {
                        return false;
                    }
                    if ("selectConfigByKey".equals(method.getName()))
                    {
                        return "";
                    }
                    return defaultReturnValue(method.getReturnType());
                });
    }

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type)
    {
        return (T) Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] { type },
                (proxy, method, args) -> defaultReturnValue(method.getReturnType()));
    }

    private static Object defaultReturnValue(Class<?> returnType)
    {
        if (returnType == boolean.class)
        {
            return false;
        }
        if (returnType == int.class)
        {
            return 0;
        }
        if (returnType == long.class)
        {
            return 0L;
        }
        if (returnType == double.class)
        {
            return 0D;
        }
        if (returnType == float.class)
        {
            return 0F;
        }
        if (returnType == short.class)
        {
            return (short) 0;
        }
        if (returnType == byte.class)
        {
            return (byte) 0;
        }
        if (returnType == char.class)
        {
            return (char) 0;
        }
        return null;
    }

    private static class CapturingTokenService extends TokenService
    {
        private LoginUser captured;

        @Override
        public String createToken(LoginUser loginUser)
        {
            this.captured = loginUser;
            return "token";
        }
    }

    private static class NoopLogininforService implements ILogininforService
    {
        @Override
        public void insertLogininfor(Logininfor logininfor)
        {
        }

        @Override
        public List<Logininfor> selectLogininforList(Logininfor logininfor)
        {
            return List.of();
        }

        @Override
        public IPage<Logininfor> selectLogininforPage(IPage<Logininfor> page, Logininfor logininfor)
        {
            return null;
        }

        @Override
        public int deleteLogininforByIds(Long[] infoIds)
        {
            return 0;
        }

        @Override
        public int cleanLogininfor(int retentionDays)
        {
            return 0;
        }
    }
}
