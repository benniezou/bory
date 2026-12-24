package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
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
import com.bory.dataproc.outbound.policy.TrustedOriginPolicy;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.DeadLetterAlerter;
import com.bory.dataproc.outbound.service.OutboundSubmissionService;
import com.bory.dataproc.outbound.service.OutboundSubmission;
import com.bory.dataproc.outbound.service.impl.ApiOutboundAllowlistServiceImpl;
import com.sun.net.httpserver.HttpServer;

/**
 * 库内白名单打通一次真实外呼：投递不再停在 {@code TENANT_NOT_CONFIGURED}。
 *
 * <p>这条链路之所以值得单独跑一次真实 HTTP：动态白名单（{@code api_outbound_allowlist}）与
 * 执行器之间隔着「策略层缓存 -> 地址校验 -> 端口允许」三层，任何一层把库内行当成没生效，
 * 表现都一样是「配了白名单还是被拒」。单元测试各测各层时看不出来，只有真发一次请求才看得出全链通不通。
 *
 * <p>YAML 兜底在这里刻意保持为空（生产 {@code application.yml} 也是 {@code tenant-allowlist: {}}）：
 * 只要兜底不为空，「库里的行有没有被读到」就无法证伪。
 *
 * @author bory
 */
@DisplayName("外呼网关：库内白名单打通真实请求")
class OutboundDynamicAllowlistFlowTest
{
    private static final String TENANT = "T_DYNAMIC";

    private static HttpServer server;

    private static int port;

    private static final AtomicInteger hits = new AtomicInteger();

