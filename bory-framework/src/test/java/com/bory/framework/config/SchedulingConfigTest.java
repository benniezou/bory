package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * START-02-01：Spring 原生调度开关由 framework 基础设施层统一承载，
 * 不得散落在业务模块配置类中。
 */
class SchedulingConfigTest
{
    @Test
    void frameworkSchedulingConfigEnablesScheduling() throws Exception
    {
        Class<?> configType = Class.forName("com.bory.framework.config.SchedulingConfig");

        assertTrue(configType.isAnnotationPresent(Configuration.class),
                "SchedulingConfig 应为 @Configuration 类");
        assertNotNull(configType.getAnnotation(EnableScheduling.class),
                "SchedulingConfig 应带有 @EnableScheduling");
    }
}
