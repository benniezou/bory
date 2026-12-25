package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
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
import com.bory.dataproc.outbound.service.OutboxRelay;
import com.bory.dataproc.outbound.service.RetentionCleaner;
import com.bory.dataproc.outbound.task.OutboundRetryScheduler;
import com.sun.net.httpserver.HttpServer;

/**
 * 最短闭环真跑一遍：投递 → 行 PENDING → 领取（互斥）→ 执行（打本机 stub）→ fencing 落终态。
 *
 * <p>覆盖 P-06 的全部要点：MySQL 三段式领取、领取先提交再发请求、结果写入带 fencing、
 * 影响行数 0 必须被识别成「别人接管了」。
 *
 * <p>HTTP 层用 JDK 自带 {@link HttpServer} 而不是 MockWebServer：本仓离线仓库里没有
 * okhttp/mockwebserver 4.12.0 的 jar（只有 okHttp 的 bom 目录），加依赖会让构建依赖外网。
 * stub 只负责「真实监听端口 + 真实响应 + 可数命中次数」，被测代码仍然是完整的执行器与真实 TCP。
 *
 * @author bory
 */
@DisplayName("外呼网关闭环：投递-领取-执行-fencing 落库")
class OutboundClosedLoopTest
{
    private static HttpServer server;
    private static int port;

    private OutboundTestHarness db;
    private OutboundProperties props;
    private ApiOutboundFacade facade;
    private ApiOutboundFacade otherWorker;
    private OutboundRetryScheduler scheduler;
    private TenantQuotaGuard quota;
    private OutboundBulkhead bulkhead;
    private RecordingAlerter alerter;
    private CanonicalJson json;
    private UrlSecurityValidator validator;

    /** stub 行为开关 */
    private enum Mode
    {
        OK, SERVER_ERROR, SLOW, BIG, REDIRECT_PRIVATE
    }

    private static volatile Mode mode = Mode.OK;
    private static final AtomicInteger hits = new AtomicInteger();
    private static volatile String lastBody = "";
    private static volatile Map<String, String> lastHeaders = Map.of();

