package com.bory.dms.support;

import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import com.bory.common.filter.TraceIdFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 解析当前 HTTP 请求的审计元信息；非 Web 线程（定时任务）返回空值。
 */
@Component
public class FileRequestMetaResolver
{
    public FileRequestMeta resolve()
    {
        String mdcTrace = MDC.get(TraceIdFilter.TRACE_ID_KEY);
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes))
        {
            return new FileRequestMeta(mdcTrace, null, null);
        }
        HttpServletRequest request = servletAttributes.getRequest();
        String requestId = request.getHeader("X-Request-Id");
        if (requestId == null || requestId.isBlank())
        {
            requestId = mdcTrace;
        }
        if (requestId == null || requestId.isBlank())
        {
            requestId = UUID.randomUUID().toString().replace("-", "");
        }
        String sourceIp = request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null && userAgent.length() > 512)
        {
            userAgent = userAgent.substring(0, 512);
        }
        if (sourceIp != null && sourceIp.length() > 45)
        {
            sourceIp = sourceIp.substring(0, 45);
        }
        return new FileRequestMeta(truncate(requestId, 64), sourceIp, userAgent);
    }

    private static String truncate(String value, int max)
    {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
