package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import java.util.ArrayList;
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

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.auth.HmacSha256AuthStrategy;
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
        OK, SERVER_ERROR, SLOW, BIG, REDIRECT_PRIVATE, TOO_MANY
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
                case TOO_MANY ->
                {
                    body = "{\"error\":\"slow down\"}".getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    // 刻意用响应头常见的大小写，验证解析对 header 名大小写不敏感
                    exchange.getResponseHeaders().add("Retry-After", "3");
                    exchange.sendResponseHeaders(429, body.length);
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
        if (scheduler != null)
        {
            scheduler.shutdownOnDestroy();
        }
        db.close();
    }

    private OutboundSubmission submission(String idempotencyKey)
    {
        return submission(idempotencyKey, 3);
    }

    private OutboundSubmission submission(String idempotencyKey, Integer maxAttempts)
    {
        return new OutboundSubmission("T_LOOP", "MANUAL", "TRACE-1", idempotencyKey,
                new OutboundRequest("http://127.0.0.1:" + port + "/hook", "POST",
                        // 自定义头只认 x-outbound- 前缀；authorization 是「必须被丢掉」的反例
                        Map.of("X-Outbound-Tenant", "T_LOOP", "X-Plain", "quiet",
                                "Authorization", "Bearer smuggled-secret"), Map.of("a", "1"),
                        Map.of("orderNo", "SO-001"), Duration.ofSeconds(3), null, null), maxAttempts);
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
        // maxAttempts 传 null 走配置默认值；显式值按 DDL 1~20 夹取、不被默认值截断
        ApiOutboundTask task = facade.submit(submission("KEY-3", null));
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
        assertEquals(1, db.outboxMapper.claimOne(eventId, now,
                new Date(now.getTime() + 60_000L), "worker-a"));
        assertEquals(0, db.outboxMapper.claimOne(eventId, now,
                new Date(now.getTime() + 60_000L), "worker-b"), "同一事件被两个实例同时抢走");
        ApiOutboundOutbox claimed = db.outboxMapper.selectById(eventId);
        assertEquals(1, claimed.getPublishAttempt());
        assertEquals("worker-a", claimed.getLeaseOwner());
        assertNotNull(claimed.getLeaseUntil(), "抢占成功后必须写入租约到期时刻");
    }

    @Test
    @DisplayName("Outbox 租约：未过期 PUBLISHING 不被抢占，过期后被回收并递增 attempt")
    void outboxLeaseIsReclaimedAfterExpiry()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-LEASE"));
        Long eventId = singleOutboxId(task.getTaskId());
        Date now = db.outboxMapper.selectDbNow();
        assertEquals(1, db.outboxMapper.claimOne(eventId, now,
                new Date(now.getTime() + 60_000L), "live-worker"));

        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        List<Long> delivered = new ArrayList<>();
        relay.setPublisher(event -> delivered.add(event.getId()));
        assertEquals(0, relay.relayOnce(), "租约未过期的 PUBLISHING 不得被其他实例抢走");
        assertTrue(delivered.isEmpty());
        ApiOutboundOutbox stillLeased = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHING", stillLeased.getStatus());
        assertEquals(1, stillLeased.getPublishAttempt());
        assertEquals("live-worker", stillLeased.getLeaseOwner());
        assertNotNull(stillLeased.getLeaseUntil());

        // 模拟 worker 崩溃后时间流逝：租约推到过去
        updateOutbox("UPDATE api_outbound_outbox SET lease_until ="
                + " DATEADD('SECOND', -60, CURRENT_TIMESTAMP(3)) WHERE id = ?", eventId);

        assertEquals(1, relay.relayOnce(), "租约过期的 PUBLISHING 应被回收并投递");
        assertEquals(List.of(eventId), delivered);
        ApiOutboundOutbox done = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHED", done.getStatus());
        assertEquals(2, done.getPublishAttempt(), "回收必须递增 attempt 以 fencing 旧 worker");
        assertNull(done.getLeaseUntil());
        assertNull(done.getLeaseOwner());
        assertNotNull(done.getPublishTime());
    }

    @Test
    @DisplayName("Outbox 租约：历史 PUBLISHING 且 lease_until 为 NULL 视为已过期可回收")
    void outboxPublishingWithNullLeaseIsReclaimed()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-NULLLEASE"));
        Long eventId = singleOutboxId(task.getTaskId());
        updateOutbox("UPDATE api_outbound_outbox SET status='PUBLISHING', publish_attempt=1,"
                + " lease_until=NULL, lease_owner=NULL WHERE id = ?", eventId);

        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        List<Long> delivered = new ArrayList<>();
        relay.setPublisher(event -> delivered.add(event.getId()));
        assertEquals(1, relay.relayOnce(), "NULL 租约应视为已过期，不能永久卡在 PUBLISHING");
        assertEquals(List.of(eventId), delivered);
        ApiOutboundOutbox done = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHED", done.getStatus());
        assertEquals(2, done.getPublishAttempt());
    }

    @Test
    @DisplayName("Outbox 租约：过期且达到最大尝试次数的 PUBLISHING 收口为 FAILED")
    void expiredPublishingAtMaxAttemptsFails()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-EXHAUSTED"));
        Long eventId = singleOutboxId(task.getTaskId());
        updateOutbox("UPDATE api_outbound_outbox SET status='PUBLISHING', publish_attempt=8,"
                + " lease_until=DATEADD('SECOND', -60, CURRENT_TIMESTAMP(3)), lease_owner='crashed'"
                + " WHERE id = ?", eventId);

        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        List<Long> delivered = new ArrayList<>();
        relay.setPublisher(event -> delivered.add(event.getId()));
        assertEquals(0, relay.relayOnce(), "达到最大尝试次数的过期租约不得继续重投");
        assertTrue(delivered.isEmpty());
        ApiOutboundOutbox failed = db.outboxMapper.selectById(eventId);
        assertEquals("FAILED", failed.getStatus());
        assertEquals(8, failed.getPublishAttempt());
        assertEquals("LEASE_EXPIRED_MAX_ATTEMPTS", failed.getLastError());
        assertNull(failed.getLeaseUntil());
        assertNull(failed.getLeaseOwner());
    }

    @Test
    @DisplayName("Outbox fencing：旧 worker 的 markPublished / markResult 不得覆盖新领取")
    void outboxStaleWorkerWritesAreFencedByAttempt()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-FENCE"));
        Long eventId = singleOutboxId(task.getTaskId());
        Date now = db.outboxMapper.selectDbNow();
        Date future = new Date(now.getTime() + 60_000L);

        // 旧 worker 领取 attempt=1，但租约已过期（等价卡死后恢复）
        assertEquals(1, db.outboxMapper.claimOne(eventId, now,
                new Date(now.getTime() - 1_000L), "old-worker"));
        // 新 worker 抢占同一个过期 PUBLISHING，attempt=2
        assertEquals(1, db.outboxMapper.claimOne(eventId, now, future, "new-worker"));
        ApiOutboundOutbox reclaimed = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHING", reclaimed.getStatus());
        assertEquals(2, reclaimed.getPublishAttempt());
        assertEquals("new-worker", reclaimed.getLeaseOwner());

        assertEquals(0, db.outboxMapper.markPublished(eventId, 1, now),
                "旧 attempt 不得把已被接管的行写成 PUBLISHED");
        assertEquals(0, db.outboxMapper.markResult(eventId, 1, "NEW", new Date(now.getTime() - 1_000L), "stale"),
                "旧 attempt 不得把已被接管的行改回 NEW");
        ApiOutboundOutbox afterStale = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHING", afterStale.getStatus());
        assertEquals(2, afterStale.getPublishAttempt());
        assertEquals("new-worker", afterStale.getLeaseOwner());
        assertNull(afterStale.getPublishTime());
        assertNull(afterStale.getLastError());

        assertEquals(1, db.outboxMapper.markResult(eventId, 2, "NEW",
                new Date(now.getTime() - 1_000L), "retryable"));
        ApiOutboundOutbox afterFail = db.outboxMapper.selectById(eventId);
        assertEquals("NEW", afterFail.getStatus());
        assertEquals(2, afterFail.getPublishAttempt());
        assertEquals("retryable", afterFail.getLastError());
        assertNull(afterFail.getLeaseUntil());
        assertNull(afterFail.getLeaseOwner());

        // 再领取为 attempt=3，attempt=2 的迟到成功回写同样必须被拒绝
        assertEquals(1, db.outboxMapper.claimOne(eventId, now, future, "worker-3"));
        assertEquals(0, db.outboxMapper.markPublished(eventId, 2, now));
        assertEquals(1, db.outboxMapper.markPublished(eventId, 3, now));
        ApiOutboundOutbox done = db.outboxMapper.selectById(eventId);
        assertEquals("PUBLISHED", done.getStatus());
        assertEquals(3, done.getPublishAttempt());
        assertNull(done.getLeaseUntil());
        assertNull(done.getLeaseOwner());
        assertNotNull(done.getPublishTime());
    }

    @Test
    @DisplayName("Outbox markPublished：publish_time 取发布完成后的 DB 时钟，而非轮次开始 now")
    void outboxPublishTimeUsesCompletionClock()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-TIME"));
        Long eventId = singleOutboxId(task.getTaskId());
        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        long beforeRound = System.currentTimeMillis();
        long[] finishedAt = new long[1];
        relay.setPublisher(event -> {
            try
            {
                Thread.sleep(120L);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            finishedAt[0] = System.currentTimeMillis();
        });
        assertEquals(1, relay.relayOnce());
        ApiOutboundOutbox done = db.outboxMapper.selectById(eventId);
        assertNotNull(done.getPublishTime());
        long publishMs = done.getPublishTime().getTime();
        assertTrue(publishMs >= beforeRound + 80L,
                "publish_time 仍停留在轮次开始时刻: publish=" + publishMs + " before=" + beforeRound);
        assertTrue(publishMs >= finishedAt[0] - 5L,
                "publish_time 早于发布完成时刻: publish=" + publishMs + " finished=" + finishedAt[0]);
    }

    @Test
    @DisplayName("Outbox 投递失败：退避回 NEW，超过最大尝试次数转 FAILED")
    void outboxFailureBacksOffThenExhausts()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-OUTBOX-FAIL"));
        Long eventId = singleOutboxId(task.getTaskId());
        OutboxRelay relay = new OutboxRelay(db.outboxMapper, props);
        relay.setPublisher(event -> {
            throw new IllegalStateException("broker down");
        });

        assertEquals(0, relay.relayOnce());
        ApiOutboundOutbox retried = db.outboxMapper.selectById(eventId);
        assertEquals("NEW", retried.getStatus());
        assertEquals(1, retried.getPublishAttempt());
        assertNotNull(retried.getNextAttemptTime());
        assertTrue(retried.getLastError().contains("broker down"), retried.getLastError());
        assertNull(retried.getLeaseUntil());
        assertNull(retried.getLeaseOwner());

        updateOutbox("UPDATE api_outbound_outbox SET status='NEW', publish_attempt=7,"
                + " next_attempt_time=DATEADD('SECOND', -10, CURRENT_TIMESTAMP(3)),"
                + " lease_until=NULL, lease_owner=NULL WHERE id = ?", eventId);
        assertEquals(0, relay.relayOnce());
        ApiOutboundOutbox failed = db.outboxMapper.selectById(eventId);
        assertEquals("FAILED", failed.getStatus());
        assertEquals(8, failed.getPublishAttempt());
        assertNotNull(failed.getLastError());
        assertNull(failed.getLeaseUntil());
        assertNull(failed.getLeaseOwner());
    }

    @Test
    @DisplayName("租户并发配置被消费：单租户同步并发为 1 时第二个同步调用快速失败，首个结束后释放")
    void tenantConcurrencyIsEnforcedOnSyncEntry()
    {
        props.getQuota().setConcurrencyPerTenant(1);
        OutboundApiExecutor blocking = org.mockito.Mockito.mock(OutboundApiExecutor.class);
        java.util.concurrent.CountDownLatch entered = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean blockFirst = new java.util.concurrent.atomic.AtomicBoolean(true);
        org.mockito.Mockito.when(blocking.execute(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> {
            if (blockFirst.compareAndSet(true, false))
            {
                entered.countDown();
                assertTrue(release.await(5, java.util.concurrent.TimeUnit.SECONDS));
            }
            return OutboundResult.ok(200, Map.of(), "{}", 2, false, 1L);
        });
        OutboundSubmissionService submissionService = new OutboundSubmissionService(props,
                new AllowlistTargetPolicy(props, validator), quota, db.taskMapper, db.outboxMapper, json);
        ApiOutboundFacade syncFacade = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper,
                submissionService, blocking, new OutboundBulkhead(props.getBulkhead()), json, alerter,
                new ApiAuthRouter(List.of()));

        java.util.concurrent.ExecutorService firstPool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try
        {
            java.util.concurrent.Future<OutboundResult> first = firstPool
                    .submit(() -> syncFacade.submitAndExecute(submission("KEY-CONC-1")));
            assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS), "首个同步请求未进入执行器");
            ServiceException rejected = assertThrows(ServiceException.class,
                    () -> syncFacade.submitAndExecute(submission("KEY-CONC-2")));
            assertTrue(rejected.getMessage().contains("同步外呼并发已达上限 1"), rejected.getMessage());
            assertEquals(1L, db.taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundTask>lambdaQuery()
                            .eq(ApiOutboundTask::getTenantId, "T_LOOP")),
                    "被并发闸拒绝的同步请求不得先落库再执行");
            release.countDown();
            assertTrue(first.get(5, java.util.concurrent.TimeUnit.SECONDS).success());
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        finally
        {
            release.countDown();
            firstPool.shutdownNow();
        }
        assertEquals(1, quota.availableOf("T_LOOP"), "同步请求结束后并发许可必须释放");
        assertTrue(syncFacade.submitAndExecute(submission("KEY-CONC-3")).success());
        assertEquals(2L, db.taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundTask>lambdaQuery()
                        .eq(ApiOutboundTask::getTenantId, "T_LOOP")));
    }

    @Test
    @DisplayName("未完成配额以 DB countUnfinished 为准，不依赖已释放的本地突发计数")
    void pendingQuotaCountsUnfinishedDatabaseRows()
    {
        props.getQuota().setPendingPerTenant(2);
        ApiOutboundTask first = facade.submit(submission("KEY-Q-1"));
        facade.submit(submission("KEY-Q-2"));
        assertEquals(0, quota.pendingOf("T_LOOP"), "本地提交突发名额应在落库后释放");

        ServiceException rejected = assertThrows(ServiceException.class,
                () -> facade.submit(submission("KEY-Q-3")));
        assertTrue(rejected.getMessage().contains("未完成外呼任务已达上限 2"), rejected.getMessage());

        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE api_outbound_task SET status = 'SUCCESS' WHERE task_id = ?"))
        {
            ps.setLong(1, first.getTaskId());
            assertEquals(1, ps.executeUpdate());
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        assertNotNull(facade.submit(submission("KEY-Q-3")).getTaskId(), "未完成数回落后应允许继续投递");
    }

    @Test
    @DisplayName("幂等窗口用 DB 时钟：窗口内命中，窗口外释放旧键并允许重新投递")
    void idempotencyWindowExpiresAndReleasesOldKey()
    {
        props.getQuota().setIdempotencyWindow(Duration.ofMinutes(5));
        ApiOutboundTask first = facade.submit(submission("KEY-WIN"));
        assertNotNull(facade.findExisting("T_LOOP", "KEY-WIN"));
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE api_outbound_task SET create_time = DATEADD('MINUTE', -10, CURRENT_TIMESTAMP(3))"
                             + " WHERE task_id = ?"))
        {
            ps.setLong(1, first.getTaskId());
            assertEquals(1, ps.executeUpdate());
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }

        assertNull(facade.findExisting("T_LOOP", "KEY-WIN"), "窗口外旧任务不得再被幂等预读命中");
        ApiOutboundTask second = facade.submit(submission("KEY-WIN"));
        assertFalse(first.getTaskId().equals(second.getTaskId()), "窗口外应允许新建任务");
        assertNull(db.taskMapper.selectById(first.getTaskId()).getIdempotencyKey(),
                "窗口外旧行必须释放幂等键，否则唯一索引会永久拦住复用");
        assertEquals("KEY-WIN", db.taskMapper.selectById(second.getTaskId()).getIdempotencyKey());
        assertEquals(second.getTaskId(), facade.submit(submission("KEY-WIN")).getTaskId(),
                "新窗口内仍应幂等命中");
    }

    @Test
    @DisplayName("maxAttempts 按 DDL 1~20 夹取，不被 retry.max-attempts 默认值截断")
    void maxAttemptsClampedToDdlRange()
    {
        props.getRetry().setMaxAttempts(5);
        assertEquals(12, facade.submit(submission("KEY-ATT-12", 12)).getMaxAttempts(),
                "显式传入的 12 次不能被默认配置 5 截断");
        assertEquals(20, facade.submit(submission("KEY-ATT-25", 25)).getMaxAttempts());
        assertEquals(1, facade.submit(submission("KEY-ATT-0", 0)).getMaxAttempts());
        props.getRetry().setMaxAttempts(18);
        assertEquals(18, facade.submit(submission("KEY-ATT-DEFAULT", null)).getMaxAttempts());
    }

    @Test
    @DisplayName("429 Retry-After 大小写不敏感解析：驱动退避并写入 attempt.retry_after_ms")
    void retryAfterHeaderIsCaseInsensitiveAndRecorded()
    {
        mode = Mode.TOO_MANY;
        props.getRetry().setRetryAfterCeiling(Duration.ofSeconds(60));
        ApiOutboundTask task = facade.submit(submission("KEY-429"));
        ApiOutboundFacade.ClaimedTask claimed = facade.claim(task.getTaskId());
        OutboundResult r = facade.runClaimed(claimed);
        assertEquals(OutboundOutcome.HTTP_429, r.outcome());
        ApiOutboundTask after = db.taskMapper.selectById(task.getTaskId());
        assertEquals("RETRY_WAIT", after.getStatus());
        assertEquals(3000L, after.getNextRetryTime().getTime() - claimed.claimedAt().getTime(),
                "Retry-After: 3 应驱动下轮退避 3000ms");
        List<ApiOutboundAttempt> attempts = db.attemptMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundAttempt>lambdaQuery()
                        .eq(ApiOutboundAttempt::getTaskId, task.getTaskId()));
        assertEquals(1, attempts.size());
        assertEquals(3000, attempts.get(0).getRetryAfterMs() == null ? -1 : attempts.get(0).getRetryAfterMs());
    }

    @Test
    @DisplayName("鉴权 tenantId 从任务行透传到执行器与 HMAC CredentialResolver")
    void tenantIdFlowsThroughTaskToHmacCredentialResolver()
    {
        List<String> resolved = new ArrayList<>();
        CredentialResolver resolver = (tenant, key) -> {
            resolved.add(tenant + ":" + key);
            return "s3cret";
        };
        ApiAuthRouter router = new ApiAuthRouter(List.of(new HmacSha256AuthStrategy(resolver)));
        try (OutboundApiExecutor signedExecutor = new OutboundApiExecutor(props, validator, json,
                List.<OutboundApiExecutor.RequestDecorator>of(router),
                List.<OutboundApiExecutor.RequestPreparer>of(router)))
        {
            OutboundSubmissionService submissionService = new OutboundSubmissionService(props,
                    new AllowlistTargetPolicy(props, validator), quota, db.taskMapper, db.outboxMapper, json);
            ApiOutboundFacade signedFacade = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper,
                    submissionService, signedExecutor, bulkhead, json, alerter, router);
            OutboundSubmission request = new OutboundSubmission("T_LOOP", "MANUAL", "TRACE-HMAC", "KEY-HMAC",
                    new OutboundRequest("http://127.0.0.1:" + port + "/hook", "POST", Map.of(), Map.of(),
                            Map.of("orderNo", "SO-HMAC"), Duration.ofSeconds(3), HmacSha256AuthStrategy.TYPE,
                            "cred-1"), 3);

            OutboundResult result = signedFacade.submitAndExecute(request);

            assertTrue(result.success(), "签名请求应闭环成功，实际=" + result.summarize());
            assertEquals(List.of("T_LOOP:cred-1"), resolved, "CredentialResolver 必须收到任务行 tenantId");
            assertEquals("cred-1", lastHeaders.get("x-outbound-credential"));
            assertNotNull(lastHeaders.get("x-outbound-signature"), "HMAC 签名头必须已注入");
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
    }

    @Test
    @DisplayName("清理同批归档任务与尝试行：attempt 不再删除即永久丢失")
    void retentionArchivesTaskAndAttemptRows()
    {
        ApiOutboundTask task = facade.submit(submission("KEY-RET"));
        Long id = task.getTaskId();
        ApiOutboundFacade.ClaimedTask claimed = facade.claim(id);
        assertNotNull(claimed);
        assertTrue(facade.runClaimed(claimed).success());
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE api_outbound_task SET create_time = DATEADD('DAY', -40, CURRENT_TIMESTAMP(3))"
                             + " WHERE task_id = ?"))
        {
            ps.setLong(1, id);
            assertEquals(1, ps.executeUpdate());
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }

        RetentionCleaner cleaner = new RetentionCleaner(db.taskMapper, db.attemptMapper, db.outboxMapper, props);
        RetentionCleaner.CleanResult result = cleaner.cleanNow(0);

        assertEquals(1L, result.archived());
        assertEquals(1L, result.deleted());
        assertNull(db.taskMapper.selectById(id), "SUCCESS 任务主表行应被清理");
        assertEquals(0L, db.attemptMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundAttempt>lambdaQuery()
                        .eq(ApiOutboundAttempt::getTaskId, id)), "attempt 主表行应被清理");
        assertEquals(1, countRows("api_outbound_task_history", id), "任务行应归档到历史表");
        assertEquals(1, countRows("api_outbound_attempt_history", id), "attempt 行必须同批归档，不能直接丢弃");
    }

    @Test
    @DisplayName("死信告警汇总：窗口内静默量由 flushDigest 在窗口到期后补发，不重复发送")
    void deadLetterDigestFlushesSilencedFailuresAfterWindow()
    {
        props.getAlert().setWindow(Duration.ofMinutes(5));
        alerter.onDeadLetter("T_LOOP", "task-1", "127.0.0.1", "HTTP_5XX", "E1");
        assertEquals(1, alerter.count(), "窗口内首条死信应立即发送");

        // 窗口内第二条静默：只累加计数，不发送
        alerter.onDeadLetter("T_LOOP", "task-2", "127.0.0.1", "HTTP_5XX", "E1");
        assertEquals(1, alerter.count(), "窗口内静默失效，产生了告警风暴");
        alerter.flushDigest();
        assertEquals(1, alerter.count(), "窗口未到期时 flushDigest 不得绕过聚合窗口");

        // 窗口到期：汇总补发被静默的那一条
        props.getAlert().setWindow(Duration.ZERO);
        alerter.flushDigest();
        assertEquals(2, alerter.count(), "窗口到期后 flushDigest 未补发汇总");
        assertTrue(alerter.titles().get(1).startsWith("外呼失败累计："), alerter.titles().get(1));

        // 已补发数量要扣减，重复 flush 不得再发
        alerter.flushDigest();
        assertEquals(2, alerter.count(), "flushDigest 未扣减已发送计数，造成重复汇总");
        assertEquals(2, alerter.sentTotal());
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    private Long singleOutboxId(Long taskId)
    {
        List<ApiOutboundOutbox> events = db.outboxMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiOutboundOutbox>lambdaQuery()
                        .eq(ApiOutboundOutbox::getTaskId, taskId));
        assertEquals(1, events.size());
        return events.get(0).getId();
    }

    private void updateOutbox(String sql, Long eventId)
    {
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(sql))
        {
            ps.setLong(1, eventId);
            assertEquals(1, ps.executeUpdate());
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
    }

    private int countRows(String table, Long taskId)
    {
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(1) FROM " + table + " WHERE task_id = ?"))
        {
            ps.setLong(1, taskId);
            try (ResultSet rs = ps.executeQuery())
            {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
    }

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

        List<String> titles()
        {
            return titles;
        }
    }
}
