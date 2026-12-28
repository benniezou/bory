package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.auth.WecomAccessTokenManager;
import com.bory.wecom.auth.WecomJsapiTicketManager;
import com.bory.wecom.auth.WecomJsapiTicketManager.TicketType;
import com.bory.wecom.config.InMemoryWecomTokenCache;
import com.bory.wecom.config.WecomProperties;

/** 覆盖 ticket 缓存、虚拟线程单飞、access_token 策略注入、条件失效与 token 失效通知。 */
class WecomJsapiTicketManagerTest
{
    /** 组装真实的「执行器 ↔ 鉴权路由 ↔ token 策略」闭环，只是把 HTTP 指向本地 stub */
    private record Rig(WecomTestSupport.StubServer server, OutboundApiExecutor executor,
                       ApiAuthRouter router, WecomJsapiTicketManager tickets,
                       AtomicInteger tokenCalls, AtomicInteger ticketCalls) implements AutoCloseable
    {
        @Override
        public void close()
        {
            executor.close();
            server.close();
        }
    }

    private static Rig rig(WecomTestSupport.StubServer server, CanonicalJson json,
                           InMemoryWecomTokenCache cache, AtomicInteger tokenCalls,
                           AtomicInteger ticketCalls)
    {
        OutboundProperties op = WecomTestSupport.outboundProps(server.port());
        WecomProperties wp = WecomTestSupport.wecomProps(server.port());
        CredentialResolver resolver = (tenant, key) -> "real-secret";

        // 延迟解析执行器，模拟 Spring 里 ObjectProvider 打破构造环的方式
        AtomicReference<OutboundApiExecutor> holder = new AtomicReference<>();
        @SuppressWarnings("unchecked")
        ObjectProvider<OutboundApiExecutor> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenAnswer(inv -> holder.get());
        when(provider.getIfAvailable()).thenAnswer(inv -> holder.get());

        WecomAccessTokenManager tokenManager =
                new WecomAccessTokenManager(wp, resolver, provider, json, cache);
        ApiAuthRouter router = new ApiAuthRouter(
                List.of(new WecomAccessTokenAuthStrategy(tokenManager, resolver)));
        OutboundApiExecutor executor = new OutboundApiExecutor(op,
                WecomTestSupport.loopbackValidator(op), json, List.of(router), List.of(router));
        holder.set(executor);
        WecomJsapiTicketManager tickets = new WecomJsapiTicketManager(wp, executor, router, json, cache);
        return new Rig(server, executor, router, tickets, tokenCalls, ticketCalls);
    }

