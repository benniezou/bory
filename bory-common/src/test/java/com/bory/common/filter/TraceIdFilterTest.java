package com.bory.common.filter;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

/**
 * N-181：TraceId 写入侧。此前全仓只有 {@code MDC.get("traceId")}（DMS 审计元信息）而 0 处写入，
 * 该 key 恒为 null；本用例锁定"请求进入即写入、退出必清理、外部传入必消毒"。
 */
class TraceIdFilterTest
{
    private final TraceIdFilter filter = new TraceIdFilter();
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);

    @AfterEach
    void clearMdc()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
    }

    @Test
    void writesIncomingHeaderIntoMdcForTheDurationOfTheChain() throws Exception
    {
        whenHeader("X-Trace-Id", "trace-abc_1");
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(request, response, chainCapturing(seen));

        assertEquals("trace-abc_1", seen.get(), "请求头 traceId 未写进 MDC，%X{traceId} 与 DMS 审计都会拿到 null");
    }

    @Test
    void writesResolvedTraceIdToResponseHeaderBeforeChain() throws Exception
    {
        whenHeader("X-Trace-Id", "trace-resp_1");
        AtomicReference<String> seen = new AtomicReference<>();
        AtomicReference<String> headerDuringChain = new AtomicReference<>();
        doAnswer(invocation -> {
            if (TraceIdFilter.TRACE_ID_HEADER.equals(invocation.getArgument(0)))
            {
                headerDuringChain.set(invocation.getArgument(1));
            }
            return null;
        }).when(response).setHeader(anyString(), anyString());

        filter.doFilter(request, response, chainCapturing(seen));

        assertEquals("trace-resp_1", headerDuringChain.get(),
                "响应头必须在链路执行前写入，保证异常/超时响应也能带 traceId");
        assertEquals(seen.get(), headerDuringChain.get(), "响应头 traceId 必须与 MDC 同值");
    }

    @Test
    void generatesTraceIdWhenClientSendsNone() throws Exception
    {
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(request, response, chainCapturing(seen));

        assertNotNull(seen.get(), "无请求头时也必须生成 traceId");
        assertEquals(32, seen.get().length(), "自生成 traceId 应为 32 位十六进制: " + seen.get());
    }

    @Test
    void rejectsUnsafeHeaderInsteadOfWritingItVerbatim() throws Exception
    {
        whenHeader("X-Trace-Id", "abc\r\n2026-01-01 ERROR 伪造日志行");
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(request, response, chainCapturing(seen));

        assertNotNull(seen.get(), "非法请求头下也必须有一个 traceId");
        assertFalse(seen.get().contains("\n"), "换行未消毒，外部输入可伪造日志行: " + seen.get());
        assertFalse(seen.get().startsWith("abc"), "非法头被原样采用: " + seen.get());
    }

    @Test
    void clearsMdcAfterChainCompletes() throws Exception
    {
        filter.doFilter(request, response, chainCapturing(new AtomicReference<>()));

        assertNull(MDC.get(TraceIdFilter.TRACE_ID_KEY), "线程复用（tomcat/quartz）会把上一请求的 traceId 带进下一请求");
    }

    @Test
    void clearsMdcWhenChainThrows() throws Exception
    {
        FilterChain boom = mock(FilterChain.class);
        doThrow(new IOException("boom")).when(boom).doFilter(request, response);

        assertThrows(IOException.class, () -> filter.doFilter(request, response, boom));
        assertNull(MDC.get(TraceIdFilter.TRACE_ID_KEY));
    }

    @Test
    void doesNotThrowWithoutRequestAttributes()
    {
        assertDoesNotThrow(() -> filter.doFilter(request, response, chainCapturing(new AtomicReference<>())));
    }

    private void whenHeader(String name, String value)
    {
        org.mockito.Mockito.when(request.getHeader(name)).thenReturn(value);
    }

    private static FilterChain chainCapturing(AtomicReference<String> sink)
    {
        return (req, res) -> sink.set(MDC.get(TraceIdFilter.TRACE_ID_KEY));
    }
}
