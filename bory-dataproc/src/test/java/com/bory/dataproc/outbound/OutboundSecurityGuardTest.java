package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.exec.OutboundBulkhead;
import com.bory.dataproc.outbound.policy.AllowlistTargetPolicy;
import com.bory.dataproc.outbound.policy.TargetPolicy;
import com.bory.dataproc.outbound.policy.TenantQuotaGuard;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.DeadLetterAlerter;
import com.bory.dataproc.outbound.service.OutboundSubmission;
import com.bory.dataproc.outbound.service.OutboundSubmissionService;
import com.sun.net.httpserver.HttpServer;

/**
 * 安全与限额护栏（交付文档 05/06 章列的四个必测场景）。
 *
 * <ol>
 *   <li>目标是内网字面量、或 3xx 把人往内网引 —— 两种都要拒；</li>
 *   <li>响应体超上限时按上限截断/拒绝，不许「先整包读进内存再说」；</li>
 *   <li>超时之后舱壁许可必须回到池子，后续请求照常放行；</li>
 *   <li>并发超出舱壁时快速拒绝并退回队列（退还 attempt_no），而不是排队把租约耗干。</li>
 * </ol>
 *
 * <p>每条都是「先种一个坏值，断言谓词真的会炸」，并配采集范围下限：实现被改成永远放行时用例会红，
 * 用例被改成空跑时下限会先报错。
 *
 * <p>HTTP 挡板用 JDK 自带的 {@link HttpServer}：离线仓库里没有 mockwebserver
 * （{@code ~/.m2/repository/com/squareup/okhttp3} 下只有 okhttp-bom），换库不换结论 ——
 * 要证的是本机发出的真实 TCP 行为。
 *
 * @author bory
 */
@DisplayName("外呼安全护栏：SSRF / 响应上限 / 舱壁不泄漏 / 快速拒绝")
class OutboundSecurityGuardTest
{
    private static HttpServer server;
    private static int port;

    private static final AtomicInteger okHits = new AtomicInteger();
    private static final AtomicInteger slowHits = new AtomicInteger();
    private static final AtomicInteger bigHits = new AtomicInteger();
    private static final AtomicInteger chunkedHits = new AtomicInteger();

    /** 3MB 正文：远大于用例设的 64KB 上限 */
    private static final int HUGE_BYTES = 3 * 1024 * 1024;

    private OutboundProperties props;
    private CanonicalJson json;
    private UrlSecurityValidator strictValidator;
    private OutboundTestHarness db;
    private OutboundBulkhead bulkhead;
    private OutboundApiExecutor executor;
    private ApiOutboundFacade facade;

