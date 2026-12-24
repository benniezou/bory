package com.bory.weaver.oauth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import com.bory.common.annotation.Anonymous;

/** E10 回调入口契约：默认关闭、开启后注册、方法级匿名放行、响应头与无回显。 */
class E10OAuthSpringWiringTest
{
    @Test
    void disabledByDefault()
    {
        try (var ctx = new AnnotationConfigApplicationContext())
        {
            ctx.register(Wiring.class, E10OAuthCallbackController.class);
            ctx.refresh();
            assertFalse(ctx.containsBean("e10OAuthCallbackController"));
        }
    }

    @Test
    void enabledRegistersControllerWithAnonymousCallback() throws Exception
    {
        try (var ctx = new AnnotationConfigApplicationContext())
        {
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("e10", Map.of("bory.e10.oauth.enabled", "true")));
            ctx.register(Wiring.class, E10OAuthCallbackController.class);
            ctx.refresh();

            assertNotNull(ctx.getBean(E10OAuthCallbackController.class));
            Method callback = E10OAuthCallbackController.class.getDeclaredMethod(
                    "callback", String.class, String.class, jakarta.servlet.http.HttpServletRequest.class);
            assertTrue(callback.isAnnotationPresent(Anonymous.class));
            assertFalse(E10OAuthCallbackController.class.isAnnotationPresent(Anonymous.class),
                    "发起授权入口不在本控制器内，控制器不应类级匿名");
        }
    }

    @Test
    @DisplayName("回调成功返回 200 静态提示页，附带安全响应头")
    void successResponse()
    {
        E10OAuthService oauthService = mock(E10OAuthService.class);
        when(oauthService.handleCallback("ST-57-abc", null, "/e10/oauth/callback"))
                .thenReturn(E10OAuthService.CallbackOutcome.success("授权成功，可关闭本页面并返回业务系统"));
        E10OAuthCallbackController controller = new E10OAuthCallbackController(oauthService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/e10/oauth/callback");

        ResponseEntity<String> res = controller.callback("ST-57-abc", null, request);

        assertEquals(200, res.getStatusCode().value());
        assertTrue(res.getBody().contains("授权成功"));
        assertEquals("no-store", res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertEquals("nosniff", res.getHeaders().getFirst("X-Content-Type-Options"));
        assertNotNull(res.getHeaders().getFirst("Content-Security-Policy"));
        assertTrue(res.getHeaders().getContentType().toString().contains("text/html"));
    }

    @Test
    @DisplayName("回调失败返回 400，响应体不回显任何请求入参")
    void failureResponseDoesNotReflectInput()
    {
        E10OAuthService oauthService = mock(E10OAuthService.class);
        String injected = "<script>alert(1)</script>";
        when(oauthService.handleCallback(injected, null, "/e10/oauth/callback"))
                .thenReturn(E10OAuthService.CallbackOutcome.failure("授权回调缺少有效授权码"));
        E10OAuthCallbackController controller = new E10OAuthCallbackController(oauthService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/e10/oauth/callback");

        ResponseEntity<String> res = controller.callback(injected, null, request);

        assertEquals(400, res.getStatusCode().value());
        assertFalse(res.getBody().contains("<script>"));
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
        E10OAuthService e10OAuthService()
        {
            return mock(E10OAuthService.class);
        }
    }
}
