package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.wecom.auth.WecomAccessTokenManager;
import com.bory.wecom.config.InMemoryWecomTokenCache;
import com.bory.wecom.config.WecomProperties;

/** 覆盖 access_token 缓存、虚拟线程单飞、条件失效与 fail-closed。 */
class WecomAccessTokenManagerTest
{
    @Test
    void cachesTokenAndSingleflightAcrossVirtualThreads() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger secretSeen = new AtomicInteger();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            if ("/cgi-bin/gettoken".equals(ex.getRequestURI().getPath()))
            {
                tokenCalls.incrementAndGet();
                if ("real-secret".equals(WecomTestSupport.query(ex).get("corpsecret")))
                {
                    secretSeen.incrementAndGet();
                }
                try { Thread.sleep(80); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}");
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            OutboundProperties op = WecomTestSupport.outboundProps(server.port());
            try (OutboundApiExecutor executor = new OutboundApiExecutor(op,
                    WecomTestSupport.loopbackValidator(op), new CanonicalJson(), List.of()))
            {
                WecomProperties wp = WecomTestSupport.wecomProps(server.port());
                InMemoryWecomTokenCache cache = new InMemoryWecomTokenCache();
                CredentialResolver resolver = (tenant, key) ->
                        WecomTestSupport.CREDENTIAL_KEY.equals(key) ? "real-secret" : null;
                WecomAccessTokenManager manager = new WecomAccessTokenManager(
                        wp, resolver, executor, new CanonicalJson(), cache);

                int threads = 16;
                var pool = Executors.newVirtualThreadPerTaskExecutor();
                CountDownLatch start = new CountDownLatch(1);
                CountDownLatch done = new CountDownLatch(threads);
                for (int i = 0; i < threads; i++)
                {
                    pool.submit(() ->
                    {
                        try
                        {
                            start.await();
                            assertEquals("T1", manager.getToken(WecomTestSupport.CREDENTIAL_KEY));
                        }
                        catch (Exception e)
                        {
                            throw new RuntimeException(e);
                        }
                        finally
                        {
                            done.countDown();
                        }
                    });
                }
                start.countDown();
                done.await();
                assertEquals(1, tokenCalls.get(), "16 个并发线程应只触发一次 gettoken");
                assertEquals(1, secretSeen.get(), "corpsecret 应由 CredentialResolver 发送瞬间解析");
                assertEquals("T1", manager.getToken(WecomTestSupport.CREDENTIAL_KEY), "命中缓存不再请求");
                assertEquals(1, tokenCalls.get());
            }
        }
    }

    @Test
    void conditionalInvalidationForcesRefreshOnlyForMatchingToken() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String token = "T" + tokenCalls.incrementAndGet();
            WecomTestSupport.json(ex, 200,
                    "{\"errcode\":0,\"access_token\":\"" + token + "\",\"expires_in\":7200}");
        }))
        {
            OutboundProperties op = WecomTestSupport.outboundProps(server.port());
            try (OutboundApiExecutor executor = new OutboundApiExecutor(op,
                    WecomTestSupport.loopbackValidator(op), new CanonicalJson(), List.of()))
            {
                WecomAccessTokenManager manager = new WecomAccessTokenManager(
                        WecomTestSupport.wecomProps(server.port()), (t, k) -> "real-secret",
                        executor, new CanonicalJson(), new InMemoryWecomTokenCache());
                assertEquals("T1", manager.getToken(WecomTestSupport.CREDENTIAL_KEY));

                manager.invalidate(WecomTestSupport.CREDENTIAL_KEY, "STALE");
                assertEquals("T1", manager.getToken(WecomTestSupport.CREDENTIAL_KEY),
                        "旧请求的失效不得删除别人刚刷新的 token");
                manager.invalidate(WecomTestSupport.CREDENTIAL_KEY, "T1");
                assertEquals("T2", manager.getToken(WecomTestSupport.CREDENTIAL_KEY));
                assertEquals(2, tokenCalls.get());
            }
        }
    }

    @Test
    void failsClosedWithoutCredentialResolver() throws Exception
    {
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}")))
        {
            OutboundProperties op = WecomTestSupport.outboundProps(server.port());
            try (OutboundApiExecutor executor = new OutboundApiExecutor(op,
                    WecomTestSupport.loopbackValidator(op), new CanonicalJson(), List.of()))
            {
                WecomAccessTokenManager manager = new WecomAccessTokenManager(
                        WecomTestSupport.wecomProps(server.port()), null,
                        executor, new CanonicalJson(), new InMemoryWecomTokenCache());
                assertThrows(IllegalStateException.class,
                        () -> manager.getToken(WecomTestSupport.CREDENTIAL_KEY));
            }
        }
    }

    @Test
    void rejectsUntrustedBaseUrl()
    {
        WecomProperties props = new WecomProperties();
        props.setBaseUrl("https://evil.example.com");
        assertThrows(IllegalArgumentException.class, () -> new WecomAccessTokenManager(
                props, (t, k) -> "s", (OutboundApiExecutor) null, new CanonicalJson(),
                new InMemoryWecomTokenCache()));
    }

    @Test
    void rejectsPlainHttpProductionBaseUrl()
    {
        WecomProperties props = new WecomProperties();
        props.setBaseUrl("http://qyapi.weixin.qq.com");
        assertThrows(IllegalArgumentException.class, () -> new WecomAccessTokenManager(
                props, (t, k) -> "s", (OutboundApiExecutor) null, new CanonicalJson(),
                new InMemoryWecomTokenCache()));
        assertFalse(props.isEnabled(), "配置默认应保持关闭");
        assertTrue(props.getBaseUrl().startsWith("http://qyapi.weixin.qq.com"));
    }
}
