package com.bory.wecom.callback;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;

import com.bory.common.annotation.Anonymous;
import com.bory.wecom.config.WecomProperties;

import java.util.Map;

/** 证明回调入口默认关闭、仅在显式开启时注册，且匿名注解确实存在。 */
class WecomCallbackSpringWiringTest
{
    @Test
    void disabledByDefault()
    {
        try (var ctx = new AnnotationConfigApplicationContext())
        {
            ctx.register(Wiring.class, WecomCallbackHandler.class, WecomCallbackController.class);
            ctx.refresh();
            assertFalse(ctx.containsBean("wecomCallbackHandler"));
            assertFalse(ctx.containsBean("wecomCallbackController"));
        }
    }

    @Test
    void enabledRegistersHandlerAndController()
    {
        try (var ctx = new AnnotationConfigApplicationContext())
        {
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("wecom", Map.of("bory.wecom.callback.enabled", "true")));
            ctx.register(Wiring.class, WecomCallbackHandler.class, WecomCallbackController.class);
            ctx.refresh();

            assertNotNull(ctx.getBean(WecomCallbackHandler.class));
            assertNotNull(ctx.getBean(WecomCallbackController.class));
            assertTrue(WecomCallbackController.class.isAnnotationPresent(Anonymous.class));
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Wiring
    {
        @Bean
        static PropertySourcesPlaceholderConfigurer placeholderConfigurer()
        {
            return new PropertySourcesPlaceholderConfigurer();
        }

        @Bean
        WecomProperties wecomProperties()
        {
            return new WecomProperties();
        }
    }
}