    @BeforeAll
    static void startStub() throws Exception
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 128);

        server.createContext("/ok", exchange ->
        {
            okHits.incrementAndGet();
            write(exchange, 200, "{\"pong\":true}".getBytes(StandardCharsets.UTF_8));
        });

        server.createContext("/slow", exchange ->
        {
            slowHits.incrementAndGet();
            try
            {
                Thread.sleep(1_500L);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
            }
            write(exchange, 200, "{\"late\":true}".getBytes(StandardCharsets.UTF_8));
        });

        // 声明了 Content-Length 的超大响应：应该直接放弃读取
        server.createContext("/big", exchange ->
        {
            bigHits.incrementAndGet();
            exchange.getResponseHeaders().add("Content-Length", String.valueOf(HUGE_BYTES));
            try
            {
                exchange.sendResponseHeaders(200, HUGE_BYTES);
                try (OutputStream os = exchange.getResponseBody())
                {
                    os.write(new byte[HUGE_BYTES]);
                }
            }
            catch (IOException e)
            {
                // 客户端提前收手是期望行为
            }
        });

        // 分块（无 Content-Length）的超大响应：只能边读边判，靠读取上限自己停
        server.createContext("/chunked", exchange ->
        {
            chunkedHits.incrementAndGet();
            try
            {
                exchange.sendResponseHeaders(200, 0L);
                try (OutputStream os = exchange.getResponseBody())
                {
                    byte[] block = new byte[64 * 1024];
                    for (int i = 0; i < HUGE_BYTES / block.length; i++)
                    {
                        os.write(block);
                    }
                }
            }
            catch (IOException e)
            {
                // 同上
            }
        });

        // 云元数据地址：SSRF 最常见的落点
        server.createContext("/redirect-private", exchange ->
        {
            exchange.getResponseHeaders().add("Location", "http://169.254.169.254/latest/meta-data/");
            exchange.sendResponseHeaders(302, -1);
        });

        // 落点是本机（等价于内网）：用来同时证明「不跟随重定向」与「落点也判了」
        server.createContext("/redirect-loopback", exchange ->
        {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + port + "/ok");
            exchange.sendResponseHeaders(302, -1);
        });

        // 落点是公网：区分「拦住内网」和「压根没看落点」
        server.createContext("/redirect-public", exchange ->
        {
            exchange.getResponseHeaders().add("Location", "http://93.184.216.34/next");
            exchange.sendResponseHeaders(302, -1);
        });

        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        port = server.getAddress().getPort();
    }

    private static void write(com.sun.net.httpserver.HttpExchange exchange, int status, byte[] body)
    {
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        try
        {
            exchange.sendResponseHeaders(status, body.length);
            try (OutputStream os = exchange.getResponseBody())
            {
                os.write(body);
            }
        }
        catch (IOException e)
        {
            // 客户端已断开，不影响断言
        }
    }

    @AfterAll
    static void stopStub()
    {
        server.stop(0);
    }

    @BeforeEach
    void setUp()
    {
        okHits.set(0);
        slowHits.set(0);
        bigHits.set(0);
        chunkedHits.set(0);
        props = new OutboundProperties();
        props.getHttp().setAllowedPorts(List.of(80, 443, port));
        props.getHttp().setMaxResponseBytes(DataSize.ofKilobytes(64));
        json = new CanonicalJson();
        strictValidator = new UrlSecurityValidator(props.getHttp());
    }

    @AfterEach
    void tearDown()
    {
        if (executor != null)
        {
            executor.close();
            executor = null;
        }
        if (db != null)
        {
            db.close();
            db = null;
        }
    }

    /** 生产 DDL + 真 Mapper + 真 facade：与闭环用例同一套夹具，不另造替身 */
    private void wireGateway()
    {
        wireGateway(2000, 50);
    }

    /** 舱壁额度在构造时就固化（它是启动调优项，不是热更项），所以必须建前配置 */
    private void wireGateway(int globalPermits, int perHostPermits)
    {
        db = OutboundTestHarness.open("guard_" + System.nanoTime());
        props = db.props;
        props.getHttp().setAllowedPorts(List.of(80, 443, port));
        props.getHttp().setMaxResponseBytes(DataSize.ofKilobytes(64));
        props.getPolicy().getTenantAllowlist().put("T_GUARD", List.of("127.0.0.1"));
        props.getRetry().setJitterRatio(0.0D);
        props.getRetry().setMaxAttempts(3);
        props.getRetry().setBaseDelay(Duration.ofSeconds(30));
        props.getBulkhead().setGlobalPermits(globalPermits);
        props.getBulkhead().setPerHostPermits(perHostPermits);

        UrlSecurityValidator tolerant = db.loopbackTolerantValidator();
        TargetPolicy policy = new AllowlistTargetPolicy(props, tolerant);
        TenantQuotaGuard quota = new TenantQuotaGuard(props);
        bulkhead = new OutboundBulkhead(props.getBulkhead());
        executor = new OutboundApiExecutor(props, tolerant, json, List.of(new ApiAuthRouter(List.of())));
        OutboundSubmissionService submission = new OutboundSubmissionService(props, policy, quota,
                db.taskMapper, db.outboxMapper, json);
        facade = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper, submission, executor, bulkhead,
                json, new DeadLetterAlerter(props), new ApiAuthRouter(List.of()));
    }

    // ==========================================================================
    // 场景 a：内网字面量 + 重定向到内网
    // ==========================================================================

    @Test
    @DisplayName("SSRF：内网字面量、协议降级、越界端口逐条被拒")
    void privateAndIllegalTargetsAreRejected()
    {
        record Bad(String url, String code)
        {
        }
        List<Bad> bad = List.of(
                new Bad("http://127.0.0.1/hook", "ADDRESS_BLOCKED"),
                new Bad("http://10.1.2.3/hook", "ADDRESS_BLOCKED"),
                new Bad("http://172.16.5.5/hook", "ADDRESS_BLOCKED"),
                new Bad("http://192.168.1.1:443/hook", "ADDRESS_BLOCKED"),
                new Bad("http://169.254.169.254/latest/meta-data/", "ADDRESS_BLOCKED"),
                new Bad("http://0.0.0.0/hook", "ADDRESS_BLOCKED"),
                new Bad("http://[::1]/hook", "ADDRESS_BLOCKED"),
                new Bad("http://[fc00::dead:beef]/hook", "ADDRESS_BLOCKED"),
                new Bad("http://[::ffff:127.0.0.1]/hook", "ADDRESS_BLOCKED"),
                new Bad("http://100.100.100.200/hook", "ADDRESS_BLOCKED"),
                new Bad("http://例え.jp:8080/hook", "PORT_NOT_ALLOWED"),
                new Bad("http://nonexistent-host-for-bory.invalid/hook", "DNS_UNRESOLVED"),
                new Bad("http://admin:pass@10.0.0.9/hook", "USERINFO_NOT_ALLOWED"),
                new Bad("http://localhost:8080/hook", "PORT_NOT_ALLOWED"),
                new Bad("http://example.com:6379/hook", "PORT_NOT_ALLOWED"),
                new Bad("file:///etc/passwd", "SCHEME_NOT_ALLOWED"),
                new Bad("gopher://127.0.0.1:11211/", "SCHEME_NOT_ALLOWED"));
        assertTrue(bad.size() >= 12, "SSRF 用例采集范围异常，条数=" + bad.size());

        for (Bad b : bad)
        {
            UrlSecurityValidator.TargetRejectedException e =
                    assertThrows(UrlSecurityValidator.TargetRejectedException.class,
                            () -> strictValidator.validate(b.url()),
                            "这条本该被拦住: " + b.url());
            assertEquals(b.code(), e.code(), b.url() + " 命中了错误的拒绝码");
        }

        // 反例自证：deny 表不能是「全都拦」，否则上面一片绿毫无意义
        assertFalse(strictValidator.isBlockedAddress(addr(8, 8, 8, 8)), "公网地址被判成内网，deny 表全杀");
        assertFalse(strictValidator.isBlockedAddress(addr(93, 184, 216, 34)), "公网地址被判成内网");
        assertTrue(strictValidator.isBlockedAddress(addr(10, 0, 0, 1)));
        assertTrue(strictValidator.isBlockedAddress(addr(100, 64, 0, 1)), "CGNAT 段应在默认拒绝清单里");
        assertTrue(strictValidator.denyCidrCount() >= 14, "默认拒绝清单被削弱: " + strictValidator.denyCidrCount());

        // 配置里的 deny-cidrs 是追加而非替换
        OutboundProperties extra = new OutboundProperties();
        extra.getHttp().setDenyCidrs(List.of("203.0.113.0/24"));
        UrlSecurityValidator appended = new UrlSecurityValidator(extra.getHttp());
        assertTrue(appended.isBlockedAddress(addr(203, 0, 113, 7)), "deny-cidrs 追加没生效");
        assertTrue(appended.denyCidrCount() > extra.getHttp().getDenyCidrs().size(),
                "追加语义丢失：默认段被替换掉了: " + appended.denyCidrCount());

        // URL 长度上限也是护栏的一部分（超长 URL 常用于绕日志与缓冲区）
        OutboundProperties shortUrl = new OutboundProperties();
        shortUrl.getHttp().setMaxUrlLength(64);
        UrlSecurityValidator capped = new UrlSecurityValidator(shortUrl.getHttp());
        assertEquals("URL_TOO_LONG",
                assertThrows(UrlSecurityValidator.TargetRejectedException.class,
                        () -> capped.validate("http://example.com/" + "a".repeat(200))).code());
    }

    @Test
    @DisplayName("3xx：既不自动跟随，重定向落点是内网要单独报错")
    void redirectIntoPrivateNetworkIsRejected()
    {
        wireGateway();

        OutboundResult toMetadata = executor.execute(get("http://127.0.0.1:" + port + "/redirect-private"));
        assertEquals(OutboundOutcome.REDIRECT_NOT_FOLLOWED, toMetadata.outcome(),
                "3xx 不能当成功：" + toMetadata.summarize());
        assertEquals("REDIRECT_TARGET_BLOCKED", toMetadata.errorCode(),
                "落点是链路本地元数据地址，必须单独报错，实际=" + toMetadata.errorCode());
        assertFalse(toMetadata.success());
        assertTrue(toMetadata.outcome().isPolicyRejection(), "重定向拒绝必须归入不可重试的策略拒绝");

        int before = okHits.get();
        OutboundResult toLoopback = executor.execute(get("http://127.0.0.1:" + port + "/redirect-loopback"));
        assertEquals(OutboundOutcome.REDIRECT_NOT_FOLLOWED, toLoopback.outcome());
        assertEquals("REDIRECT_TARGET_BLOCKED", toLoopback.errorCode());
        assertEquals(before, okHits.get(), "重定向被自动跟随了（Redirect.NEVER 失效）");

        // 落点是公网时也只能报「未跟随」，用来证明 REDIRECT_TARGET_BLOCKED 不是恒定值
        OutboundResult toPublic = executor.execute(get("http://127.0.0.1:" + port + "/redirect-public"));
        assertEquals(OutboundOutcome.REDIRECT_NOT_FOLLOWED, toPublic.outcome());
        assertEquals("REDIRECT_NOT_FOLLOWED", toPublic.errorCode(),
                "公网落点却报了内网码，说明错误码是写死的");
    }

    // ==========================================================================
    // 场景 b：响应上限
    // ==========================================================================

    @Test
    @DisplayName("超大响应：声明长度的直接不读，分块的按上限截断且不当成功")
    void oversizedResponseIsCappedNotBuffered()
    {
        wireGateway();

        long t0 = System.nanoTime();
        OutboundResult declared = executor.execute(get("http://127.0.0.1:" + port + "/big"));
        long declaredMs = (System.nanoTime() - t0) / 1_000_000L;
        assertTrue(declared.responseBytes() <= 64 * 1024,
                "声明了 Content-Length 的 3MB 响应被整包读了: " + declared.responseBytes());
        assertFalse(declared.success(), "超限响应不得记为成功");
        assertTrue(declared.truncated(), "越限却没打截断标记: " + declared.summarize());
        assertTrue(declaredMs < 1000L, "耗时 " + declaredMs + "ms，说明在整包收流而不是按上限收手");

        OutboundResult chunked = executor.execute(get("http://127.0.0.1:" + port + "/chunked"));
        assertFalse(chunked.success(), "分块超限响应不得记为成功");
        assertTrue(chunked.truncated(), "分块响应越过上限必须标记截断");
        assertEquals(OutboundOutcome.RESPONSE_TRUNCATED, chunked.outcome(),
                "2xx 但被截断，不能记 OK：" + chunked.summarize());
        assertTrue(chunked.responseBytes() <= 64 * 1024, "缓冲越过了上限: " + chunked.responseBytes() + " 字节");
        if (chunked.body() != null)
        {
            assertTrue(chunked.body().length() <= 64 * 1024, "body 字符串超过上限");
        }
        assertEquals(1, bigHits.get(), "超大响应只应发起一次请求");
        assertEquals(1, chunkedHits.get());

        // 上限之下的正常响应必须完好，否则「截断」就成了万能挡箭牌
        OutboundResult small = executor.execute(get("http://127.0.0.1:" + port + "/ok"));
        assertTrue(small.success(), "小响应被误伤: " + small.summarize());
        assertFalse(small.truncated());
        assertTrue(small.body().contains("pong"));
    }

    // ==========================================================================
    // 场景 c：超时后许可归还
    // ==========================================================================

    @Test
    @DisplayName("超时不吞舱壁许可：后续请求照样挤得出去")
    void timeoutReleasesPermits()
    {
        wireGateway(8, 4);

        int globalBefore = bulkhead.availableGlobal();
        int hostBefore = bulkhead.availableHost("127.0.0.1");
        assertEquals(8, globalBefore, "全局许可基线不对，后面的比较全是假的");

        ApiOutboundTask slow = facade.submit(submission("KEY-TIMEOUT", "/slow", Duration.ofMillis(200)));
        ApiOutboundFacade.ClaimedTask claimed = facade.claim(slow.getTaskId());
        assertNotNull(claimed);
        OutboundResult r = facade.runClaimed(claimed);
        assertEquals(OutboundOutcome.TIMEOUT, r.outcome(), "实际=" + r.summarize());
        assertNotNull(r.errorCode());
        assertTrue(r.errorCode().contains("TIMEOUT"), "错误码要能指认超时: " + r.errorCode());

        // 归还必须同栈完成：runClaimed 返回时许可已回到池子
        assertEquals(globalBefore, bulkhead.availableGlobal(), "全局许可漏了，跑几次就把整机打死");
        assertEquals(hostBefore, bulkhead.availableHost("127.0.0.1"), "单主机许可漏了");

        ApiOutboundTask next = facade.submit(submission("KEY-AFTER-TIMEOUT", "/ok", Duration.ofSeconds(3)));
        ApiOutboundFacade.ClaimedTask c2 = facade.claim(next.getTaskId());
        assertNotNull(c2, "超时之后新任务连领取都失败了");
        OutboundResult second = facade.runClaimed(c2);
        assertTrue(second.success(), "超时之后新请求被饿死：" + second.summarize());
        assertEquals(1, slowHits.get(), "慢接口应只被命中一次");
        assertEquals(1, okHits.get(), "超时之后的请求必须真的发出去");
    }

    // ==========================================================================
    // 场景 d：舱壁打满时快速拒绝
    // ==========================================================================

    @Test
    @DisplayName("并发超出舱壁：立刻拒绝并退还 attempt_no，不排队把租约耗干")
    void bulkheadSaturationFailsFast() throws Exception
    {
        wireGateway(1, 1);

        ApiOutboundTask holder = facade.submit(submission("KEY-HOLD", "/slow", Duration.ofSeconds(5)));
        ApiOutboundTask blocked = facade.submit(submission("KEY-BLOCK", "/ok", Duration.ofSeconds(5)));

        Thread busy = Thread.ofVirtual().start(() ->
        {
            ApiOutboundFacade.ClaimedTask c = facade.claim(holder.getTaskId());
            if (c != null)
            {
                facade.runClaimed(c);
            }
        });
        long deadline = System.currentTimeMillis() + 5_000L;
        while (bulkhead.availableGlobal() > 0 && System.currentTimeMillis() < deadline)
        {
            Thread.onSpinWait();
        }
        assertEquals(0, bulkhead.availableGlobal(), "占位线程没吃满许可，用例失去意义");

        ApiOutboundFacade.ClaimedTask c2 = facade.claim(blocked.getTaskId());
        assertNotNull(c2);
        long t0 = System.nanoTime();
        OutboundResult rejected = facade.runClaimed(c2);
        long costMs = (System.nanoTime() - t0) / 1_000_000L;

        assertEquals(OutboundOutcome.REJECTED_BULKHEAD, rejected.outcome(), "实际=" + rejected.summarize());
        assertTrue(costMs < 500L, "等待了 " + costMs + "ms，舱壁失去快速失败的意义");
        assertEquals(0, okHits.get(), "被拒绝的请求不该打到对端，实际命中=" + okHits.get());

        ApiOutboundTask back = db.taskMapper.selectById(blocked.getTaskId());
        assertEquals("RETRY_WAIT", back.getStatus(), "本地挤压不该把任务判死");
        assertEquals(0, back.getAttemptNo(), "本地造成的失败必须退还本次 attempt_no，否则高峰会把好任务打进 DLQ");
        assertEquals("BULKHEAD_FULL", back.getLastErrorCode());
        assertNotNull(back.getNextRetryTime(), "退回队列要给出下一次时刻");

        busy.join(10_000L);
        assertFalse(busy.isAlive(), "占位线程没结束，说明许可归还路径卡死");
        assertEquals(1, bulkhead.availableGlobal(), "全部结束后许可应归还");
        assertEquals(1, bulkhead.availableHost("127.0.0.1"));
    }

    @Test
    @DisplayName("舱壁主机表有界：海量主机名不能把表撑爆")
    void bulkheadHostTableIsBounded()
    {
        OutboundProperties p = new OutboundProperties();
        p.getBulkhead().setGlobalPermits(100);
        p.getBulkhead().setPerHostPermits(2);
        p.getBulkhead().setHostCacheMaxSize(32);
        OutboundBulkhead b = new OutboundBulkhead(p.getBulkhead());
        int sprayed = 500;
        assertTrue(sprayed > p.getBulkhead().getHostCacheMaxSize() * 4, "用例本身要先够触发淘汰的量");
        for (int i = 0; i < sprayed; i++)
        {
            String host = "h" + i + ".example.com";
            assertTrue(b.tryAcquire(host), "第 " + i + " 个主机获取许可失败");
            b.release(host);
        }
        assertTrue(b.hostTableSize() <= 64, "主机表随主机名线性增长: " + b.hostTableSize());
        assertEquals(100, b.availableGlobal(), "淘汰条目时把全局许可一起漏掉了");
    }

    @Test
    @DisplayName("舱壁主机表 TTL 过期不重置在途许可")
    void bulkheadTtlDoesNotOverAdmit() throws Exception
    {
        OutboundProperties p = new OutboundProperties();
        p.getBulkhead().setGlobalPermits(10);
        p.getBulkhead().setPerHostPermits(1);
        p.getBulkhead().setHostCacheExpire(Duration.ofMillis(30));
        OutboundBulkhead b = new OutboundBulkhead(p.getBulkhead());

        String host = "slow.example.com";
        assertTrue(b.tryAcquire(host), "首次获取许可应成功");
        Thread.sleep(80L);
        assertEquals(0, b.availableHost(host), "在途许可不应被 TTL 重建");
        assertFalse(b.tryAcquire(host), "TTL 过期后重建满额 permit 导致同 host 超限");
        assertEquals(9, b.availableGlobal(), "被拒请求占用的全局许可必须归还");

        b.release(host);
        assertEquals(10, b.availableGlobal(), "在途请求归还后全局许可必须恢复");
        assertEquals(1, b.availableHost(host), "在途请求归还后单 host 许可必须恢复");
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    private OutboundRequest get(String url)
    {
        return new OutboundRequest(url, "GET", Map.of(), null, null, Duration.ofSeconds(5), null, null);
    }

    private OutboundSubmission submission(String key, String path, Duration timeout)
    {
        return new OutboundSubmission("T_GUARD", "GUARD", "TRACE-" + key, key,
                new OutboundRequest("http://127.0.0.1:" + port + path, "POST",
                        Map.of("X-Outbound-Case", "guard"), Map.of(), Map.of("k", "v"),
                        timeout, null, null), 3);
    }

    private static InetAddress addr(int a, int b, int c, int d)
    {
        try
        {
            return InetAddress.getByAddress(new byte[] { (byte) a, (byte) b, (byte) c, (byte) d });
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }
}
