package com.bory.framework.interceptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.filter.RepeatedlyRequestWrapper;
import com.bory.common.utils.CacheKeyUtils;
import com.bory.common.utils.RepeatSubmitUtils;
import com.bory.framework.idempotency.IdempotencyRecord;
import com.bory.framework.idempotency.IdempotencyStore;

/**
 * 业务幂等拦截器：请求摘要防错参、完成态回放、处理中 409、fail-open、租约接管与按令牌释放。
 */
class IdempotencyInterceptorTest
{
    private static final String KEY = "idem-key-1";

    private static final String URI = "/sales/delivery/123/reverse";

    private static final long FUTURE = 4_000_000_000_000L;

    private StubIdempotencyStore store;

    private IdempotencyInterceptor interceptor;

    private HandlerMethod handler;

    @BeforeEach
    void setUp() throws Exception
    {
        SecurityContextHolder.clearContext();
        store = new StubIdempotencyStore();
        interceptor = new IdempotencyInterceptor(store);
        handler = new HandlerMethod(new Object(), Object.class.getMethod("toString"));
        loginAs(42L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void nonHandlerMethodBypasses() throws Exception
    {
        MockHttpServletRequest request = requestWithKey("any-resource");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), "staticResource"));
        assertEquals(0, store.readCalls);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void missingOrInvalidKeyBypasses() throws Exception
    {
        MockHttpServletRequest noHeader = new MockHttpServletRequest("POST", URI);
        MockHttpServletRequest blank = requestWithKey("   ");
        MockHttpServletRequest overlong = requestWithKey("k".repeat(129));
        MockHttpServletRequest getWithKey = new MockHttpServletRequest("GET", URI);
        getWithKey.addHeader(RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, KEY);

        assertTrue(interceptor.preHandle(noHeader, new MockHttpServletResponse(), handler));
        assertTrue(interceptor.preHandle(blank, new MockHttpServletResponse(), handler));
        assertTrue(interceptor.preHandle(overlong, new MockHttpServletResponse(), handler));
        assertTrue(interceptor.preHandle(getWithKey, new MockHttpServletResponse(), handler));
        assertEquals(0, store.readCalls);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void completedRecordIsReplayedWithReplayHeaderWithoutTryStart() throws Exception
    {
        String cached = "{\"code\":200,\"msg\":\"红冲成功\",\"data\":3}";
        store.reads.add(completedRecord(cached));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        assertEquals(cached, response.getContentAsString());
        assertEquals(200, response.getStatus());
        assertEquals("true", response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(1, store.readCalls);
        assertEquals(0, store.tryStartCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN));
    }

    @Test
    void completedRecordWithoutResponseJsonIsReplayedFromSummary() throws Exception
    {
        IdempotencyRecord completed = IdempotencyRecord
                .completed("token-old", requestHash(URI, "", ""), 200, null, 1L)
                .scheduledAt(FUTURE, FUTURE, 1L);
        IdempotencyRecord summarized = completed.completedAt(1L, FUTURE, 200, "200", "红冲成功", null);
        store.reads.add(summarized);
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":200"), body);
        assertTrue(body.contains("\"msg\":\"红冲成功\""), body);
        assertEquals("true", response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void differentQueryStringReturns409ConflictWithoutTryStart() throws Exception
    {
        store.reads.add(completedRecord("{\"code\":200}"));
        MockHttpServletRequest request = requestWithKey(KEY);
        request.setQueryString("force=1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertEquals(200, response.getStatus());
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_CONFLICT\""), body);
        assertTrue(body.contains(IdempotencyInterceptor.MISMATCH_MESSAGE), body);
        assertNull(response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(1, store.readCalls);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void differentRequestBodyReturns409ConflictWithoutTryStart() throws Exception
    {
        String storedHash = requestHash(URI, "", "{\"amount\":2}");
        store.reads.add(IdempotencyRecord.completed("token-old", storedHash, 200, "{\"code\":200}", 1L)
                .scheduledAt(FUTURE, FUTURE, 1L));
        HttpServletRequest request = jsonRequestWithKey("{\"amount\":1}");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_CONFLICT\""), body);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void requestBodyParticipatesInIdempotencyRequestHash() throws Exception
    {
        HttpServletRequest request = jsonRequestWithKey("{\"amount\":1}");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, handler));

