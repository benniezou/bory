package com.bory.web.controller.dataproc.outbound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OpenApiRejectException;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 对外机器接入层的 {@code X-Api-Key + X-Tenant-Id} 认证过滤器。
 *
 * <p>它只挂在 {@code /api/v1/outbound/*} 上（见 {@link OutboundOpenApiWebConfiguration}），
 * 与后台 {@code /outbound/task/*} 的 RBAC 登录态是两条独立链路：
 * 机器调用方没有 JWT，若走同一条链就会要么被迫发一个用户令牌，要么被放进匿名白名单裸奔。
 *
 * <p>校验通过的租户号写在 request attribute 上，控制器只从这里取 —— <b>不看请求体里的 tenantId</b>。
 * 一旦允许体内租户，A 租户拿自己的 key 就能把任务投到 B 租户的白名单与配额下，
 * 而 B 的白名单是运维按 B 的业务范围登记的，这等于把出网范围横向打通。
 *
 * <p>拒绝一律以 RFC 9457 {@code application/problem+json} 落笔并带真实 HTTP 状态码：
 * 对端 SDK 靠 401/403/429/413 决定「换 key / 改地址 / 退避 / 缩体积」，
 * 返回 200 + 业务错误码会让它的重试策略直接失效。
 *
 * @author bory
 */
public class OutboundOpenApiAuthFilter extends OncePerRequestFilter
{
    /** 认证后的租户号；控制器只认这个，不认体内 tenantId */
    public static final String TENANT_ATTRIBUTE = "bory.outbound.openapi.tenant";

    private final OutboundOpenApiGuard guard;

    private final CanonicalJson json;

    public OutboundOpenApiAuthFilter(OutboundOpenApiGuard guard, CanonicalJson json)
    {
        this.guard = guard;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException
    {
        try
        {
            String tenant = guard.authenticate(request.getHeader(OutboundOpenApiGuard.HEADER_TENANT_ID),
                    request.getHeader(OutboundOpenApiGuard.HEADER_API_KEY));
            request.setAttribute(TENANT_ATTRIBUTE, tenant);
            chain.doFilter(request, response);
        }
        catch (OpenApiRejectException reject)
        {
            writeProblem(response, reject);
        }
    }

    /** 控制器复用同一份落笔逻辑，保证「过滤器拒的」和「控制器拒的」形态一致 */
    void writeProblem(HttpServletResponse response, OpenApiRejectException reject) throws IOException
    {
        if (response.isCommitted())
        {
            return;
        }
        response.reset();
        response.setStatus(reject.getHttpStatus());
        if (reject.getHttpStatus() == 429)
        {
            response.setHeader("Retry-After", "60");
        }
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/problem+json;charset=UTF-8");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", reject.getCode());
        body.put("status", reject.getHttpStatus());
        body.put("detail", reject.getMessage());
        body.put("code", reject.getCode());
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank())
        {
            body.put("traceId", traceId);
        }
        response.getWriter().write(json.toJson(body));
    }
}
