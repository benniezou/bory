package com.bory.web.controller.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OpenApiRejectException;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.IApiOutboundTaskService;
import com.bory.dataproc.outbound.service.OutboundSubmission;

/**
 * 真实请求流转：表头 -> 认证过滤器 -> 控制器 -> 门面，整条链路一个 mock 层都不加（门面以下才 mock）。
 *
 * <p>之所以要把过滤器一起挂进 MockMvc：只测控制器的话，「缺 key 也能进控制器」这种致命漂移
 * 根本测不出来——控制器的 {@code authenticatedTenant} 依赖过滤器写下的 request attribute，
 * 分开测两边都是绿的，合起来漏气。
 *
 * <p>断言口径与 {@code openapi.yaml} 一致：拒绝用真实 HTTP 状态码 + {@code problem+json}，
 * 上游 4xx/5xx 用 200 + 报文事实，202 带 Location，重复投递 200 + duplicate。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("外呼对外接入层：请求流转")
class OutboundOpenApiFlowTest
{
    private static final String TENANT = "mes-line3";

    private static final String RAW_KEY = "sk_flow_2f6b81c0d94e47a3b0e5";

    private static final String URL = "https://partner.example.com/api/notify";

    private ApiOutboundFacade facade;

    private IApiOutboundTaskService taskService;

    @BeforeEach
    void setUp()
    {
        facade = mock(ApiOutboundFacade.class);
        taskService = mock(IApiOutboundTaskService.class);
    }

    /** 每例一套 props：限流与开关是构造期定稿的，不能共用实例 */
    private MockMvc mvc(boolean enabled, int ratePerMinute)
    {
        return mvc(enabled, ratePerMinute, true);
    }

    private MockMvc mvc(boolean enabled, int ratePerMinute, boolean withAuthFilter)
    {
        OutboundProperties.Openapi openapi = new OutboundProperties.Openapi();
        openapi.setEnabled(enabled);
        openapi.setRatePerMinute(ratePerMinute);
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put(TENANT, List.of(CanonicalJson.sha256Hex(RAW_KEY.getBytes(StandardCharsets.UTF_8))));
        OutboundProperties props = new OutboundProperties();
        openapi.setClients(clients);
        props.setOpenapi(openapi);
        OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props);
        OutboundOpenApiController controller = new OutboundOpenApiController(facade, taskService, guard);
        StandaloneMockMvcBuilder builder = MockMvcBuilders.standaloneSetup(controller);
        if (withAuthFilter)
        {
            builder.addFilters(new OutboundOpenApiAuthFilter(guard, new CanonicalJson()));
        }
        return builder.build();
    }

    private MockMvc mvc()
    {
        return mvc(true, 120);
    }

    private static String body(String tenantInBody)
    {
        return "{\"url\":\"" + URL + "\",\"method\":\"POST\",\"body\":{\"orderNo\":\"SO-1\"}"
                + (tenantInBody == null ? "" : ",\"tenantId\":\"" + tenantInBody + "\"") + "}";
    }

    // ==========================================================================
    // 认证层
    // ==========================================================================

    @Test
    @DisplayName("不带凭证：401 problem+json，门面一次都没被调用")
    void anonymousCallNeverReachesGateway() throws Exception
    {
        mvc().perform(post("/api/v1/outbound/tasks").contentType("application/json").content(body(null)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.title").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.type").value("about:blank"));
        verifyNoInteractions(facade, taskService);
    }

    @Test
    @DisplayName("通道未启用：503 GATEWAY_DISABLED（换 key 没用，这是部署状态）")
    void disabledChannelAnswers503() throws Exception
    {
        mvc(false, 120).perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("GATEWAY_DISABLED"))
                .andExpect(jsonPath("$.status").value(503));
        verifyNoInteractions(facade);
    }

    @Test
    @DisplayName("认证过滤器没生效（路径漂移/装配改动）时控制器自己拒，绝不降级放行")
    void controllerRefusesWhenFilterDidNotRun() throws Exception
    {
        // 不挂过滤器，等价于 /api/v1/outbound/** 的注册漂走：此时只能靠控制器兜底
        mvc(true, 120, false).perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-nofilter")
                .contentType("application/json").content(body(TENANT)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc(true, 120, false).perform(post("/api/v1/outbound/execute")
                .contentType("application/json").content(body("evil")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(facade, taskService);
    }

    @Test
    @DisplayName("错 key 与未知租户同码同文，杜绝租户枚举")
    void wrongKeyAndUnknownTenantAreIndistinguishable() throws Exception
    {
        String unknown = mvc().perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, "erp-not-registered")
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andReturn().getResponse().getContentAsString();
        String wrongKey = mvc().perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, "sk_wrong")
                .contentType("application/json").content(body(null)))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        // 逐字节相同：状态码、文案、错误码都不能给出「这个租户存不存在」的差值
        assertEquals(
                unknown.replaceAll("\"traceId\":\"[^\"]*\"", ""),
                wrongKey.replaceAll("\"traceId\":\"[^\"]*\"", ""),
                "两种拒绝的响应体必须完全一致");
        verifyNoInteractions(facade);
    }

    @Test
    @DisplayName("超过每分钟上限：429 且带 Retry-After")
    void rateLimitReturns429WithRetryAfter() throws Exception
    {
        MockMvc mvc = mvc(true, 1);
        when(facade.submitAndExecute(any())).thenReturn(OutboundResult.ok(200, Map.of(), "{}", 2, false, 15L));
        mvc.perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.code").value("QUOTA_EXCEEDED"));
        // 第二次被限流的那条请求根本没有进入投递
        verify(facade).submitAndExecute(any());
    }

    // ==========================================================================
    // 异步投递
    // ==========================================================================

    @Test
    @DisplayName("缺 Idempotency-Key 的异步投递：400，不落库")
    void asyncSubmitRequiresIdempotencyKey() throws Exception
    {
        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Idempotency-Key")));
        verifyNoInteractions(facade);
    }

    @Test
    @DisplayName("首次投递：202 + Location，租户取认证结果而不是请求体")
    void freshTaskIsAcceptedWithLocation() throws Exception
    {
        when(facade.findExisting(TENANT, "req-0001")).thenReturn(null);
        when(facade.submit(any())).thenReturn(task(1234567890123L, TENANT, "PENDING"));

        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-0001")
                .contentType("application/json").content(body("evil-tenant")))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/v1/outbound/tasks/1234567890123"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.executionId").value("1234567890123"));

        ArgumentCaptor<OutboundSubmission> captor = ArgumentCaptor.forClass(OutboundSubmission.class);
        verify(facade).submit(captor.capture());
        assertEquals(TENANT, captor.getValue().tenantId(),
                "体内 tenantId 一旦被采纳，任何合法 key 都能借用别的租户白名单");
        assertEquals("req-0001", captor.getValue().idempotencyKey());
        assertEquals("OPENAPI", captor.getValue().bizType(),
                "机器接入层投的任务要能在台账里一眼认出来源");
        assertEquals(URL, captor.getValue().request().url());
        assertEquals("POST", captor.getValue().request().method());
    }

    @Test
    @DisplayName("幂等命中：200 + DUPLICATE，不产生第二条任务")
    void duplicateKeyReturnsOriginalTask() throws Exception
    {
        when(facade.findExisting(TENANT, "req-0002")).thenReturn(task(999L, TENANT, "RUNNING"));

        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-0002")
                .contentType("application/json").content(body(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true))
                .andExpect(jsonPath("$.status").value("DUPLICATE"))
                .andExpect(jsonPath("$.executionId").value("999"));

        verify(facade, never()).submit(any());
    }

    @Test
    @DisplayName("白名单拒绝：403 TARGET_NOT_ALLOWED（不再是 200 + body.code）")
    void policyRejectionSurfacesAs403() throws Exception
    {
        when(facade.findExisting(anyString(), anyString())).thenReturn(null);
        when(facade.submit(any())).thenThrow(new ServiceException("目标地址被策略拒绝[HOST_NOT_ALLOWED]，拒绝投递"));

        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-0003")
                .contentType("application/json").content(body(null)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("TARGET_NOT_ALLOWED"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("配额与体积：429 / 413 各自可辨")
    void quotaAndPayloadHaveDistinctCodes() throws Exception
    {
        when(facade.findExisting(anyString(), anyString())).thenReturn(null);
        doThrow(new ServiceException("该租户未完成外呼任务已达上限 2000，请稍后重试")).when(facade).submit(any());
        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-0004")
                .contentType("application/json").content(body(null)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("QUOTA_EXCEEDED"));

        doThrow(new ServiceException("请求体超过上限 524288 字节，实际 900000")).when(facade).submit(any());
        mvc().perform(post("/api/v1/outbound/tasks")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .header(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY, "req-0005")
                .contentType("application/json").content(body(null)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
    }

    // ==========================================================================
    // 同步执行
    // ==========================================================================

    @Test
    @DisplayName("上游非 2xx 仍是 HTTP 200：业务事实由报文体表达")
    void upstreamErrorIsNotHttpError() throws Exception
    {
        when(facade.submitAndExecute(any())).thenReturn(
                OutboundResult.of(OutboundOutcome.HTTP_ERROR, 422, "上游拒绝"));

        mvc().perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.outcome").value("HTTP_ERROR"))
                .andExpect(jsonPath("$.statusCode").value(422))
                .andExpect(jsonPath("$.errorCode").value("HTTP_ERROR"));
    }

    @Test
    @DisplayName("同步端点最多回传 64KB 响应体")
    void syncBodyIsCapped() throws Exception
    {
        when(facade.submitAndExecute(any())).thenReturn(
                OutboundResult.ok(200, Map.of("content-type", "application/json"), "x".repeat(70 * 1024),
                70 * 1024, true, 30L));

        String json = mvc().perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.truncated").value(true))
                .andReturn().getResponse().getContentAsString();
        String echoed = com.jayway.jsonpath.JsonPath.parse(json).read("$.body");
        assertEquals(64 * 1024, echoed.length(),
                "同步回传必须截到 64KB：整包透传会让网关变成对端响应体的搬运工");
    }

    @Test
    @DisplayName("同步端点不强制幂等键（拿的是即时结果）")
    void syncExecuteDoesNotRequireIdempotencyKey() throws Exception
    {
        when(facade.submitAndExecute(any())).thenReturn(OutboundResult.ok(200, Map.of(), "{}", 2, false, 5L));
        mvc(true, 120).perform(post("/api/v1/outbound/execute")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY)
                .contentType("application/json").content(body(null)))
                .andExpect(status().isOk());
        ArgumentCaptor<OutboundSubmission> captor = ArgumentCaptor.forClass(OutboundSubmission.class);
        verify(facade).submitAndExecute(captor.capture());
        assertNull(captor.getValue().idempotencyKey());
    }

    // ==========================================================================
    // 任务查询
    // ==========================================================================

    @Test
    @DisplayName("任务状态按契约字段回传，终态 nextRetryAt 为空")
    void taskStatusFollowsContractFields() throws Exception
    {
        ApiOutboundTask task = task(555L, TENANT, "SUCCESS");
        task.setLastStatusCode(200);
        task.setLastOutcome("OK");
        task.setDurationMs(1200);
        task.setAttemptNo(2);
        task.setMaxAttempts(3);
        when(taskService.selectTaskById(555L)).thenReturn(task);

        mvc().perform(get("/api/v1/outbound/tasks/555")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executionId").value("555"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.attemptNo").value(2))
                .andExpect(jsonPath("$.maxAttempts").value(3))
                .andExpect(jsonPath("$.lastStatusCode").value(200))
                .andExpect(jsonPath("$.lastOutcome").value("OK"))
                .andExpect(jsonPath("$.durationMs").value(1200))
                .andExpect(jsonPath("$.nextRetryAt").doesNotExist());
    }

    @Test
    @DisplayName("待重试任务给出 ISO-8601 带时区的 nextRetryAt")
    void retryWaitCarriesIsoTimestamp() throws Exception
    {
        ApiOutboundTask task = task(556L, TENANT, "RETRY_WAIT");
        task.setNextRetryTime(new Date(1_767_000_000_000L));
        when(taskService.selectTaskById(556L)).thenReturn(task);

        String json = mvc().perform(get("/api/v1/outbound/tasks/556")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String next = com.jayway.jsonpath.JsonPath.parse(json).read("$.nextRetryAt");
        assertTrue(next.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*[+Z].*"),
                "nextRetryAt 必须是带时区偏移的 ISO-8601，否则对端按本地时区解析会算错退避: " + next);
    }

    @Test
    @DisplayName("别人的任务与不存在同码同文：不给他租户的任务号存在性探针")
    void foreignTaskIsIndistinguishableFromMissing() throws Exception
    {
        when(taskService.selectTaskById(anyLong())).thenReturn(task(777L, "other-tenant", "SUCCESS"));
        String foreign = mvc().perform(get("/api/v1/outbound/tasks/777")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();

        when(taskService.selectTaskById(778L)).thenReturn(null);
        String missing = mvc().perform(get("/api/v1/outbound/tasks/778")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(foreign.replaceAll("\"traceId\":\"[^\"]*\"", ""),
                missing.replaceAll("\"traceId\":\"[^\"]*\"", ""),
                "跨租户命中与真缺失必须给同一个响应");
    }

    @Test
    @DisplayName("任务号非数字：400 而不是 500")
    void malformedExecutionIdIs400() throws Exception
    {
        mvc().perform(get("/api/v1/outbound/tasks/not-a-number")
                .header(OutboundOpenApiGuard.HEADER_TENANT_ID, TENANT)
                .header(OutboundOpenApiGuard.HEADER_API_KEY, RAW_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verify(taskService, never()).selectTaskById(anyLong());
    }

    // ==========================================================================
    // 报文解析（不经过 HTTP 层的边界条件）
    // ==========================================================================

    @Test
    @DisplayName("timeout：缺省 10s，超上限夹紧 30s，低于 200ms 与非法串直接拒")
    void timeoutBounds()
    {
        assertEquals(java.time.Duration.ofSeconds(10),
                OutboundOpenApiController.CallRequest.parseTimeout(null));
        assertEquals(java.time.Duration.ofSeconds(10),
                OutboundOpenApiController.CallRequest.parseTimeout("  "));
        assertEquals(java.time.Duration.ofSeconds(30),
                OutboundOpenApiController.CallRequest.parseTimeout("PT5M"), "超上限应夹紧而不是拒（对端常给整数分钟）");
        assertEquals(java.time.Duration.ofSeconds(5),
                OutboundOpenApiController.CallRequest.parseTimeout("PT5S"));
        assertThrows(ServiceException.class, () -> OutboundOpenApiController.CallRequest.parseTimeout("PT0.1S"));
        assertThrows(ServiceException.class, () -> OutboundOpenApiController.CallRequest.parseTimeout("5s"));
        assertThrows(ServiceException.class, () -> OutboundOpenApiController.CallRequest.parseTimeout("PT0S"));
    }

    @Test
    @DisplayName("method 越界与 url 缺失按 400 语义拒，不静默降级")
    void methodAndUrlGuards()
    {
        OutboundOpenApiController.CallRequest head = new OutboundOpenApiController.CallRequest();
        head.setUrl(URL);
        head.setMethod("HEAD");
        assertThrows(ServiceException.class, () -> head.toSubmission(TENANT, "k"));

        OutboundOpenApiController.CallRequest lower = new OutboundOpenApiController.CallRequest();
        lower.setUrl(URL);
        lower.setMethod("post");
        assertEquals("POST", lower.toSubmission(TENANT, "k").request().method());

        OutboundOpenApiController.CallRequest noUrl = new OutboundOpenApiController.CallRequest();
        noUrl.setMethod("GET");
        assertThrows(ServiceException.class, () -> noUrl.toSubmission(TENANT, "k"));
    }

    @Test
    @DisplayName("契约里没有的 bizTraceId 缺失时用当前 traceId 兜底，不留空串")
    void bizTraceIdFallsBackToTraceContext()
    {
        OutboundOpenApiController.CallRequest req = new OutboundOpenApiController.CallRequest();
        req.setUrl(URL);
        req.setBizType("");
        OutboundSubmission submission = req.toSubmission(TENANT, null);
        assertEquals("OPENAPI", submission.bizType(), "空 bizType 落默认值，台账里才分得清来源");
        assertNotNull(submission.bizTraceId());
    }

    private static ApiOutboundTask task(Long id, String tenant, String status)
    {
        ApiOutboundTask task = new ApiOutboundTask();
        task.setTaskId(id);
        task.setTenantId(tenant);
        task.setStatus(status);
        return task;
    }
}
