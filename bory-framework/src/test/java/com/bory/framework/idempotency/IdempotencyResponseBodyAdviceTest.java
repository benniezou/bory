package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.json.BoryJsonMappers;
import com.bory.framework.interceptor.IdempotencyInterceptor;

/**
 * 幂等完成态回写：仅成功 AjaxResult 且拦截器已抢占状态时经进程内状态存储更新，其余情况原样透传，存储异常不影响响应。
 */
class IdempotencyResponseBodyAdviceTest
{
    private final StubIdempotencyStore store = new StubIdempotencyStore();

    private final JsonMapper jsonMapper = BoryJsonMappers.apply(JsonMapper.builder()).build();

    private final IdempotencyResponseBodyAdvice advice = new IdempotencyResponseBodyAdvice(store, jsonMapper);

    @Test
    void successAjaxResultIsSerializedAndMarkedCompleted() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();

        AjaxResult body = AjaxResult.success("红冲成功", 3);

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(1, store.markCalls);
        assertEquals("idempotency_state:abc", store.markedKey);
        assertEquals("token-1", store.markedToken);
        assertEquals(Integer.valueOf(HttpStatus.SUCCESS), store.markedHttpStatus);
        assertEquals("200", store.markedResponseCode);
        assertEquals("红冲成功", store.markedResponseSummary);
        assertEquals(IdempotencyStore.RESULT_TTL, store.markedTtl);
        assertEquals(jsonMapper.writeValueAsString(body), store.markedJson);
        assertTrue(store.markedJson.contains("\"code\":200"), store.markedJson);
        assertTrue(store.markedJson.contains("\"msg\":\"红冲成功\""), store.markedJson);
    }

    @Test
    void longResponseMessageIsTruncatedToColumnWidth() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();
        String longMessage = "成".repeat(600);
        AjaxResult body = AjaxResult.success(longMessage, 1);

        advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertEquals(1, store.markCalls);
        assertEquals("200", store.markedResponseCode);
        assertEquals(512, store.markedResponseSummary.length());
        assertTrue(store.markedSummaryTruncated);
    }

    @Test
    void nonSuccessAjaxResultIsNotMarkedCompleted() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();
        AjaxResult body = AjaxResult.error(HttpStatus.CONFLICT, "发货单已被他人修改或处理，请刷新后重试");

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void missingStateAttributeIsNotMarkedCompleted() throws Exception
    {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/sales/delivery/1/reverse");
        AjaxResult body = AjaxResult.success();

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void missingTokenAttributeIsNotMarkedCompleted() throws Exception
    {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/sales/delivery/1/reverse");
        servletRequest.setAttribute(IdempotencyInterceptor.ATTR_STATE_KEY, "idempotency_state:abc");
        AjaxResult body = AjaxResult.success();

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void nonAjaxResultBodyIsNotMarkedCompleted() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();
        Object body = List.of("raw");

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void nonServletRequestIsSkipped() throws Exception
    {
        ServerHttpRequest request = (ServerHttpRequest) Proxy.newProxyInstance(
                ServerHttpRequest.class.getClassLoader(),
                new Class<?>[] { ServerHttpRequest.class },
                (proxy, method, args) -> null);
        AjaxResult body = AjaxResult.success();

        Object returned = advice.beforeBodyWrite(body, null, null, null, request, null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void storeFailureDoesNotBreakResponse() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();
        AjaxResult body = AjaxResult.success("ok", 1);
        store.markFailure = new IllegalStateException("store down");

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(1, store.markCalls);
    }

    @Test
    void scriptDidNotUpdateDoesNotBreakResponse() throws Exception
    {
        MockHttpServletRequest servletRequest = startedRequest();
        AjaxResult body = AjaxResult.success("ok", 1);
        store.markResult = false;

        Object returned = advice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(1, store.markCalls);
    }

    @Test
    void serializationFailureDoesNotStoreOrBreakResponse() throws Exception
    {
        IdempotencyResponseBodyAdvice nullMapperAdvice = new IdempotencyResponseBodyAdvice(store, null);
        MockHttpServletRequest servletRequest = startedRequest();
        AjaxResult body = AjaxResult.success();

        Object returned = nullMapperAdvice.beforeBodyWrite(body, null, null, null,
                new ServletServerHttpRequest(servletRequest), null);

        assertSame(body, returned);
        assertEquals(0, store.markCalls);
    }

    @Test
    void supportsAlwaysTrue()
    {
        assertTrue(advice.supports(null, null));
    }

    private MockHttpServletRequest startedRequest()
    {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/sales/delivery/1/reverse");
        servletRequest.setAttribute(IdempotencyInterceptor.ATTR_STATE_KEY, "idempotency_state:abc");
        servletRequest.setAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN, "token-1");
        return servletRequest;
    }

    private static final class StubIdempotencyStore extends IdempotencyStore
    {
        int markCalls;

        String markedKey;

        String markedToken;

        Integer markedHttpStatus;

        String markedResponseCode;

        String markedResponseSummary;

        boolean markedSummaryTruncated;

        String markedJson;

        Duration markedTtl;

        boolean markResult = true;

        RuntimeException markFailure;

        StubIdempotencyStore()
        {
            super();
        }

        @Override
        public boolean markCompleted(String stateKey, String token, int httpStatus, String responseCode,
                String responseSummary, String responseJson, Duration ttl)
        {
            markCalls++;
            markedKey = stateKey;
            markedToken = token;
            markedHttpStatus = httpStatus;
            markedResponseCode = responseCode;
            markedResponseSummary = responseSummary;
            markedSummaryTruncated = responseSummary != null && responseSummary.length() <= 512
                    && responseJson != null && responseJson.length() > responseSummary.length();
            markedJson = responseJson;
            markedTtl = ttl;
            if (markFailure != null)
            {
                throw markFailure;
            }
            return markResult;
        }
    }
}
