package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * START-04-01：生产档启动守卫，阻止开发便利项（dev 档、接口文档、Druid 控制台、热部署）
 * 在生产档下被误开启。
 */
class ProductionConfigGuardTest
{
    @Test
    void nonProdProfileIsNotBlocked()
    {
        assertDoesNotThrow(() -> ProductionConfigGuard.validate(false, true, true, true, true, true, true));
    }

    @Test
    void prodWithDevProfileFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, true, false, false, false, false, false));

        assertTrue(ex.getMessage().contains("dev"), "异常信息应明确指出 dev 档冲突");
    }

    @Test
    void prodWithPublicDocsEnabledFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, false, true, false, false, false, false));

        assertTrue(ex.getMessage().contains("public-docs-enabled"));
    }

    @Test
    void prodWithDruidConsoleEnabledFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, false, false, true, false, false, false));

        assertTrue(ex.getMessage().contains("statViewServlet"));
    }

    @Test
    void prodWithDruidWebStatFilterEnabledFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, false, false, false, true, false, false));

        assertTrue(ex.getMessage().contains("webStatFilter.enabled"),
                "异常信息应明确指出 Druid Web 监控过滤器开关");
    }

    @Test
    void prodWithSpringdocEnabledFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, false, false, false, false, true, false));

        assertTrue(ex.getMessage().contains("springdoc"));
    }

    @Test
    void prodWithDevtoolsRestartEnabledFailsFast()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProductionConfigGuard.validate(true, false, false, false, false, false, true));

        assertTrue(ex.getMessage().contains("devtools"));
    }

    @Test
    void hardenedProdConfigPasses()
    {
        assertDoesNotThrow(() -> ProductionConfigGuard.validate(true, false, false, false, false, false, false));
    }
}
