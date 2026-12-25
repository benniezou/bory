package com.bory.dataproc.outbound.exec;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.sun.net.httpserver.HttpServer;
import org.apache.hc.core5.http.HttpHost;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P-01：证明「SSRF 校验用的地址」与「真正建连用的地址」是同一个。
 *
 * <p>判定口径来自台账 P-01 行：校验用的 IP 与实际连接的 IP 非同一结果即不合格。
 * 这里用四个可跑断言把这句话钉住：
 * <ol>
 *   <li><b>主机名在本机 DNS 里根本不存在</b>（{@code .invalid} 是 RFC 6761 保留域，
 *       用例先自证系统解析必然 NXDOMAIN）——请求却仍然成功，说明连接用的是校验阶段交出来的
 *       那个地址，而不是又一次解析的结果；</li>
 *   <li><b>「校验之后再解析一次就变坏」的假 DNS</b>：第一次解析给环回，第二次直接抛拒绝
 *       （等价于重绑定到 169.254.169.254）。整条请求只允许发生<b>一次</b>解析，
 *       断言 {@code dnsCalls == 1} 就是在断言「建连阶段没有第二次解析」；</li>
 *   <li><b>没带地址就宁可不发</b>：{@link PinnedAddressResolver} 与空解析结果都要落到明确拒绝，
 *       而不是悄悄回落到系统 DNS —— 回落等于把 TOCTOU 窗口重新打开，且线上看不出来。</li>
 * </ol>
 *
 * <p>用 JDK 自带 {@link HttpServer} 起真监听，与其它外呼用例同一口径：要的是真 TCP，
 * 不是打桩后的函数调用。
 *
 * @author bory
 */
@DisplayName("P-01 外呼地址钉扎：校验 IP == 建连 IP")
class OutboundDnsPinningTest
{
    /** RFC 6761 保留域：任何合规解析器都必须给 NXDOMAIN，正好当「系统 DNS 不知道这个名」的证据 */
    private static final String PIN_HOST = "bory-pinned-host.invalid";

    private static HttpServer server;
    private static int port;

    private static final AtomicInteger hits = new AtomicInteger();
    private static volatile String lastHostHeader = "";
    private static volatile String lastPeerAddress = "";