    @Test
    void cachesTicketSingleflightAndInjectsAccessTokenByStrategy() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger ticketCalls = new AtomicInteger();
        AtomicBoolean tokenSeen = new AtomicBoolean();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String path = ex.getRequestURI().getPath();
            Map<String, String> q = WecomTestSupport.query(ex);
            if ("/cgi-bin/gettoken".equals(path))
            {
                tokenCalls.incrementAndGet();
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}");
            }
            else if ("/cgi-bin/get_jsapi_ticket".equals(path))
            {
                if ("T1".equals(q.get("access_token")))
                {
                    tokenSeen.set(true);
                }
                ticketCalls.incrementAndGet();
                try { Thread.sleep(60); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"ticket\":\"JS_TICKET_1\",\"expires_in\":7200}");
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            try (Rig r = rig(server, new CanonicalJson(), new InMemoryWecomTokenCache(),
                    tokenCalls, ticketCalls))
            {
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
                            assertEquals("JS_TICKET_1", r.tickets().getTicket(TicketType.JSAPI));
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
                assertEquals(1, ticketCalls.get(), "16 个并发线程应只取一次 ticket");
                assertEquals(1, tokenCalls.get(), "access_token 也应单飞只取一次");
                assertTrue(tokenSeen.get(), "ticket 请求的 access_token 必须由鉴权策略注入");
                assertEquals("JS_TICKET_1", r.tickets().getTicket(TicketType.JSAPI), "命中缓存不再请求");
                assertEquals(1, ticketCalls.get());
            }
        }
    }

    @Test
    void agentConfigTicketCarriesTypeQuery() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger ticketCalls = new AtomicInteger();
        AtomicBoolean typeSeen = new AtomicBoolean();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String path = ex.getRequestURI().getPath();
            Map<String, String> q = WecomTestSupport.query(ex);
            if ("/cgi-bin/gettoken".equals(path))
            {
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}");
            }
            else if ("/cgi-bin/ticket/get".equals(path))
            {
                if ("agent_config".equals(q.get("type")))
                {
                    typeSeen.set(true);
                }
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"ticket\":\"AGENT_TICKET_1\",\"expires_in\":7200}");
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            try (Rig r = rig(server, new CanonicalJson(), new InMemoryWecomTokenCache(),
                    tokenCalls, ticketCalls))
            {
                assertEquals("AGENT_TICKET_1", r.tickets().getTicket(TicketType.AGENT_CONFIG));
                assertTrue(typeSeen.get(), "agent_config ticket 必须带 type=agent_config");
                assertEquals("AGENT_TICKET_1", r.tickets().getTicket(TicketType.AGENT_CONFIG));
            }
        }
    }

    @Test
    void conditionalInvalidationOnlyDropsMatchingTicket() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger ticketCalls = new AtomicInteger();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String path = ex.getRequestURI().getPath();
            if ("/cgi-bin/gettoken".equals(path))
            {
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}");
            }
            else if ("/cgi-bin/get_jsapi_ticket".equals(path))
            {
                int n = ticketCalls.incrementAndGet();
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"ticket\":\"JS_TICKET_" + n + "\",\"expires_in\":7200}");
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            try (Rig r = rig(server, new CanonicalJson(), new InMemoryWecomTokenCache(),
                    tokenCalls, ticketCalls))
            {
                assertEquals("JS_TICKET_1", r.tickets().getTicket(TicketType.JSAPI));
                r.tickets().invalidate(TicketType.JSAPI, "STALE");
                assertEquals("JS_TICKET_1", r.tickets().getTicket(TicketType.JSAPI),
                        "旧请求的失效不得删除别人刚刷新的 ticket");
                r.tickets().invalidate(TicketType.JSAPI, "JS_TICKET_1");
                assertEquals("JS_TICKET_2", r.tickets().getTicket(TicketType.JSAPI));
                assertEquals(2, ticketCalls.get());
            }
        }
    }

    @Test
    void invalidTokenErrcodeNotifiesStrategyAndFailsLoudly() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger ticketCalls = new AtomicInteger();
        AtomicBoolean reject = new AtomicBoolean(true);
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
        {
            String path = ex.getRequestURI().getPath();
            if ("/cgi-bin/gettoken".equals(path))
            {
                tokenCalls.incrementAndGet();
                WecomTestSupport.json(ex, 200,
                        "{\"errcode\":0,\"access_token\":\"T1\",\"expires_in\":7200}");
            }
            else if ("/cgi-bin/get_jsapi_ticket".equals(path))
            {
                if (reject.get())
                {
                    WecomTestSupport.json(ex, 200, "{\"errcode\":40014,\"errmsg\":\"invalid token\"}");
                }
                else
                {
                    WecomTestSupport.json(ex, 200,
                            "{\"errcode\":0,\"ticket\":\"JS_TICKET_OK\",\"expires_in\":7200}");
                }
            }
            else
            {
                WecomTestSupport.json(ex, 404, "{}");
            }
        }))
        {
            try (Rig r = rig(server, new CanonicalJson(), new InMemoryWecomTokenCache(),
                    tokenCalls, ticketCalls))
            {
                assertThrows(IllegalStateException.class, () -> r.tickets().getTicket(TicketType.JSAPI));
                reject.set(false);
                assertEquals("JS_TICKET_OK", r.tickets().getTicket(TicketType.JSAPI));
                assertEquals(2, tokenCalls.get(), "40014 应触发 token 条件失效后重取");
            }
        }
    }

    @Test
    void rejectsNullTicketTypeAndMissingTicketField() throws Exception
    {
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger ticketCalls = new AtomicInteger();
        try (WecomTestSupport.StubServer server = new WecomTestSupport.StubServer(ex ->
                WecomTestSupport.json(ex, 200, "{\"errcode\":0,\"expires_in\":7200}")))
        {
            try (Rig r = rig(server, new CanonicalJson(), new InMemoryWecomTokenCache(),
                    tokenCalls, ticketCalls))
            {
                assertThrows(IllegalArgumentException.class, () -> r.tickets().getTicket(null));
                assertThrows(IllegalStateException.class, () -> r.tickets().getTicket(TicketType.JSAPI));
            }
        }
    }
}
