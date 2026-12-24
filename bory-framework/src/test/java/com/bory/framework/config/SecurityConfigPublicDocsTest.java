package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * START-04-05：Swagger/Druid 控制台匿名放行必须受 bory.security.public-docs-enabled 控制，
 * 默认及生产档关闭，仅开发档显式开启。
 */
class SecurityConfigPublicDocsTest
{
    @Test
    void docsAndDruidAreDeniedByDefault()
    {
        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "publicDocsEnabled", false);

        assertEquals(0, config.publicDocsPatterns().length,
                "未开启 bory.security.public-docs-enabled 时不得放行任何接口文档/Druid 路径");
    }

    @Test
    void docsAndDruidPermittedOnlyWhenExplicitlyEnabled()
    {
        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "publicDocsEnabled", true);

        String[] patterns = config.publicDocsPatterns();
        assertTrue(patterns.length > 0, "显式开启时应有明确的放行清单");
        assertTrue(Arrays.asList(patterns).contains("/swagger-ui.html"));
        assertTrue(Arrays.asList(patterns).contains("/v3/api-docs/**"));
        assertTrue(Arrays.asList(patterns).contains("/swagger-ui/**"));
        assertTrue(Arrays.asList(patterns).contains("/druid/**"));
    }

    @Test
    void defaultPropertyValueIsFalse()
    {
        SecurityConfig config = new SecurityConfig();
        // 不注入配置时应保持关闭（字段布尔默认值 false）
        assertFalse(config.publicDocsPatterns().length > 0,
                "未注入配置时字段初始值必须按关闭处理");
    }
}
