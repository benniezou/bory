package com.bory.framework.interceptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.utils.RepeatSubmitUtils;

/**
 * 携带有效业务幂等键的写请求交由 IdempotencyInterceptor 处理，不再被旧 5 秒内容窗口误拦；
 * 未携带/无效幂等键时原有 @RepeatSubmit 与 X-No-Duplicate-Submit 语义保持不变。
 */
class RepeatSubmitIdempotencyYieldTest
{
    private final StubRepeatSubmitInterceptor interceptor = new StubRepeatSubmitInterceptor();

    private final HandlerMethod annotated = handler("annotated");

    private final HandlerMethod plain = handler("plain");

    @Test
    void validIdempotencyKeySkipsLegacyRepeatWindow() throws Exception
    {
        interceptor.repeatResult = true;
        MockHttpServletRequest request = request("POST", RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, "idem-key-1");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), annotated));
        assertEquals(0, interceptor.calls);
    }

    @Test
    void invalidIdempotencyKeyStillUsesAnnotatedWindow() throws Exception
    {
        interceptor.repeatResult = true;
        MockHttpServletRequest request = request("POST", RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, "k".repeat(129));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, annotated));
        assertEquals(1, interceptor.calls);
        assertTrue(response.getContentAsString().contains("\"code\":429"));
        assertTrue(response.getContentAsString().contains("自定义防重提示"));
    }

    @Test
    void repeatRequestsWithoutIdempotencyKeyStillBlocked() throws Exception
    {
        interceptor.repeatResult = true;
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/sales/delivery/1/reverse");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, annotated));
        assertEquals(1, interceptor.calls);
        assertTrue(response.getContentAsString().contains("自定义防重提示"));
    }

    @Test
    void clientHeaderStillProtectsUnannotatedWritesWithoutIdempotencyKey() throws Exception
    {
        interceptor.repeatResult = true;
        MockHttpServletRequest request = request("POST", RepeatSubmitUtils.HEADER_NO_DUPLICATE_SUBMIT, "true");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, plain));
        assertEquals(1, interceptor.calls);
        assertEquals(RepeatSubmitInterceptor.DEFAULT_INTERVAL, interceptor.lastInterval);
        assertTrue(response.getContentAsString().contains(RepeatSubmitInterceptor.DEFAULT_MESSAGE));
    }

    @Test
    void readMethodWithIdempotencyKeyDoesNotYieldLegacyAnnotatedProtection() throws Exception
    {
        interceptor.repeatResult = false;
        MockHttpServletRequest request = request("GET", RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, "idem-key-1");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), annotated));
        assertEquals(1, interceptor.calls);
    }

    @Test
    void unannotatedPlainMethodWithoutHeadersPasses() throws Exception
    {
        interceptor.repeatResult = true;
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/sales/delivery/1/reverse");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), plain));
        assertEquals(0, interceptor.calls);
    }

    @Test
    void nonHandlerMethodPasses() throws Exception
    {
        MockHttpServletRequest request = request("POST", RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, "idem-key-1");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), "staticResource"));
        assertEquals(0, interceptor.calls);
    }

    private static MockHttpServletRequest request(String method, String header, String value)
    {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/sales/delivery/1/reverse");
        request.addHeader(header, value);
        return request;
    }

    private static HandlerMethod handler(String methodName)
    {
        try
        {
            SampleController bean = new SampleController();
            return new HandlerMethod(bean, SampleController.class.getMethod(methodName));
        }
        catch (NoSuchMethodException e)
        {
            throw new AssertionError(e);
        }
    }

    static class SampleController
    {
        @RepeatSubmit(interval = 3000, message = "自定义防重提示")
        public void annotated()
        {
        }

        public void plain()
        {
        }
    }

    private static final class StubRepeatSubmitInterceptor extends RepeatSubmitInterceptor
    {
        boolean repeatResult;

        int calls;

        int lastInterval;

        @Override
        public boolean isRepeatSubmit(HttpServletRequest request, int interval)
        {
            calls++;
            lastInterval = interval;
            return repeatResult;
        }
    }
}