    @BeforeAll
    static void startStub() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 128);
        port = server.getAddress().getPort();
        server.createContext("/hook", exchange ->
        {
            hits.incrementAndGet();
            lastHostHeader = exchange.getRequestHeaders().getFirst("Host");
            lastPeerAddress = String.valueOf(exchange.getLocalAddress());
            byte[] body = "{\"pong\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody())
            {
                os.write(body);
            }
        });
        // 声明 3MB、先吐 9 字节再睡 1.2s：客户端若打算「礼貌关闭」而把剩余读干净，会明显变慢
        server.createContext("/huge-trickle", exchange ->
        {
            hits.incrementAndGet();
            exchange.sendResponseHeaders(200, 3_000_000L);
            try (OutputStream os = exchange.getResponseBody())
            {
                os.write("{\"head\":\"".getBytes(StandardCharsets.UTF_8));
                os.flush();
                try
                {
                    Thread.sleep(1200L);
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                }
                os.write(new byte[3_000_000 - 9]);
            }
        });
        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    @AfterAll
    static void stopStub()
    {
        server.stop(0);
    }

    // ==========================================================================

    /** 假 DNS：按表回答并计数；{@code rebindOnSecondCall} 时第二次解析直接给拒绝，模拟校验后的重绑定 */
    private static UrlSecurityValidator fakeDns(OutboundProperties props,
                                                Map<String, List<InetAddress>> answers,
                                                AtomicInteger calls,
                                                boolean rebindOnSecondCall)
    {
        return new UrlSecurityValidator(props.getHttp())
        {
            @Override
            public List<InetAddress> resolveAndCheck(String host)
            {
                int n = calls.incrementAndGet();
                if (rebindOnSecondCall && n > 1)
                {
                    // 第二次答案变成「受限地址」：真实钉扎下这次查询压根不会发生
                    throw new TargetRejectedException("ADDRESS_BLOCKED", host);
                }
                List<InetAddress> hit = answers.get(host.toLowerCase(Locale.ROOT));
                if (hit == null)
                {
                    throw new TargetRejectedException("DNS_UNRESOLVED", host);
                }
                return hit;
            }
        };
    }

    private static OutboundProperties propsWithStubPort()
    {
        OutboundProperties props = new OutboundProperties();
        props.getHttp().setAllowedPorts(List.of(80, 443, port));
        props.getHttp().setMaxResponseBytes(DataSize.ofKilobytes(64));
        return props;
    }

    private static OutboundRequest get(String url)
    {
        return new OutboundRequest(url, "GET", Map.of(), Map.of(), null, Duration.ofSeconds(3), null, null);
    }

    @Test
    @DisplayName("主机名本机解析不出来，请求仍按已校验地址发出去")
    void connectUsesValidatedAddressInsteadOfResolvingAgain() throws Exception
    {
        // 前置自证：系统解析器对这个名字必须 NXDOMAIN，否则下面的成功说明不了任何事
        UnknownHostException nx = assertThrows(UnknownHostException.class,
                () -> InetAddress.getAllByName(PIN_HOST),
                "运行环境把 " + PIN_HOST + " 解析出来了，用例失去意义");
        assertNotNull(nx.getMessage());

        AtomicInteger calls = new AtomicInteger();
        OutboundProperties props = propsWithStubPort();
        UrlSecurityValidator validator = fakeDns(props,
                Map.of(PIN_HOST, List.of(InetAddress.getByName("127.0.0.1"))), calls, false);
        OutboundResult r;
        try (OutboundApiExecutor executor = new OutboundApiExecutor(props, validator, new CanonicalJson(), List.of()))
        {
            int before = hits.get();
            r = executor.execute(get("http://" + PIN_HOST + ":" + port + "/hook"));
            assertEquals(1, calls.get(), "整条请求只应发生一次解析（校验阶段），建连阶段又查了 DNS");
            assertEquals(1, hits.get() - before, "stub 未被真实命中，说明连接不是钉到 127.0.0.1 上建立的");
        }

        assertTrue(r.success(), "钉扎后的请求应成功，实际=" + r.summarize());
        assertEquals(OutboundOutcome.OK, r.outcome());
        assertTrue(r.body() != null && r.body().contains("pong"), "响应体异常: " + r.body());
        // 钉的是地址，不是把主机名换成 IP 字面量：Host 头仍是原主机名（证书校验与 SNI 同口径）
        assertEquals(PIN_HOST + ":" + port, lastHostHeader, "Host 头被换成了地址，HTTPS 一致性会被破坏");
        assertTrue(lastPeerAddress.contains("127.0.0.1"), "实际落到: " + lastPeerAddress);
    }

    @Test
    @DisplayName("校验后再解析会变坏：第二次解析根本不被触发")
    void rebindingAfterValidationIsImpossible() throws Exception
    {
        AtomicInteger calls = new AtomicInteger();
        OutboundProperties props = propsWithStubPort();
        UrlSecurityValidator validator = fakeDns(props,
                Map.of(PIN_HOST, List.of(InetAddress.getByName("127.0.0.1"))), calls, true);
        try (OutboundApiExecutor executor = new OutboundApiExecutor(props, validator, new CanonicalJson(), List.of()))
        {
            OutboundResult r = executor.execute(get("http://" + PIN_HOST + ":" + port + "/hook"));
            assertTrue(r.success(), "重绑定场景应仍走已校验地址，实际=" + r.summarize());
            assertEquals(1, calls.get(), "出现第二次解析 —— DNS 重绑定窗口没被封住");
        }
    }

    @Test
    @DisplayName("没带已校验地址：宁可拒发，也不回落到系统 DNS")
    void unpinnedTargetFailsClosed() throws Exception
    {
        // ① 解析结果为空（夹具/未来改动可能给出）→ 明确拒绝码，而不是「再去查一遍」
        AtomicInteger calls = new AtomicInteger();
        OutboundProperties props = propsWithStubPort();
        UrlSecurityValidator emptyAnswer = fakeDns(props, Map.of(PIN_HOST, List.of()), calls, false);
        int before = hits.get();
        OutboundResult r;
        try (OutboundApiExecutor executor = new OutboundApiExecutor(props, emptyAnswer, new CanonicalJson(), List.of()))
        {
            r = executor.execute(get("http://" + PIN_HOST + ":" + port + "/hook"));
        }
        assertFalse(r.success(), "没有地址却把请求发出去了，等于回落到系统解析");
        assertEquals(OutboundOutcome.FORBIDDEN_TARGET, r.outcome(), "实际=" + r.summarize());
        assertEquals("ADDRESS_MISSING", r.errorCode(), "拒绝码要能指认「缺已校验地址」: " + r.errorCode());
        assertEquals(before, hits.get(), "被拒绝的目标不该有真实连接");

        // ② 传输层的解析器本身也不联网：任何「名字」都拿不到地址
        assertThrows(UnknownHostException.class, () -> PinnedAddressResolver.INSTANCE.resolve("example.com"));
        assertThrows(UnknownHostException.class,
                () -> PinnedAddressResolver.INSTANCE.resolve("example.com", 443));
        assertEquals("example.com", PinnedAddressResolver.INSTANCE.resolveCanonicalHostname("example.com"),
                "规范化主机名不该发起查询");

        // ③ 带地址的 HttpHost 才允许出现（钉扎口径的静态自证）
        OutboundResult ok;
        UrlSecurityValidator pinned = fakeDns(props,
                Map.of(PIN_HOST, List.of(InetAddress.getByName("127.0.0.1"))), calls, false);
        try (OutboundApiExecutor executor = new OutboundApiExecutor(props, pinned, new CanonicalJson(), List.of()))
        {
            var target = pinned.validate("http://" + PIN_HOST + ":" + port + "/hook");
            HttpHost host = OutboundApiExecutor.pinnedHost(target,
                    OutboundApiExecutor.buildUri(target, Map.of("q", "a b")));
            assertEquals("127.0.0.1", host.getAddress().getHostAddress(), "钉扎地址缺失");
            assertEquals(PIN_HOST, host.getHostName(), "主机名被地址顶掉，Host/SNI 口径就变了");
            assertEquals(port, host.getPort());
            assertEquals("/hook?q=a%20b", OutboundApiExecutor.requestTarget(
                    OutboundApiExecutor.buildUri(target, Map.of("q", "a b"))), "空格要编成 %20");
            ok = executor.execute(get("http://" + PIN_HOST + ":" + port + "/hook"));
        }
        assertTrue(ok.success(), "带地址的正常路径被误伤: " + ok.summarize());
    }

    @Test
    @DisplayName("IPv6 字面量 host 必须补方括号：buildUri 生成的 URI 可解析且端口正确")
    void buildUriBracketsIpv6Host()
    {
        UrlSecurityValidator.ValidatedTarget target = new UrlSecurityValidator.ValidatedTarget(
                URI.create("http://[2001:db8::1]:8080/hook"), "2001:db8::1", 8080, List.of());
        URI uri = OutboundApiExecutor.buildUri(target, Map.of("q", "1"));

        assertEquals("http://[2001:db8::1]:8080/hook?q=1", uri.toString());
        assertEquals("[2001:db8::1]", uri.getHost(), "IPv6 host 必须带方括号，否则 URI 解析失败或端口错位");
        assertEquals(8080, uri.getPort());

        UrlSecurityValidator.ValidatedTarget defaultPort = new UrlSecurityValidator.ValidatedTarget(
                URI.create("https://[2001:db8::1]/hook"), "2001:db8::1", 443, List.of());
        URI https = OutboundApiExecutor.buildUri(defaultPort, Map.of());
        assertEquals("https://[2001:db8::1]/hook", https.toString(), "默认端口不应在 URI 中显式出现");
        assertEquals("[2001:db8::1]", https.getHost());
    }

    @Test
    @DisplayName("声明超限的响应：立刻收手，不在关闭阶段把整包读干净")
    void oversizedDeclaredBodyIsNotDrainedOnClose() throws Exception
    {
        OutboundProperties props = propsWithStubPort();
        AtomicInteger calls = new AtomicInteger();
        UrlSecurityValidator validator = fakeDns(props,
                Map.of(PIN_HOST, List.of(InetAddress.getByName("127.0.0.1"))), calls, false);
        OutboundResult r;
        long t0 = System.nanoTime();
        try (OutboundApiExecutor executor = new OutboundApiExecutor(props, validator, new CanonicalJson(), List.of()))
        {
            r = executor.execute(get("http://" + PIN_HOST + ":" + port + "/huge-trickle"));
        }
        long costMs = Duration.ofNanos(System.nanoTime() - t0).toMillis();

        assertNotNull(r);
        assertTrue(r.truncated(), "声明 3MB / 上限 64KB 却没打截断标记: " + r.summarize());
        assertFalse(r.success(), "超限响应不得记为成功");
        assertTrue(r.responseBytes() <= 64 * 1024, "缓冲越过了上限: " + r.responseBytes());
        // 服务端在 9 字节之后睡了 1.2s 才继续吐：若关闭阶段回落到「把剩余读完」，这里必然过千
        assertTrue(costMs < 900L, "耗时 " + costMs + "ms，说明关闭时在整包收流而不是按上限收手");
    }
}