    @BeforeAll
    static void startStub() throws Exception
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 128);
        port = server.getAddress().getPort();
        server.createContext("/hook", exchange ->
        {
            hits.incrementAndGet();
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            // com.sun HttpServer 把头名规范化成 "X-outbound-tenant"，比较一律用小写键，
            // 否则断言会因为大小写假失败
            lastHeaders = Map.copyOf(exchange.getRequestHeaders().entrySet().stream()
                    .collect(java.util.stream.Collectors.toMap(e -> e.getKey().toLowerCase(java.util.Locale.ROOT),
                            e -> e.getValue().isEmpty() ? "" : e.getValue().get(0), (a, b) -> a)));
            byte[] body;
            switch (mode)
            {
                case SERVER_ERROR ->
                {
                    body = "{\"error\":\"boom\"}".getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(500, body.length);
                }
                case SLOW ->
                {
                    try
                    {
                        Thread.sleep(3000L);
                    }
                    catch (InterruptedException e)
                    {
                        Thread.currentThread().interrupt();
                    }
                    body = "{\"late\":true}".getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, body.length);
                }
                case BIG ->
                {
                    StringBuilder sb = new StringBuilder("{\"data\":\"");
                    sb.append("x".repeat(200_000));
                    sb.append("\"}");
                    body = sb.toString().getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, body.length);
                }
                case REDIRECT_PRIVATE ->
                {
                    exchange.getResponseHeaders().add("Location", "http://192.168.1.25/internal");
                    exchange.sendResponseHeaders(302, -1);
                    return;
                }
                default ->
                {
                    body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, body.length);
                }
            }
            try (OutputStream os = exchange.getResponseBody())
            {
                os.write(body);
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

    @BeforeEach
    void setUp()
    {
        mode = Mode.OK;
        hits.set(0);
        db = OutboundTestHarness.open("gw_" + System.nanoTime());
        props = db.props;
        // stub 用的是临时端口，加进白名单正好也验证配置真的生效（而不是代码里写死）
        props.getHttp().setAllowedPorts(List.of(80, 443, port));
        props.getPolicy().getTenantAllowlist().put("T_LOOP", List.of("127.0.0.1"));
        props.getRetry().setBatchSize(20);
        props.getRetry().setMaxAttempts(3);
        props.getRetry().setLeaseSeconds(300);
        props.getRetry().setBaseDelay(Duration.ofSeconds(30));
        props.getRetry().setMultiplier(3.0D);
        props.getRetry().setMaxDelay(Duration.ofMinutes(5));
        props.getRetry().setJitterRatio(0.0D);
        props.getRetry().setPollInterval(Duration.ofMillis(20));

        json = new CanonicalJson();
        validator = db.loopbackTolerantValidator();
        TargetPolicy policy = new AllowlistTargetPolicy(props, validator);
        quota = new TenantQuotaGuard(props);
        bulkhead = new OutboundBulkhead(props.getBulkhead());
        OutboundApiExecutor executor = new OutboundApiExecutor(props, validator, json,
                List.of(new ApiAuthRouter(List.of())));
        OutboundSubmissionService submission = new OutboundSubmissionService(props, policy, quota,
                db.taskMapper, db.outboxMapper, json);
        alerter = new RecordingAlerter(props);
        facade = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper, submission, executor, bulkhead,
                json, alerter, new ApiAuthRouter(List.of()));
        otherWorker = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper, submission, executor,
                bulkhead, json, alerter, new ApiAuthRouter(List.of()));
        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        RetentionCleaner cleaner = new RetentionCleaner(db.taskMapper, db.attemptMapper, db.outboxMapper, props);
        scheduler = new OutboundRetryScheduler(facade, props, relay, cleaner);
    }

    @AfterEach
    void tearDown()
    {
        db.close();
    }

    private OutboundSubmission submission(String idempotencyKey)
    {
        return new OutboundSubmission("T_LOOP", "MANUAL", "TRACE-1", idempotencyKey,
                new OutboundRequest("http://127.0.0.1:" + port + "/hook", "POST",
                        // 自定义头只认 x-outbound- 前缀；authorization 是「必须被丢掉」的反例
                        Map.of("X-Outbound-Tenant", "T_LOOP", "X-Plain", "quiet",
                                "Authorization", "Bearer smuggled-secret"), Map.of("a", "1"),
                        Map.of("orderNo", "SO-001"), Duration.ofSeconds(3), null, null), 3);
    }

    // ==========================================================================

    @Test
    @DisplayName("投递落库：任务 PENDING + Outbox 同事务写入")
    void submitPersistsTaskAndOutbox()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-1"));
        assertNotNull(task.getTaskId(), "雪花主键必须由 MP 生成");
        assertTrue(String.valueOf(task.getTaskId()).length() >= 16,
                "雪花 id 位数异常（应为 Long 量级）: " + task.getTaskId());
        assertEquals("PENDING", task.getStatus());
        assertEquals(0, task.getAttemptNo());
        assertEquals("127.0.0.1", task.getTargetHost());
        assertEquals(port, task.getTargetPort());
        assertEquals("application/json", task.getBodyContentType());
        assertEquals(64, task.getBodySha256().length(), "签名基准是 body 的 sha256");

        // 独立连接读得到 = 已提交，不是同一会话的可见性
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT status, attempt_no FROM api_outbound_task WHERE task_id = ?"))
        {
            ps.setLong(1, task.getTaskId());
            try (ResultSet rs = ps.executeQuery())
            {
                assertTrue(rs.next(), "提交后其他连接必须能读到该行");
                assertEquals("PENDING", rs.getString(1));
                assertEquals(0, rs.getInt(2));
            }
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }

        List<ApiOutboundOutbox> events = db.outboxMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundOutbox>lambdaQuery()
                        .eq(ApiOutboundOutbox::getTaskId, task.getTaskId()));
        assertEquals(1, events.size(), "Outbox 必须与任务同事务落一行");
        assertEquals("TASK_SUBMITTED", events.get(0).getEventType());
        assertEquals("NEW", events.get(0).getStatus());
    }

    @Test
    @DisplayName("幂等：同 key 二次投递返回原任务，不新建第二条")
    void idempotencyReturnsExistingTask()
    {
        ApiOutboundTask first = facade.submit(submission("KEY-DUP"));
        ApiOutboundTask second = facade.submit(submission("KEY-DUP"));
        assertEquals(first.getTaskId(), second.getTaskId());
        Long total = db.taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundTask>lambdaQuery()
                        .eq(ApiOutboundTask::getIdempotencyKey, "KEY-DUP"));
        assertEquals(1L, total, "幂等键命中却新建了行，等于对端会被打两次");
    }

    @Test
    @DisplayName("领取互斥 + 先提交再发请求 + fencing 落 SUCCESS（P-06 主链路）")
    void claimIsExclusiveAndResultIsFenced()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-2"));
        Long id = task.getTaskId();

        List<Long> due = facade.dueTaskIds(20);
        assertTrue(due.contains(id), "投递后 next_retry_time=now，必须在候选里；实际=" + due);

        ApiOutboundFacade.ClaimedTask claimed = facade.claim(id);
        assertNotNull(claimed, "第一次领取必须成功");
        assertEquals(1, claimed.attemptNo(), "attempt_no 在领取时自增");
        assertEquals(claimed.leaseToken(), claimed.task().getLeaseToken());

        // ① 领取已提交：别的连接看到的是 RUNNING + 本机租约令牌
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT status, lease_token, attempt_no FROM api_outbound_task WHERE task_id = ?"))
        {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery())
            {
                assertTrue(rs.next());
                assertEquals("RUNNING", rs.getString(1), "HTTP 还没发，租约就必须已提交");
                assertEquals(claimed.leaseToken(), rs.getString(2));
                assertEquals(1, rs.getInt(3));
            }
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }

        // ② 第二个 worker 抢同一行：条件 UPDATE 必须 0 行
        assertNull(otherWorker.claim(id), "同一行被两个 worker 同时领到，租约形同虚设");

        // ③ 执行 + fencing 落库
        OutboundResult r = facade.runClaimed(claimed);
        assertTrue(r.success(), "闭环应当跑通，实际=" + r.summarize());
        assertEquals(OutboundOutcome.OK, r.outcome());
        assertEquals(1, hits.get(), "stub 必须被真实命中一次");
        assertTrue(lastBody.contains("SO-001"), "落库的报文要按原样发出，实际=" + lastBody);
        assertEquals("T_LOOP", lastHeaders.get("x-outbound-tenant"),
                "白名单内的自定义头必须随落库报文原样发出，实际=" + lastHeaders);
        // 凭据类头既不得发出，也不得进任务表（它会跟着审计日志一起泄露）
        assertFalse(lastHeaders.containsKey("authorization"), "authorization 竟然透传给了对端");
        assertFalse(lastHeaders.containsKey("x-plain"), "非 x-outbound- 前缀的头应被白名单丢弃");
        String stored = db.taskMapper.selectById(id).getRequestHeaders();
        assertFalse(stored.toLowerCase().contains("authorization"), "凭据头落库了: " + stored);
        assertFalse(stored.contains("smuggled-secret"), "凭据值落库了: " + stored);

        ApiOutboundTask after = db.taskMapper.selectById(id);
        assertEquals("SUCCESS", after.getStatus());
        assertEquals(200, after.getLastStatusCode());
        assertEquals("OK", after.getLastOutcome());
        assertNull(after.getLeaseToken(), "终态必须清空租约令牌，否则清扫任务会误判");
        assertTrue(after.getDurationMs() >= 0);

        List<ApiOutboundAttempt> attempts = db.attemptMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundAttempt>lambdaQuery()
                        .eq(ApiOutboundAttempt::getTaskId, id));
        assertEquals(1, attempts.size(), "每次执行都要留一条尝试轨迹");
        assertEquals(1, attempts.get(0).getAttemptNo());
        assertEquals("OK", attempts.get(0).getOutcome());
        assertEquals(200, attempts.get(0).getStatusCode());

        // ④ 旧令牌再写一次：必须 0 行（租约已释放）
        int stale = db.taskMapper.finishSuccess(id, "stale-token-" + System.nanoTime(), 200, "OK", 1, 0, 1);
        assertEquals(0, stale, "fencing 失效：过期令牌仍能改写终态");
        assertEquals("SUCCESS", db.taskMapper.selectById(id).getStatus());
    }

    @Test
    @DisplayName("5xx 退避重试；超过 max_attempts 落 DEAD_LETTER 并告警一次")
    void retryThenDeadLetterWithAlert()
    {
        mode = Mode.SERVER_ERROR;
        props.getRetry().setMaxAttempts(2);
        ApiOutboundTask task = facade.submit(submission("KEY-3"));
        Long id = task.getTaskId();

        ApiOutboundFacade.ClaimedTask first = facade.claim(id);
        assertNotNull(first);
        OutboundResult r1 = facade.runClaimed(first);
        assertEquals(OutboundOutcome.HTTP_5XX, r1.outcome());

        ApiOutboundTask afterFirst = db.taskMapper.selectById(id);
        assertEquals("RETRY_WAIT", afterFirst.getStatus());
        assertEquals(1, afterFirst.getAttemptNo());
        assertNotNull(afterFirst.getNextRetryTime());
        assertTrue(afterFirst.getNextRetryTime().after(new Date()),
                "退避没生效：next_retry_time 仍是过去时刻");
        assertFalse(facade.dueTaskIds(20).contains(id), "未到期的行不得再被领取");

        // 模拟时间流逝：把到期时刻提前（真实环境靠轮询等到期）
        forceDue(id);
        assertTrue(facade.dueTaskIds(20).contains(id), "到期后应重新进入候选");
        ApiOutboundFacade.ClaimedTask second = facade.claim(id);
        assertNotNull(second);
        assertEquals(2, second.attemptNo());
        facade.runClaimed(second);

        ApiOutboundTask dead = db.taskMapper.selectById(id);
        assertEquals("DEAD_LETTER", dead.getStatus(), "耗尽次数要有明确落点，不能笼统写 FAILED");
        assertEquals(2, hits.get(), "两次真实外呼");
        assertEquals(1, alerter.count(), "死信告警要发出且只发一条（窗口聚合）");
        assertEquals(2, db.attemptMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundAttempt>lambdaQuery()
                        .eq(ApiOutboundAttempt::getTaskId, id)), "两条尝试都要留轨迹");
    }

    @Test
    @DisplayName("调度器轮询：一批任务全部跑完且不重复派发")
    void schedulerDrainsBatchOnce()
    {
        for (int i = 0; i < 3; i++)
        {
            facade.submit(submission("KEY-POLL-" + i));
        }
        scheduler.pollDueTasks();
        awaitStatus(3, "SUCCESS", 5000L);

        assertEquals(3, hits.get(), "三条任务各命中一次");
        assertEquals(3L, db.taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundTask>lambdaQuery()
                        .eq(ApiOutboundTask::getStatus, "SUCCESS")));
        hits.set(0);
        scheduler.pollDueTasks();
        assertEquals(0, hits.get(), "已成功任务被重复领取/重复发送");
        assertTrue(scheduler.dispatchedTotal() >= 3, "派发计数异常: " + scheduler.dispatchedTotal());
    }

    @Test
    @DisplayName("租约超时回收：worker 崩溃后任务能回到队列且退还本次 attempt")
    void expiredLeaseIsReclaimed()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-LEASE"));
        Long id = task.getTaskId();
        ApiOutboundFacade.ClaimedTask claimed = facade.claim(id);
        assertNotNull(claimed);

        // 把租约推到过去（等价于 worker 卡死/崩溃后时间流逝）
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE api_outbound_task SET lock_until = DATEADD('SECOND', -600, CURRENT_TIMESTAMP(3))"
                             + " WHERE task_id = ?"))
        {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }

        int reclaimed = facade.reclaimExpiredLeases(db.taskMapper.selectDbNow());
        assertEquals(1, reclaimed);
        ApiOutboundTask back = db.taskMapper.selectById(id);
        assertEquals("RETRY_WAIT", back.getStatus());
        assertEquals(0, back.getAttemptNo(), "本地没跑完的一次不该计入对端失败次数");
        assertEquals("LEASE_EXPIRED", back.getLastErrorCode());
        assertNull(back.getLeaseToken());

        // 别的实例此时才敢接手
        assertNotNull(facade.claim(id), "回收后必须可被重新领取");
    }

    @Test
    @DisplayName("运维重推：只允许终态回到 PENDING；在途行不许改")
    void replayOnlyFromTerminal()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-REPLAY"));
        Long id = task.getTaskId();
        assertEquals(0, facade.requeueForReplay(id, "admin"), "PENDING 不是终态，不该能被重推");

        assertNotNull(facade.claim(id));
        assertEquals(0, facade.requeueForReplay(id, "admin"), "RUNNING（在途）不得被重推覆盖");

        try (Connection c = db.newConnection(); Statement st = c.createStatement())
        {
            st.execute("UPDATE api_outbound_task SET status='DEAD_LETTER', lease_token=NULL,"
                    + " lock_owner=NULL, attempt_no=3 WHERE task_id=" + id);
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        assertEquals(1, facade.requeueForReplay(id, "admin"));
        ApiOutboundTask replayed = db.taskMapper.selectById(id);
        assertEquals("PENDING", replayed.getStatus());
        assertEquals(0, replayed.getAttemptNo(), "重推要重新计数，否则一次就又被判死");

        // 取消：在途不许取消
        assertNotNull(facade.claim(id));
        assertEquals(0, facade.cancel(id, "admin"), "在途任务被取消 = 已发出但标记取消，账对不上");
    }

    @Test
    @DisplayName("Outbox 投递：NEW→PUBLISHING→PUBLISHED，重复抢占拿不到行")
    void outboxRelayIsFenced()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX"));
        List<ApiOutboundOutbox> events = db.outboxMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundOutbox>lambdaQuery()
                        .eq(ApiOutboundOutbox::getTaskId, task.getTaskId()));
        assertEquals(1, events.size());
        Long eventId = events.get(0).getId();

        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        assertEquals(0, relay.relayOnce(), "未配置投递通道时不得推进事件状态");
        ApiOutboundOutbox untouched = db.outboxMapper.selectById(eventId);
        assertEquals("NEW", untouched.getStatus());
        assertEquals(0, untouched.getPublishAttempt(), "未配置通道时不得抢占递增尝试次数");

        relay.setPublisher(event -> { });
        assertEquals(1, relay.relayOnce());
        assertEquals("PUBLISHED", db.outboxMapper.selectById(eventId).getStatus());
        assertEquals(0, relay.relayOnce(), "已发布事件被重复投递");

        // 抢占互斥：手动把一行改回 NEW，两个 relay 同时抢，只有一个赢
        try (Connection c = db.newConnection(); Statement st = c.createStatement())
        {
            st.execute("UPDATE api_outbound_outbox SET status='NEW', publish_attempt=0 WHERE id=" + eventId);
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        Date now = db.outboxMapper.selectDbNow();
        assertEquals(1, db.outboxMapper.claimOne(eventId, now));
        assertEquals(0, db.outboxMapper.claimOne(eventId, now), "同一事件被两个实例同时抢走");
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    private void forceDue(Long id)
    {
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE api_outbound_task SET next_retry_time = DATEADD('SECOND', -60, CURRENT_TIMESTAMP(3))"
                             + " WHERE task_id = ?"))
        {
            ps.setLong(1, id);
            assertEquals(1, ps.executeUpdate(), "模拟时间流逝只应命中目标行");
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
    }

    private void awaitStatus(int expected, String status, long timeoutMillis)
    {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        long seen = -1L;
        while (System.currentTimeMillis() < deadline)
        {
            seen = db.taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundTask>lambdaQuery()
                            .eq(ApiOutboundTask::getStatus, status));
            if (seen >= expected)
            {
                return;
            }
            try
            {
                Thread.sleep(20L);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                return;
            }
        }
        fail("等待 " + expected + " 条 " + status + " 超时，实际=" + seen);
    }

    private static void fail(String msg)
    {
        org.junit.jupiter.api.Assertions.fail(msg);
    }

    /** 记录型告警通道：证明聚合真的生效，而不是「日志里好像有」 */
    private static final class RecordingAlerter extends DeadLetterAlerter
    {
        private final List<String> titles = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

        RecordingAlerter(OutboundProperties props)
        {
            super(props);
            setChannel((title, markdown) -> titles.add(title));
        }

        int count()
        {
            return titles.size();
        }
    }
}
