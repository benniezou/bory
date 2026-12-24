package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.auth.WecomAccessTokenManager;
import com.bory.wecom.config.InMemoryWecomTokenCache;
import com.bory.wecom.config.WecomProperties;

/** 覆盖 URI 定稿前注入 access_token 与鉴权失效通知后的缓存失效。 */
class WecomAccessTokenAuthStrategyTest
{
    /** 模拟 Spring 容器里 ObjectProvider 打破执行器 ↔ 鉴权策略的构造环 */
    private static final class DelegatingPreparer implements OutboundApiExecutor.RequestPreparer
    {
        private ApiAuthRouter delegate;

        @Override
        public Map<String, Object> prepare(String authType, String credentialKey, String tenantId)
        {
            return delegate == null ? Map.of() : delegate.prepare(authType, credentialKey, tenantId);
        }
    }

    @Test
    void injectsAccessTokenIntoQueryAndInvalidatesOnAuthFailure() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicReference<String> lastQueryToken = new AtomicReference<>();
        AtomicReference<String> lastBody = new AtomicReference<>();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String path = ex.getRequestURI().getPath();
            if ("/cgi-bin/gettoken".equals(path))
            {
                String token = "T" + tokenCalls.incrementAndGet();
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"" + token + "\",\"expires_in\":7200}");
            }
            else if ("/cgi-bin/message/send".equals(path))
            {
                lastQueryToken.set(WecomTestSupport.query(ex).get("access_token"));
                lastBody.set(new String(ex.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
                WecomTestSupport.json(ex, 200, "{\"errcode\":0,\"msgid\":\"m1\"}");
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            OutboundProperties op = WecomTestSupport.outboundProps(server.port());
            WecomProperties wp = WecomTestSupport.wecomProps(server.port());
            CanonicalJson json = new CanonicalJson();
            DelegatingPreparer preparer = new DelegatingPreparer();
            try (OutboundApiExecutor executor = new OutboundApiExecutor(op,
                    WecomTestSupport.loopbackValidator(op), json, List.of(), List.of(preparer)))
            {
                WecomAccessTokenManager manager = new WecomAccessTokenManager(
                        wp, (t, k) -> "real-secret", executor, json, new InMemoryWecomTokenCache());
                preparer.delegate = new ApiAuthRouter(List.of(
                        new WecomAccessTokenAuthStrategy(manager, (t, k) -> "real-secret")));

                OutboundRequest request = new OutboundRequest(
                        wp.url("/cgi-bin/message/send"), "POST", Map.of(), Map.of(),
                        Map.of("touser", "zhangsan", "msgtype", "text"), Duration.ofSeconds(5),
                        WecomAccessTokenAuthStrategy.TYPE, WecomTestSupport.CREDENTIAL_KEY);
                var result = executor.execute(request);
                assertTrue(result.success(), "发送应成功: " + result.summarize());
                assertEquals("T1", lastQueryToken.get(), "access_token 应注入 query");
                assertTrue(lastBody.get().contains("zhangsan"), "body 不应被查询注入破坏");

                // 模拟企业微信返回 40014/42001 后由门面触发 notifyFailure
                preparer.delegate.notifyFailure(401, WecomAccessTokenAuthStrategy.TYPE,
                        WecomTestSupport.CREDENTIAL_KEY);
                assertTrue(executor.execute(request).success());
                assertEquals("T2", lastQueryToken.get(), "失效通知后应取新 token");
                assertEquals(2, tokenCalls.get());
            }
        }
    }
}
