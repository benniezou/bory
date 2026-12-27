package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import com.bory.common.event.BoryDomainEventBus;
import com.bory.dataproc.outbound.auth.ApiAuthStrategy;
import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.auth.EnvironmentCredentialResolver;
import com.bory.dataproc.outbound.auth.HmacSha256AuthStrategy;
import com.bory.dataproc.outbound.config.OutboundGatewayConfiguration;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.SigningContext;
import com.bory.wecom.auth.WecomAccessTokenManager;
import com.bory.wecom.config.WecomConfiguration;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.config.WecomTokenCache;
import com.bory.wecom.config.InMemoryWecomTokenCache;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.service.WecomOutcomeClassifier;

/**
 * 默认 CredentialResolver：Environment 解析优先级、安全键校验、fail-closed 与 Spring 装配。
 */
@DisplayName("外呼凭据解析：Environment 默认实现、优先级、白名单与 fail-closed")
class OutboundCredentialResolverTest
{
    @Test
    @DisplayName("解析优先级：租户属性 > 全局属性 > credentialKey 直接属性名")
    void resolvesByPriority()
    {
        EnvironmentCredentialResolver all = new EnvironmentCredentialResolver(environment(Map.of(
                "bory.outbound.credentials.T_ONE.cred-1", "tenant-secret",
                "bory.outbound.credentials.cred-1", "global-secret",
                "cred-1", "direct-secret")));
        assertEquals("tenant-secret", all.resolve("T_ONE", "cred-1"));
        assertEquals("global-secret", all.resolve("T_TWO", "cred-1"), "租户键缺失时应回退全局键");
        assertEquals("global-secret", all.resolve(" ", "cred-1"), "空白租户不应拼出非法租户键");
        assertEquals("global-secret", all.resolve(null, "cred-1"));

        EnvironmentCredentialResolver globalOrDirect = new EnvironmentCredentialResolver(environment(Map.of(
                "bory.outbound.credentials.cred-1", "global-secret",
                "cred-1", "direct-secret")));
        assertEquals("global-secret", globalOrDirect.resolve("T_ONE", "cred-1"));

        EnvironmentCredentialResolver direct = new EnvironmentCredentialResolver(environment(Map.of(
                "OUTBOUND_TEST_DIRECT_KEY", "direct-secret")));
        assertEquals("direct-secret", direct.resolve("T_ONE", "OUTBOUND_TEST_DIRECT_KEY"),
                "应支持直接用 credentialKey 作为属性/环境变量名查找");
    }

    @Test
    @DisplayName("安全字符白名单：允许字母数字下划线点横线，非法键返回 null 且不泄露值")
    void rejectsUnsafeOrMissingKeys()
    {
        EnvironmentCredentialResolver resolver = new EnvironmentCredentialResolver(environment(Map.of(
                "bory.outbound.credentials.T_ONE.a_b-c.d", "valid-secret",
                "bad key", "top-secret",
                "spring.datasource.password", "db-secret",
                "bory.outbound.credentials.T_ONE.empty-key", "   ")));

        assertEquals("valid-secret", resolver.resolve("T_ONE", "a_b-c.d"));
        assertNull(resolver.resolve("T_ONE", null));
        assertNull(resolver.resolve("T_ONE", ""));
        assertNull(resolver.resolve("T_ONE", "   "));
        assertNull(resolver.resolve("T_ONE", "missing-key"));
        assertNull(resolver.resolve("T_ONE", "spring.datasource.password"),
                "直查兜底不得读取任意 Spring 配置属性");
        assertNull(resolver.resolve("T_ONE", "empty-key"), "空白值必须按缺失处理");

        for (String bad : new String[] { "bad key", "../secret", "${secret}", "a/b", "a=b", "a\nb", "bory.outbound.*" })
        {
            assertNull(resolver.resolve("T_ONE", bad), "非法 credentialKey 不得解析: " + bad);
        }
    }

    @Test
    @DisplayName("缺失或空白凭据时 HMAC 鉴权 fail-closed，且异常信息不泄露配置值")
    void hmacFailsClosedWithoutLeakingSecret()
    {
        EnvironmentCredentialResolver resolver = new EnvironmentCredentialResolver(environment(Map.of(
                "bory.outbound.credentials.T_ONE.missing-key", "   ",
                "bory.outbound.credentials.T_ONE.other-key", "super-secret-value")));
        HmacSha256AuthStrategy strategy = new HmacSha256AuthStrategy(resolver);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> strategy.apply(signingContext("missing-key"),
                        new ApiAuthStrategy.AuthContext(HmacSha256AuthStrategy.TYPE, "missing-key", "T_ONE")));
        assertTrue(ex.getMessage().contains("凭据不存在"), ex.getMessage());
        assertFalse(ex.getMessage().contains("super-secret-value"), "异常不得泄露密钥值");

