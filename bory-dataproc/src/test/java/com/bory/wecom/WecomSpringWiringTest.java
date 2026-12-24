package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.auth.ApiAuthStrategy;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.bory.wecom.auth.WecomAccessTokenManager;
import com.bory.wecom.config.InMemoryWecomTokenCache;
import com.bory.wecom.config.WecomConfiguration;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.config.WecomTokenCache;
import com.bory.wecom.service.WecomOutcomeClassifier;

/** 证明 Spring 容器装配下执行器 ↔ 鉴权策略的 ObjectProvider 延迟依赖不成环。 */
class WecomSpringWiringTest
{
    @Test
    void strategiesAndClassifiersAreCollectedWithoutCircularDependency()
    {
        try (var ctx = new AnnotationConfigApplicationContext())
        {
            ctx.register(Wiring.class, WecomConfiguration.class, WecomAccessTokenManager.class,
                    WecomOutcomeClassifier.class);
            ctx.refresh();

            ApiAuthRouter router = ctx.getBean(ApiAuthRouter.class);
            assertEquals(1, router.strategyCount(), "企业微信鉴权策略应被 ApiAuthRouter 自动收集");
            assertNotNull(ctx.getBean(WecomAccessTokenManager.class));
            assertNotNull(ctx.getBean(WecomOutcomeClassifier.class));
            assertNotNull(ctx.getBean(OutboundApiExecutor.class));
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Wiring
    {
        @Bean
        OutboundProperties outboundProperties()
        {
            return new OutboundProperties();
        }

        @Bean
        CanonicalJson canonicalJson()
        {
            return new CanonicalJson();
        }

        @Bean
        UrlSecurityValidator urlSecurityValidator(OutboundProperties props)
        {
            return new UrlSecurityValidator(props.getHttp());
        }

        @Bean
        WecomProperties wecomProperties()
        {
            return new WecomProperties();
        }

        @Bean
        WecomTokenCache wecomTokenCache()
        {
            return new InMemoryWecomTokenCache();
        }

        @Bean
        ApiAuthRouter apiAuthRouter(List<ApiAuthStrategy> strategies)
        {
            return new ApiAuthRouter(strategies);
        }

        @Bean(destroyMethod = "close")
        OutboundApiExecutor outboundApiExecutor(OutboundProperties props, UrlSecurityValidator validator,
                                                CanonicalJson json, ApiAuthRouter router)
        {
            return new OutboundApiExecutor(props, validator, json, List.of(router), List.of(router));
        }
    }
}