        assertEquals(requestHash(URI, "", "{\"amount\":1}"), store.startedRecord.requestHash());
        assertEquals(1, store.tryStartCalls);
    }

    @Test
    void inProgressRecordWithActiveLeaseReturns409BizProcessingWithoutTryStart() throws Exception
    {
        store.reads.add(inProgressRecord("token-other"));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        assertEquals(200, response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_PROCESSING\""), body);
        assertTrue(body.contains("\"msg\":\"" + IdempotencyInterceptor.PROCESSING_MESSAGE + "\""), body);
        assertNull(response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(1, store.readCalls);
        assertEquals(0, store.tryStartCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
    }

    @Test
    void expiredLeaseInProgressRecordIsTakenOverWithSameHash() throws Exception
    {
        store.reads.add(inProgressRecord("token-old").scheduledAt(1L, FUTURE, 1L));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, handler));

        assertEquals(1, store.tryStartCalls);
        assertEquals(IdempotencyRecord.STATUS_IN_PROGRESS, store.startedRecord.status());
        assertEquals(requestHash(URI, "", ""), store.startedRecord.requestHash());
        assertEquals("SALES_DELIVERY_REVERSE", store.startedRecord.bizType());
        assertEquals(123L, store.startedRecord.bizId());
        assertEquals(42L, store.startedRecord.createdBy());
    }

    @Test
    void expiredLeaseWithDifferentHashReturns409ConflictWithoutTryStart() throws Exception
    {
        store.reads.add(IdempotencyRecord
                .inProgress("token-old", "different-hash", "SALES_DELIVERY_REVERSE", 123L, 42L, 1L)
                .scheduledAt(1L, FUTURE, 1L));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_CONFLICT\""), body);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void firstRequestStartsInProgressWithLeaseAndRetentionAndExposesAttributes() throws Exception
    {
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, handler));

        String expectedDigest = CacheKeyUtils
                .digest("POST:" + URI + "?\nuid:42\n" + KEY);
        String expectedStateKey = CacheConstants.IDEMPOTENCY_STATE_KEY + expectedDigest;
        assertEquals(List.of(expectedStateKey), store.readKeys);
        assertEquals(expectedStateKey, store.startedKey);
        assertEquals(IdempotencyStore.LOCK_TTL, store.startedLeaseTtl);
        assertEquals(IdempotencyStore.RESULT_TTL, store.startedRetentionTtl);
        assertEquals(IdempotencyRecord.STATUS_IN_PROGRESS, store.startedRecord.status());
        assertEquals(requestHash(URI, "", ""), store.startedRecord.requestHash());
        assertEquals("SALES_DELIVERY_REVERSE", store.startedRecord.bizType());
        assertEquals(123L, store.startedRecord.bizId());
        assertEquals(42L, store.startedRecord.createdBy());
        assertEquals(1, store.tryStartCalls);
        assertEquals(expectedStateKey, request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
        String token = (String) request.getAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN);
        assertNotNull(token);
        assertEquals(token, store.startedRecord.token());
        assertEquals("", response.getContentAsString());
        assertNull(response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
    }

    @Test
    void keyIsTrimmedAndQueryStringParticipatesInIdentity() throws Exception
    {
        MockHttpServletRequest request = requestWithKey("  " + KEY + "  ");
        request.setQueryString("force=1");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler));

        String expectedDigest = CacheKeyUtils
                .digest("POST:" + URI + "?force=1\nuid:42\n" + KEY);
        assertEquals(CacheConstants.IDEMPOTENCY_STATE_KEY + expectedDigest, store.startedKey);
        assertEquals(requestHash(URI, "force=1", ""), store.startedRecord.requestHash());
    }

    @Test
    void differentUsersGetSeparateIdempotencySlots() throws Exception
    {
        loginAs(42L);
        interceptor.preHandle(requestWithKey(KEY), new MockHttpServletResponse(), handler);
        loginAs(99L);
        interceptor.preHandle(requestWithKey(KEY), new MockHttpServletResponse(), handler);

        assertEquals(2, store.startedKeys.size());
        assertFalse(store.startedKeys.get(0).equals(store.startedKeys.get(1)));
    }

    @Test
    void anonymousRequestFallsBackToRemoteAddr() throws Exception
    {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest request = requestWithKey(KEY);
        request.setRemoteAddr("10.0.0.9");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler));

        String expectedDigest = CacheKeyUtils
                .digest("POST:" + URI + "?\nanon:10.0.0.9\n" + KEY);
        assertEquals(CacheConstants.IDEMPOTENCY_STATE_KEY + expectedDigest, store.startedKey);
        assertEquals(0L, store.startedRecord.createdBy());
    }

    @Test
    void tryStartConflictThenRecheckReplaysJustCompletedResult() throws Exception
    {
        store.tryStartResult = false;
        String cached = "{\"code\":200,\"msg\":\"红冲成功\",\"data\":1}";
        store.reads.add(null);
        store.reads.add(completedRecord(cached));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        assertEquals(cached, response.getContentAsString());
        assertEquals("true", response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(1, store.tryStartCalls);
        assertEquals(2, store.readCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
    }

    @Test
    void tryStartConflictThenRecheckHashMismatchReturns409Conflict() throws Exception
    {
        store.tryStartResult = false;
        store.reads.add(null);
        store.reads.add(IdempotencyRecord.completed("token-other", "other-hash", 200,
                "{\"code\":200}", 1L).scheduledAt(FUTURE, FUTURE, 1L));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_CONFLICT\""), body);
        assertEquals(1, store.tryStartCalls);
        assertEquals(2, store.readCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
    }

    @Test
    void tryStartConflictThenRecheckStillInProgressReturns409BizProcessing() throws Exception
    {
        store.tryStartResult = false;
        store.reads.add(null);
        store.reads.add(inProgressRecord("token-other"));
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_PROCESSING\""), body);
        assertNull(response.getHeader(IdempotencyInterceptor.REPLAY_HEADER));
        assertEquals(1, store.tryStartCalls);
        assertEquals(2, store.readCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
    }

    @Test
    void tryStartConflictAndSecondLookupFailsStillReturns409BizProcessing() throws Exception
    {
        store.tryStartResult = false;
        store.failReadOnCall = 2;
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(requestWithKey(KEY), response, handler));

        String body = response.getContentAsString();
        assertTrue(body.contains("\"code\":409"), body);
        assertTrue(body.contains("\"bizCode\":\"BIZ_PROCESSING\""), body);
        assertEquals(2, store.readCalls);
    }

    @Test
    void storeReadFailureFailsOpen() throws Exception
    {
        store.readFailure = new IllegalStateException("store down");

        assertTrue(interceptor.preHandle(requestWithKey(KEY), new MockHttpServletResponse(), handler));
        assertEquals(1, store.readCalls);
        assertEquals(0, store.tryStartCalls);
    }

    @Test
    void storeTryStartFailureFailsOpen() throws Exception
    {
        store.tryStartFailure = new IllegalStateException("store down");
        MockHttpServletRequest request = requestWithKey(KEY);

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler));
        assertEquals(1, store.tryStartCalls);
        assertNull(request.getAttribute(IdempotencyInterceptor.ATTR_STATE_KEY));
    }

    @Test
    void afterCompletionReleasesOwnedInProgressState() throws Exception
    {
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(request, response, handler));
        String token = (String) request.getAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN);

        interceptor.afterCompletion(request, response, handler, null);

        assertEquals(1, store.releaseCalls);
        assertEquals(store.startedKey, store.releasedKey);
        assertEquals(token, store.releasedToken);
    }

    @Test
    void afterCompletionWithHandlerExceptionReleasesOwnedInProgressForRetry() throws Exception
    {
        MockHttpServletRequest request = requestWithKey(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(request, response, handler));
        String token = (String) request.getAttribute(IdempotencyInterceptor.ATTR_LOCK_TOKEN);

        interceptor.afterCompletion(request, response, handler,
                new IllegalStateException("库存台账扣减失败"));

        assertEquals(1, store.releaseCalls);
        assertEquals(store.startedKey, store.releasedKey);
        assertEquals(token, store.releasedToken);
    }

    @Test
    void afterCompletionWithoutStartedStateDoesNothing() throws Exception
    {
        MockHttpServletRequest request = requestWithKey(KEY);

        interceptor.afterCompletion(request, new MockHttpServletResponse(), handler, null);

        assertEquals(0, store.releaseCalls);
    }

    @Test
    void afterCompletionSwallowsReleaseFailure() throws Exception
    {
        MockHttpServletRequest request = requestWithKey(KEY);
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler));
        store.releaseFailure = new IllegalStateException("store down");

        interceptor.afterCompletion(request, new MockHttpServletResponse(), handler, null);

        assertEquals(1, store.releaseCalls);
    }

    private MockHttpServletRequest requestWithKey(String key)
    {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", URI);
        request.addHeader(RepeatSubmitUtils.HEADER_IDEMPOTENCY_KEY, key);
        return request;
    }

    private HttpServletRequest jsonRequestWithKey(String body) throws Exception
    {
        MockHttpServletRequest raw = requestWithKey(KEY);
        raw.setContentType("application/json");
        raw.setContent(body.getBytes(StandardCharsets.UTF_8));
        return new RepeatedlyRequestWrapper(raw, new MockHttpServletResponse());
    }

    private String requestHash(String uri, String query, String body)
    {
        return CacheKeyUtils.digest("POST\n" + uri + "\n" + query + "\n" + body);
    }

    private IdempotencyRecord completedRecord(String responseJson)
    {
        return IdempotencyRecord.completed("token-old", requestHash(URI, "", ""), 200, responseJson, 1L)
                .scheduledAt(FUTURE, FUTURE, 1L);
    }

    private IdempotencyRecord inProgressRecord(String token)
    {
        return IdempotencyRecord.inProgress(token, requestHash(URI, "", ""),
                "SALES_DELIVERY_REVERSE", 123L, 42L, 1L).scheduledAt(FUTURE, FUTURE, 1L);
    }

    private void loginAs(Long userId)
    {
        LoginUser loginUser = new LoginUser(userId, null, null, Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }

    private static final class StubIdempotencyStore extends IdempotencyStore
    {
        final List<IdempotencyRecord> reads = new ArrayList<>();

        final List<String> readKeys = new ArrayList<>();

        final List<String> startedKeys = new ArrayList<>();

        final List<IdempotencyRecord> startedRecords = new ArrayList<>();

        int readCalls;

        int tryStartCalls;

        int releaseCalls;

        int failReadOnCall = -1;

        boolean tryStartResult = true;

        IdempotencyRecord startedRecord;

        String startedKey;

        Duration startedLeaseTtl;

        Duration startedRetentionTtl;

        String releasedKey;

        String releasedToken;

        RuntimeException readFailure;

        RuntimeException tryStartFailure;

        RuntimeException releaseFailure;

        StubIdempotencyStore()
        {
            super();
        }

        @Override
        public IdempotencyRecord read(String stateKey)
        {
            readCalls++;
            readKeys.add(stateKey);
            if (readFailure != null)
            {
                throw readFailure;
            }
            if (failReadOnCall > 0 && readCalls == failReadOnCall)
            {
                throw new IllegalStateException("store down on read call " + readCalls);
            }
            int index = readCalls - 1;
            return index < reads.size() ? reads.get(index) : null;
        }

        @Override
        public boolean tryStart(String stateKey, IdempotencyRecord record, Duration leaseTtl, Duration retentionTtl)
        {
            tryStartCalls++;
            startedKeys.add(stateKey);
            startedRecords.add(record);
            startedKey = stateKey;
            startedRecord = record;
            startedLeaseTtl = leaseTtl;
            startedRetentionTtl = retentionTtl;
            if (tryStartFailure != null)
            {
                throw tryStartFailure;
            }
            return tryStartResult;
        }

        @Override
        public boolean releaseIfInProgress(String stateKey, String token)
        {
            releaseCalls++;
            releasedKey = stateKey;
            releasedToken = token;
            if (releaseFailure != null)
            {
                throw releaseFailure;
            }
            return true;
        }
    }
}
