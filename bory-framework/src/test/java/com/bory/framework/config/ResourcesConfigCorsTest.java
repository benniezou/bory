package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.filter.CorsFilter;

/**
 * BORY-12-0068：跨域来源改为显式白名单，未配置的来源不得获得 CORS 头，且跨域请求被拒绝；
 * 同源请求与非浏览器请求（无 Origin）不受影响。
 */
class ResourcesConfigCorsTest
{
    @Test
    void sameOriginRequestPassesWithoutCorsHeaders() throws Exception
    {
        CorsFilter filter = new ResourcesConfig().corsFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
        request.addHeader(HttpHeaders.ORIGIN, "http://localhost");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

        assertTrue(chainCalled.get());
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void requestWithoutOriginPasses() throws Exception
    {
        CorsFilter filter = new ResourcesConfig().corsFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

        assertTrue(chainCalled.get());
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void unconfiguredCrossOriginIsRejected() throws Exception
    {
        CorsFilter filter = new ResourcesConfig().corsFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
        request.addHeader(HttpHeaders.ORIGIN, "http://evil.example");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

        assertTrue(!chainCalled.get());
        assertEquals(HttpStatus.FORBIDDEN.value(), response.getStatus());
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void configuredPatternAllowsMatchingOriginOnly() throws Exception
    {
        ResourcesConfig config = new ResourcesConfig();
        ReflectionTestUtils.setField(config, "allowedOriginPatterns",
                new String[] { "http://localhost:[*]" });
        CorsFilter filter = config.corsFilter();

        MockHttpServletRequest allowed = crossRequest("http://localhost:80");
        MockHttpServletResponse allowedResponse = new MockHttpServletResponse();
        AtomicBoolean allowedChain = new AtomicBoolean();
        filter.doFilter(allowed, allowedResponse, (req, res) -> allowedChain.set(true));

        assertTrue(allowedChain.get());
        assertEquals("http://localhost:80", allowedResponse.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));

        MockHttpServletRequest denied = crossRequest("http://localhost.evil.example");
        MockHttpServletResponse deniedResponse = new MockHttpServletResponse();
        AtomicBoolean deniedChain = new AtomicBoolean();
        filter.doFilter(denied, deniedResponse, (req, res) -> deniedChain.set(true));

        assertTrue(!deniedChain.get());
        assertEquals(HttpStatus.FORBIDDEN.value(), deniedResponse.getStatus());
    }

    @Test
    void containerRegistrationOfCorsFilterIsDisabled()
    {
        ResourcesConfig config = new ResourcesConfig();
        CorsFilter filter = config.corsFilter();

        FilterRegistrationBean<CorsFilter> registration = config.corsFilterRegistration(filter);

        assertFalse(registration.isEnabled(), "容器层重复注册会让同一实例在链尾再执行一次");
        assertSame(filter, registration.getFilter());
    }

    /** 构造与后端 Host 不同的跨域请求（模拟 vite/nginx 代理后的 Origin 与 Host 不一致） */
    private MockHttpServletRequest crossRequest(String origin)
    {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
        request.setServerName("backend.local");
        request.setServerPort(8080);
        request.addHeader(HttpHeaders.ORIGIN, origin);
        return request;
    }
}