        IllegalStateException invalid = assertThrows(IllegalStateException.class,
                () -> strategy.apply(signingContext("bad key"),
                        new ApiAuthStrategy.AuthContext(HmacSha256AuthStrategy.TYPE, "bad key", "T_ONE")));
        assertFalse(invalid.getMessage().contains("super-secret-value"));
    }

    @Test
    @DisplayName("默认 CredentialResolver bean 从 Spring Environment 解析凭据")
    void defaultBeanResolvesFromSpringEnvironment()
    {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext())
        {
            ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("credential-test",
                    Map.of("bory.outbound.credentials.T_CTX.cred-1", "ctx-secret")));
            ctx.register(OutboundGatewayConfiguration.class, OutboundOutboxPublisherTest.TestWiring.class);
            ctx.refresh();

            CredentialResolver bean = ctx.getBean(CredentialResolver.class);
            assertInstanceOf(EnvironmentCredentialResolver.class, bean);
            assertEquals("ctx-secret", bean.resolve("T_CTX", "cred-1"));
            assertNull(bean.resolve("T_CTX", "missing"));
            assertSame(bean, ctx.getBean(CredentialResolver.class));
        }
    }

    @Test
    @DisplayName("部署侧自定义 CredentialResolver bean 可覆盖默认实现")
    void customBeanOverridesDefault()
    {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext())
        {
            ctx.registerBean(CredentialResolver.class, FixedResolver::new);
            ctx.register(OutboundGatewayConfiguration.class, OutboundOutboxPublisherTest.TestWiring.class);
            ctx.refresh();

            assertEquals(1, ctx.getBeansOfType(CredentialResolver.class).size(),
                    "自定义 CredentialResolver 存在时不得再装配默认实现");
            CredentialResolver bean = ctx.getBean(CredentialResolver.class);
            assertInstanceOf(FixedResolver.class, bean);
            assertEquals("fixed-secret", bean.resolve("T_ANY", "anything"));
        }
    }

    @Test
    @DisplayName("WeComConfiguration 与默认解析器共享同一装配，不破坏原有 Spring wiring")
    void wecomWiringUsesSharedResolverBean()
    {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext())
        {
            ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("wecom-credential-test",
                    Map.of("bory.outbound.credentials.T_WECOM.corp-secret-key", "wecom-secret")));
            ctx.register(WecomWiring.class, WecomConfiguration.class, OutboundGatewayConfiguration.class);
            ctx.refresh();

            CredentialResolver resolver = ctx.getBean(CredentialResolver.class);
            assertEquals("wecom-secret", resolver.resolve("T_WECOM", "corp-secret-key"));
            assertNotNull(ctx.getBean(WecomAccessTokenManager.class));
            assertNotNull(ctx.getBean(WecomAccessTokenAuthStrategy.class));
            assertNotNull(ctx.getBean(WecomOutcomeClassifier.class));
        }
    }

    private static StandardEnvironment environment(Map<String, Object> properties)
    {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test", properties));
        return env;
    }

    private static SigningContext signingContext(String credentialKey)
    {
        return new SigningContext("POST", URI.create("https://api.example.com/hook"), new HashMap<>(),
                "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8), "application/json", "T_ONE",
                HmacSha256AuthStrategy.TYPE, credentialKey);
    }

    static class FixedResolver implements CredentialResolver
    {
        @Override
        public String resolve(String tenantId, String credentialKey)
        {
            return "fixed-secret";
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class WecomWiring
    {
        @Bean
        OutboundProperties outboundProperties()
        {
            return new OutboundProperties();
        }

        @Bean
        BoryDomainEventBus boryDomainEventBus(ApplicationContext applicationContext)
        {
            return new BoryDomainEventBus(applicationContext);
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
        WecomAccessTokenManager wecomAccessTokenManager(WecomProperties props,
                CredentialResolver credentialResolver,
                org.springframework.beans.factory.ObjectProvider<com.bory.dataproc.outbound.exec.OutboundApiExecutor> executorProvider,
                com.bory.dataproc.outbound.exec.CanonicalJson json, WecomTokenCache cache)
        {
            return new WecomAccessTokenManager(props, credentialResolver, executorProvider, json, cache);
        }

        @Bean
        WecomOutcomeClassifier wecomOutcomeClassifier(com.bory.dataproc.outbound.exec.CanonicalJson json,
                WecomProperties props)
        {
            return new WecomOutcomeClassifier(json, props);
        }
    }
}
