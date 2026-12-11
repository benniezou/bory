package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.domain.SysLogininfor;
import com.bory.system.service.ISysLogininforService;

/**
 * 登录前置校验：口令/用户名长度超限须返回明确范围文案，不得与“用户不存在/密码错误”混淆。
 */
class SysLoginServiceTest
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
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new SysLoginService().loginPreCheck("admin", "x".repeat(32)));
        assertEquals("密码长度须在5到20个字符之间", ex.getMessage());
    }

    @Test
    void overLengthUsernameReportsExplicitRange()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> new SysLoginService().loginPreCheck("u".repeat(25), "valid1"));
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

    private static class NoopLogininforService implements ISysLogininforService
    {
        @Override
        public void insertLogininfor(SysLogininfor logininfor)
        {
        }

        @Override
        public List<SysLogininfor> selectLogininforList(SysLogininfor logininfor)
        {
            return List.of();
        }

        @Override
        public IPage<SysLogininfor> selectLogininforPage(IPage<SysLogininfor> page, SysLogininfor logininfor)
        {
            return null;
        }

        @Override
        public int deleteLogininforByIds(Long[] infoIds)
        {
            return 0;
        }

        @Override
        public void cleanLogininfor()
        {
        }
    }
}
