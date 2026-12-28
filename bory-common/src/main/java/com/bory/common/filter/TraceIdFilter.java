package com.bory.common.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

/**
 * 为每个 HTTP 请求写入 traceId（MDC key 与 DMS 审计元信息 {@code MDC.get("traceId")} 一致），
 * 使 logback 的 {@code %X{traceId}} 有值、跨模块日志可按一次请求串联。
 *
 * 外部可传入，所以只接受 {@link #SAFE} 形状，否则一律自生成——换行与控制字符会伪造日志行。
 */
public class TraceIdFilter implements Filter
{
    public static final String TRACE_ID_KEY = "traceId";

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 无 X-Trace-Id 时兼容 DMS 已在用的请求头。 */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException
    {
        String traceId = resolve(request);
        MDC.put(TRACE_ID_KEY, traceId);
        if (response instanceof HttpServletResponse httpResponse)
        {
            httpResponse.setHeader(TRACE_ID_HEADER, traceId);
        }
        try
        {
            chain.doFilter(request, response);
        }
        finally
        {
            MDC.remove(TRACE_ID_KEY);
        }
    }

    private static String resolve(ServletRequest request)
    {
        if (request instanceof HttpServletRequest httpRequest)
        {
            String incoming = httpRequest.getHeader(TRACE_ID_HEADER);
            if (incoming == null || incoming.isEmpty())
            {
                incoming = httpRequest.getHeader(REQUEST_ID_HEADER);
            }
            if (incoming != null && SAFE.matcher(incoming).matches())
            {
                return incoming;
            }
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