    @BeforeAll
    static void startStub() throws Exception
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 128);
        server.createContext("/hook", exchange ->
        {
            hits.incrementAndGet();
            byte[] payload = "{\"accept\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(200, payload.length);
            try (OutputStream out = exchange.getResponseBody())
            {
                out.write(payload);
            }
        });
        port = server.getAddress().getPort();
        server.start();
    }

    @AfterAll
    static void stopStub()
    {
        if (server != null)
        {
            server.stop(0);
        }
    }

    private OutboundTestHarness db;

    private OutboundProperties props;

    private ApiOutboundFacade facade;

    private TargetPolicy policy;

    private DeadLetterAlerter alerter;

    private final List<String> alerts = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    @BeforeEach
    void setUp()
    {
        hits.set(0);
        db = OutboundTestHarness.open("dyn_" + System.nanoTime());
        props = db.props;
        // stub 是临时端口，加进允许端口正好证明配置真在生效而不是代码写死
        props.getHttp().setAllowedPorts(List.of(80, 443, port));
        props.getPolicy().setDynamicEnabled(true);
        props.getRetry().setMaxAttempts(3);
        props.getRetry().setLeaseSeconds(300);
        props.getPolicy().getTenantAllowlist().clear();
        assertTrue(props.getPolicy().getTenantAllowlist().isEmpty(),
                "YAML 兜底必须为空，否则「库里的行有没有被读到」无法证伪");

        CanonicalJson json = new CanonicalJson();
        ApiOutboundAllowlistServiceImpl source = new ApiOutboundAllowlistServiceImpl(db.allowlistMapper, props);
        policy = new AllowlistTargetPolicy(props, db.loopbackTolerantValidator(),
                new TrustedOriginPolicy(props.getPolicy()), source);
        OutboundApiExecutor executor = new OutboundApiExecutor(props, db.loopbackTolerantValidator(), json,
                List.of(new ApiAuthRouter(List.of())));
        OutboundSubmissionService submissionService = new OutboundSubmissionService(props, policy,
                new TenantQuotaGuard(props), db.taskMapper, db.outboxMapper, json);
        alerter = new DeadLetterAlerter(props);
        alerter.setChannel((title, markdown) -> alerts.add(title));
        facade = new ApiOutboundFacade(props, db.taskMapper, db.attemptMapper, submissionService, executor,
                new OutboundBulkhead(props.getBulkhead()), json, alerter, new ApiAuthRouter(List.of()));
    }

    @AfterEach
    void tearDown()
    {
        db.close();
    }

    /** 种一条库内白名单（等价于管理端「新增」落库） */
    private void seed(String hostPattern, String status)
    {
        ApiOutboundAllowlist row = new ApiOutboundAllowlist();
        row.setTenantId(TENANT);
        row.setHostPattern(hostPattern);
        row.setStatus(status);
        row.setRemark("动态白名单闭环用例");
        // 夹具直接落库，绕不过 NOT NULL；生产由服务层填 createBy（放开出网目标要留名）
        row.setCreateBy("unit-test");
        row.setGmtCreate(new Date());
        assertEquals(1, db.allowlistMapper.insert(row));
        assertNotNull(row.getAllowlistId(), "雪花主键应由 MP 生成，管理端回显依赖它");
    }

    private static OutboundSubmission submission(String key)
    {
        return new OutboundSubmission(TENANT, "OPENAPI", "TRACE-DYN-1", key,
                new OutboundRequest("http://127.0.0.1:" + port + "/hook", "POST", Map.of(), Map.of(),
                        Map.of("orderNo", "SO-9"), Duration.ofSeconds(3), null, null), 3);
    }

    @Test
    @DisplayName("库里没行时仍是 TENANT_NOT_CONFIGURED，且一个字节都没发出去")
    void unseededTenantStaysFailClosed()
    {
        ServiceException error = assertThrows(ServiceException.class,
                () -> facade.submit(submission("DYN-KEY-EMPTY")));
        assertTrue(String.valueOf(error.getMessage()).contains("TENANT_NOT_CONFIGURED"),
                "空库应落「租户未配置」而不是「host 不在名单」: " + error.getMessage());
        assertEquals(0, hits.get(), "策略拒绝必须发生在发包之前");
    }

    @Test
    @DisplayName("种下库内行后同一条投递直达 SUCCESS，对端真收到一次")
    void seededRowCarriesRealRequestToSuccess()
    {
        seed("127.0.0.1", ApiOutboundAllowlist.STATUS_ENABLED);

        ApiOutboundTask task = facade.submit(submission("DYN-KEY-1"));
        assertEquals("PENDING", task.getStatus());
        assertEquals(TENANT, task.getTenantId());

        OutboundResult result = facade.runOneNow(task.getTaskId());
        assertTrue(result.success(), "动态白名单放行的目标应当跑通: " + result.errorMessage());
        assertEquals(OutboundOutcome.OK, result.outcome());
        assertEquals(200, result.statusCode());
        assertEquals(1, hits.get(), "对端只应收到一次请求");

        ApiOutboundTask stored = db.taskMapper.selectById(task.getTaskId());
        assertEquals("SUCCESS", stored.getStatus(), "执行结果必须落库，否则运维台账看不见这单");
        assertEquals(200, stored.getLastStatusCode());
        assertEquals("OK", stored.getLastOutcome());
        assertEquals(1, stored.getAttemptNo());
    }

    @Test
    @DisplayName("停用行等于没登记：按状态过滤而不是按存在过滤")
    void disabledRowDoesNotOpenTheGate()
    {
        seed("127.0.0.1", ApiOutboundAllowlist.STATUS_DISABLED);
        ServiceException error = assertThrows(ServiceException.class,
                () -> facade.submit(submission("DYN-KEY-DISABLED")));
        assertTrue(String.valueOf(error.getMessage()).contains("TENANT_NOT_CONFIGURED"),
                "停用行应回退成「未配置」: " + error.getMessage());
        assertEquals(0, hits.get());
    }

    @Test
    @DisplayName("白名单只认登记的 host：同租户换目标立刻被拒")
    void patternIsScopedToItsHost()
    {
        seed("partner.invalid", ApiOutboundAllowlist.STATUS_ENABLED);
        ServiceException error = assertThrows(ServiceException.class,
                () -> facade.submit(submission("DYN-KEY-OTHER-HOST")));
        assertTrue(String.valueOf(error.getMessage()).contains("HOST_NOT_ALLOWED"),
                "登记了别的 host 时该落 HOST_NOT_ALLOWED: " + error.getMessage());
        assertEquals(0, hits.get());
    }

    @Test
    @DisplayName("关掉动态层即回到 YAML 口径：库内行不再被读到")
    void dynamicSwitchOffRestoresYamlOnlyBehaviour()
    {
        seed("127.0.0.1", ApiOutboundAllowlist.STATUS_ENABLED);
        props.getPolicy().setDynamicEnabled(false);
        ServiceException error = assertThrows(ServiceException.class,
                () -> facade.submit(submission("DYN-KEY-SWITCH-OFF")));
        assertTrue(String.valueOf(error.getMessage()).contains("TENANT_NOT_CONFIGURED"),
                "开关关闭时动态行必须不参与判定: " + error.getMessage());
        assertEquals(0, hits.get());

        // 兜底仍可用：动态层关闭或读失败时行为退回改动前，而不是把已按 YAML 放行的租户判死
        props.getPolicy().getTenantAllowlist().put(TENANT, List.of("127.0.0.1"));
        assertTrue(facade.submit(submission("DYN-KEY-YAML")).getTaskId() != null);
    }

    @Test
    @DisplayName("不发版改库即生效：删掉行后下一条投递被拒")
    void rowRemovalTakesEffectWithoutRestart()
    {
        seed("127.0.0.1", ApiOutboundAllowlist.STATUS_ENABLED);
        ApiOutboundTask first = facade.submit(submission("DYN-KEY-A"));
        assertTrue(facade.runOneNow(first.getTaskId()).success());

        QueryWrapper<ApiOutboundAllowlist> all = new QueryWrapper<>();
        all.eq("tenant_id", TENANT);
        assertEquals(1, db.allowlistMapper.delete(all));
        // 无 Redis 夹具时 patternsOf 每次读库；共享缓存的失效路径由 OutboundAllowlistServiceTest 覆盖
        ServiceException error = assertThrows(ServiceException.class,
                () -> facade.submit(submission("DYN-KEY-B")));
        assertTrue(String.valueOf(error.getMessage()).contains("TENANT_NOT_CONFIGURED"),
                "删行后必须立刻收紧，否则「热更新」只放宽不收紧: " + error.getMessage());
        assertEquals(1, hits.get(), "收紧不该影响已成功的那一单");
    }

}
