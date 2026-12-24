package com.bory.web;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import com.bory.common.filter.TraceIdFilter;
import com.bory.framework.config.FilterConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

/**
 * N-181 输出侧：MDC 写了 traceId，日志格式必须真的把它渲染出来，否则链路仍然断在最后一米。
 */
class TraceIdLoggingConfigTest
{
    @Test
    void logbackPatternRendersTraceId() throws Exception
    {
        String config = readClasspath("logback-spring.xml");

        assertTrue(config.contains("%X{" + TraceIdFilter.TRACE_ID_KEY + "}"),
                "logback-spring.xml 的 log.pattern 缺 %X{" + TraceIdFilter.TRACE_ID_KEY + "}，TraceIdFilter 写入的 MDC 不会出现在日志里");
    }

    /** 过滤器必须真的挂进链，否则写入侧是死代码（本仓已有 @Sensitive 这类"定义了但没接"的先例）。 */
    @Test
    @SuppressWarnings("rawtypes")
    void traceIdFilterIsRegisteredOnAllPaths() throws Exception
    {
        FilterRegistrationBean registration = new FilterConfig().traceIdFilterRegistration();

        assertInstanceOf(TraceIdFilter.class, registration.getFilter());
        assertTrue(registration.getUrlPatterns().contains("/*"),
                "traceIdFilter 未覆盖全部路径: " + registration.getUrlPatterns());
    }

    private static String readClasspath(String name) throws Exception
    {
        try (InputStream in = TraceIdLoggingConfigTest.class.getClassLoader().getResourceAsStream(name))
        {
            assertNotNull(in, "classpath 上找不到 " + name + "，用例判据需同步复核");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
