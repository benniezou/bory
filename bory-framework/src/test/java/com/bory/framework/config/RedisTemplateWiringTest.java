package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;

import com.bory.common.core.redis.RedisCache;
import com.bory.framework.aspectj.RateLimiterAspect;

/**
 * N-57：RedisTemplate<String,Object> 泛型契约在配置类、缓存工具与限流切面间一致并可完成装配。
 */
class RedisTemplateWiringTest
{
    private static final String TYPED_TEMPLATE =
            "org.springframework.data.redis.core.RedisTemplate<java.lang.String, java.lang.Object>";

    @Test
    void redisConfigBeanAutowiresTypedRedisCacheAndRateLimiterAspect()
    {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext())
        {
            ctx.register(RedisConfig.class, RedisCache.class, RateLimiterAspect.class, ConnectionFactoryStub.class);
            ctx.refresh();

            RedisCache cache = ctx.getBean(RedisCache.class);
            assertNotNull(cache.redisTemplate, "RedisCache.redisTemplate 应由 RedisConfig 装配");
            assertNotNull(ctx.getBean(RateLimiterAspect.class), "RateLimiterAspect 应完成装配");
            assertSame(cache.redisTemplate, ctx.getBean(RedisTemplate.class));
            RedisTemplate<?, ?> template = ctx.getBean(RedisTemplate.class);
            assertInstanceOf(BoryRedisJsonSerializer.class, template.getValueSerializer(),
                    "redisTemplate 值序列化器应无条件收敛到 Jackson 侧 BoryRedisJsonSerializer");
        }
    }

    @Test
    void redisTemplateGenericSignatureIsAlignedAcrossConfigCacheAndAspect() throws Exception
    {
        Method beanMethod = RedisConfig.class.getMethod("redisTemplate", RedisConnectionFactory.class);
        assertEquals(TYPED_TEMPLATE, beanMethod.getGenericReturnType().getTypeName());
        Field cacheField = RedisCache.class.getField("redisTemplate");
        assertEquals(TYPED_TEMPLATE, cacheField.getGenericType().getTypeName());
        Field aspectField = RateLimiterAspect.class.getDeclaredField("redisTemplate");
        assertEquals(TYPED_TEMPLATE, aspectField.getGenericType().getTypeName());
    }

    @Configuration(proxyBeanMethods = false)
    static class ConnectionFactoryStub
    {
        @Bean
        RedisConnectionFactory redisConnectionFactory()
        {
            return (RedisConnectionFactory) Proxy.newProxyInstance(
                    RedisConnectionFactory.class.getClassLoader(),
                    new Class<?>[] { RedisConnectionFactory.class },
                    (proxy, method, args) -> {
                        Class<?> returnType = method.getReturnType();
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
                        return null;
                    });
        }
    }
}
