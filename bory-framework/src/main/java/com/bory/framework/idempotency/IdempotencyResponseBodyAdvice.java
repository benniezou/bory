package com.bory.framework.idempotency;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.framework.interceptor.IdempotencyInterceptor;
import tools.jackson.databind.json.JsonMapper;

/**
 * 幂等完成态回写：请求携带业务幂等键且业务返回成功 {@link AjaxResult} 时，
 * 把响应序列化为 JSON 并把进程内状态记录从 {@code IN_PROGRESS} 原子更新为 {@code COMPLETED}，
 * 供同键重试回放。
 *
 * <p>仅在拦截器成功抢占状态（request attribute 存在）且业务码为成功时回写；
 * 业务失败或异常响应不置完成态，释放处理中记录后允许客户端复用原幂等键重试。
 * 任何状态存储异常只记日志，不影响原响应。</p>
 *
 * @author bory
 */
@RestControllerAdvice
public class IdempotencyResponseBodyAdvice implements ResponseBodyAdvice<Object>
{
    private static final Logger log = LoggerFactory.getLogger(IdempotencyResponseBodyAdvice.class);

    private final IdempotencyStore idempotencyStore;

    private final JsonMapper jsonMapper;

    public IdempotencyResponseBodyAdvice(IdempotencyStore idempotencyStore, JsonMapper jsonMapper)
    {
        this.idempotencyStore = idempotencyStore;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType)
    {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request,
            ServerHttpResponse response)
    {
        if (!(request instanceof ServletServerHttpRequest) || !(body instanceof AjaxResult))
        {
            return body;
        }
        HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
        Object stateKey = servletRequest.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY);
        Object token = servletRequest.getAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN);
        if (stateKey == null || token == null)
        {
            return body;
        }
        AjaxResult ajaxResult = (AjaxResult) body;
        if (!ajaxResult.isSuccess())
        {
            return body;
        }
        try
        {
            String json = jsonMapper.writeValueAsString(ajaxResult);
            String responseCode = truncate(String.valueOf(
                    ajaxResult.getOrDefault(AjaxResult.CODE_TAG, HttpStatus.SUCCESS)), 32);
            Object message = ajaxResult.get(AjaxResult.MSG_TAG);
            String summarySource = message == null ? json : String.valueOf(message);
            String responseSummary = truncate(summarySource, 512);
            boolean marked = idempotencyStore.markCompleted(String.valueOf(stateKey), String.valueOf(token),
                    HttpStatus.SUCCESS, responseCode, responseSummary, json, IdempotencyStore.RESULT_TTL);
            if (!marked)
            {
                log.warn("幂等完成态回写未生效（状态非处理中或令牌不匹配）: stateKey={}", stateKey);
            }
        }
        catch (Exception e)
        {
            log.warn("回写幂等完成态失败，不影响原响应: stateKey={}", stateKey, e);
        }
        return body;
    }

    private static String truncate(String value, int maxLength)
    {
        if (value == null)
        {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
