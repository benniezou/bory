package com.bory.web.controller.dataproc.outbound;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Anonymous;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.openapi.OpenApiRejectException;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiErrors;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.IApiOutboundTaskService;
import com.bory.dataproc.outbound.service.OutboundSubmission;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/**
 * 动态外呼网关的对外机器接入层（{@code /api/v1/outbound/**}）。
 *
 * <p>与运维控制台 {@code /outbound/task/*} 是两套契约、两套鉴权，刻意不共用一个控制器：
 * 运维端点返回 {@code AjaxResult}（HTTP 恒 200，靠 body.code 表达错误），机器端点返回
 * RFC 9457 problem+json 并用真实状态码驱动对端重试；运维端点靠 RBAC 登录态，机器端点靠
 * {@code X-Api-Key + X-Tenant-Id}（由 {@link OutboundOpenApiAuthFilter} 校验）。混在一个类里，
 * 迟早有人「顺手」给机器端点加上 {@code @PreAuthorize}，或对运维端点改成 200-with-error。
 *
 * <p>三条硬约束：
 * <ol>
 *   <li><b>租户只来自认证结果</b>：{@code request.attribute} 里的值是过滤器校验过 key 之后写下的，
 *       体内 {@code tenantId} 一律不读 —— 读体内租户等于让任何一把合法 key 借用别的租户白名单；</li>
 *   <li><b>异步投递强制 {@code Idempotency-Key}</b>：对端超时重发是常态，没有幂等键就是重复扣款/重复通知；</li>
 *   <li><b>不记操作日志（{@code @Log}）</b>：机器调用量级远超人工，逐次写 sys_oper_log 会把审计表变成
 *       噪音源。任务表 + attempt 表本身就是这次调用的完整留痕，比操作日志更细。</li>
 * </ol>
 *
 * @author bory
 */
@Anonymous
@RestController
@RequestMapping("/api/v1/outbound")
public class OutboundOpenApiController
{
    /** 对外默认业务类型：台账里能一眼看出是机器接入层投的，而不是某个业务模块 */
    private static final String BIZ_TYPE = "OPENAPI";

    /** 同步端点的默认超时（对端不写 timeout 时） */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    /** 与 {@code openapi.yaml} 一致的夹紧区间：超上限截断、低于下限直接拒 */
    private static final Duration MIN_TIMEOUT = Duration.ofMillis(200);

    private static final Duration MAX_TIMEOUT = Duration.ofSeconds(30);

    private final ApiOutboundFacade facade;

    private final IApiOutboundTaskService taskService;

    private final OutboundOpenApiGuard guard;

    public OutboundOpenApiController(ApiOutboundFacade facade, IApiOutboundTaskService taskService,
                                    OutboundOpenApiGuard guard)
    {
        this.facade = facade;
        this.taskService = taskService;
        this.guard = guard;
    }

    /**
     * 同步执行一次外呼（调试与单步工作流）。
     *
     * <p>仍走「落库 → 领取 → 执行」而不是直调执行器：这条路径也要有 attempt 轨迹与租约，
     * 否则两个调用方同时打同一个目标就没有任何互斥，且事后无法回答「到底发出去没有」。
     */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> execute(HttpServletRequest servletRequest,
                                                       @Valid @RequestBody CallRequest request)
    {
        String tenant = authenticatedTenant(servletRequest);
        try
        {
            String idempotencyKey = request.idempotencyKey == null || request.idempotencyKey.isBlank()
                    ? null : request.idempotencyKey.trim();
            OutboundResult result = facade.submitAndExecute(request.toSubmission(tenant, idempotencyKey));
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("traceId", traceId());
            body.put("success", result.success());
            body.put("outcome", result.outcome() == null ? "UNKNOWN" : result.outcome().name());
            body.put("statusCode", result.statusCode());
            body.put("costMillis", result.costMillis());
            body.put("truncated", result.truncated());
            body.put("responseBytes", result.responseBytes());
            body.put("errorCode", result.errorCode());
            // 同步端点最多回传 64KB：整包透传会让网关变成对端响应体的搬运工，
            // 也让调用方误以为可以放心地把大结果留在同步路径上
            body.put("body", truncate(result.body(), 64 * 1024));
            // 非 2xx 与网络层失败都不算 HTTP 层错误：对端的 4xx/5xx 是业务事实，
            // 只有网关自身没能力完成这次调用（限流/配额/策略）才用 4xx/5xx 表达
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
        }
        catch (ServiceException | IllegalArgumentException e)
        {
            return problem(OutboundOpenApiErrors.from(e, OpenApiRejectException.INVALID_REQUEST, 400));
        }
    }

    /**
     * 异步投递一次外呼（生产流量入口）。
     *
     * <p>202 = 任务与 Outbox 已在同一事务落库，即「已可靠入队」；幂等命中返回 200 + duplicate=true。
     * 这里先做一次预读只为区分 200/202，去重的权威是
     * {@code (tenant_id, idempotency_key)} 唯一索引：并发下两条请求都可能预读为空，
     * 最终仍收敛为同一条任务，因此 duplicate 标记允许在极端并发下为 false。
     */
    @PostMapping("/tasks")
    public ResponseEntity<Map<String, Object>> submitTask(HttpServletRequest servletRequest,
                                                          @Valid @RequestBody CallRequest request)
    {
        String tenant = authenticatedTenant(servletRequest);
        String idempotencyKey = guard.requireIdempotencyKey(
                servletRequest.getHeader(OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY));
        try
        {
            ApiOutboundTask existing = facade.findExisting(tenant, idempotencyKey);
            if (existing != null)
            {
                return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                        .body(submitResult(existing, true));
            }
            ApiOutboundTask task = facade.submit(request.toSubmission(tenant, idempotencyKey));
            return ResponseEntity.accepted()
                    .header("Location", OutboundOpenApiWebConfiguration.taskLocation(String.valueOf(task.getTaskId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(submitResult(task, false));
        }
        catch (ServiceException | IllegalArgumentException e)
        {
            return problem(OutboundOpenApiErrors.from(e, OpenApiRejectException.INVALID_REQUEST, 400));
        }
    }

    /**
     * 查询任务状态。
     *
     * <p>「不存在」与「属于别的租户」返回同一个 404 + TASK_NOT_FOUND：否则这条端点就成了
     * 雪花任务号的存在性探针，拿一把低权限 key 就能枚举出别人有多少任务。
     */
    @GetMapping("/tasks/{executionId}")
    public ResponseEntity<Map<String, Object>> taskStatus(HttpServletRequest servletRequest,
                                                          @PathVariable("executionId") String executionId)
    {
        String tenant = authenticatedTenant(servletRequest);
        long taskId;
        try
        {
            taskId = Long.parseLong(executionId.trim());
        }
        catch (NumberFormatException e)
        {
            return problem(new OpenApiRejectException(OpenApiRejectException.INVALID_REQUEST, 400,
                    "executionId 不是合法的任务号"));
        }
        ApiOutboundTask task = taskService.selectTaskById(taskId);
        if (task == null || !tenant.equals(task.getTenantId()))
        {
            return problem(new OpenApiRejectException(OpenApiRejectException.TASK_NOT_FOUND, 404,
                    "任务不存在或不属于该租户"));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("executionId", String.valueOf(task.getTaskId()));
        body.put("status", task.getStatus());
        body.put("attemptNo", task.getAttemptNo());
        body.put("maxAttempts", task.getMaxAttempts());
        body.put("nextRetryAt", isoTime(task));
        body.put("lastStatusCode", task.getLastStatusCode());
        body.put("lastOutcome", task.getLastOutcome());
        body.put("durationMs", task.getDurationMs());
        body.put("errorCode", task.getLastErrorCode());
        body.put("traceId", traceId());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }

    // ==========================================================================
    /**
     * 本控制器内漏出的拒绝（缺认证属性、缺幂等键等）在此收口成 problem+json。
     *
     * <p>不交给全局异常处理器：它按 {@code AjaxResult} 输出 HTTP 200 + body.code，
     * 机器调用方据此判定「请求成功」而不会重试或告警，正是 P-04 记录的那类错误掩盖。
     */
    @ExceptionHandler(OpenApiRejectException.class)
    public ResponseEntity<Map<String, Object>> onReject(OpenApiRejectException reject)
    {
        return problem(reject);
    }

    /**
     * B-4：{@code @Valid} 失败同样收口成 problem+json（真实 400），
     * 与 {@link #onReject} 同一口径 —— 不放给全局处理器，那会把机器端点降级成 200 + body.code。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> onInvalidBody(MethodArgumentNotValidException e)
    {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("请求体校验失败");
        return problem(new OpenApiRejectException(OpenApiRejectException.INVALID_REQUEST, 400, detail));
    }

    private Map<String, Object> submitResult(ApiOutboundTask task, boolean duplicate)
    {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("executionId", String.valueOf(task.getTaskId()));
        body.put("traceId", traceId());
        body.put("status", duplicate ? "DUPLICATE" : "ACCEPTED");
        body.put("duplicate", duplicate);
        return body;
    }

    /** 认证结果缺失意味着过滤器没生效（部署改动或路径注册漂移），此时绝不降级成「按体内租户执行」 */
    private String authenticatedTenant(HttpServletRequest request)
    {
        Object tenant = request.getAttribute(OutboundOpenApiAuthFilter.TENANT_ATTRIBUTE);
        if (!(tenant instanceof String value) || value.isBlank())
        {
            throw new OpenApiRejectException(OpenApiRejectException.UNAUTHORIZED, 401,
                    "缺少 " + OutboundOpenApiGuard.HEADER_API_KEY + " / " + OutboundOpenApiGuard.HEADER_TENANT_ID);
        }
        return value;
    }

    private ResponseEntity<Map<String, Object>> problem(OpenApiRejectException reject)
    {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", reject.getCode());
        body.put("status", reject.getHttpStatus());
        body.put("detail", reject.getMessage());
        body.put("code", reject.getCode());
        body.put("traceId", traceId());
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(reject.getHttpStatus())
                .contentType(MediaType.parseMediaType("application/problem+json"));
        if (reject.getHttpStatus() == 429)
        {
            // 限流是固定分钟桶，60 是对端唯一能信任的上界；不给 Retry-After 时各 SDK 会按自己的默认值乱退避
            builder.header("Retry-After", "60");
        }
        return builder.body(body);
    }

    private static String traceId()
    {
        String traceId = MDC.get("traceId");
        return traceId == null ? "" : traceId;
    }

    /** 契约里 nextRetryAt 可空：终态没有下次执行时刻，写 0 会被对端当成「立刻重试」 */
    private static Object isoTime(ApiOutboundTask task)
    {
        if (task.getNextRetryTime() == null)
        {
            return null;
        }
        return OffsetDateTime.ofInstant(task.getNextRetryTime().toInstant(), ZoneId.systemDefault())
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static String truncate(String text, int maxChars)
    {
        if (text == null || text.length() <= maxChars)
        {
            return text;
        }
        return text.substring(0, maxChars);
    }

    /**
     * 机器侧请求体（{@code openapi.yaml} 的 {@code OutboundCallRequest}）。
     *
     * <p>字段用 {@code public} 之外的常规 getter：Spring 的 Jackson 绑定走 setter。
     * {@code tenantId} 与 {@code idempotencyKey} 不从这里取 —— 前者由认证结果决定，
     * 后者按契约只在 {@code POST /tasks} 的表头里给（体内给了也不读，避免两处口径打架）。
     */
    public static final class CallRequest
    {
        @NotBlank(message = "url 不能为空")
        private String url;

        private String method = "POST";

        private Map<String, String> headers;

        private Map<String, Object> queryParams;

        private Object body;

        /** ISO-8601 时长（PT5S / PT200MS），超上限夹到 30s */
        private String timeout;

        private String credentialId;

        private String authType;

        private String bizType;

        private String bizTraceId;

        private Integer maxAttempts;

        private String idempotencyKey;

        OutboundSubmission toSubmission(String tenantId, String idempotencyKey)
        {
            if (url == null || url.isBlank())
            {
                throw new ServiceException("url 不能为空");
            }
            String upper = method == null ? "POST" : method.trim().toUpperCase(Locale.ROOT);
            if (!OutboundRequest.SUPPORTED_METHODS.contains(upper))
            {
                // HEAD 在契约枚举里，但本仓没有「只探活不落轨迹」的通路，宁可显式拒也不要静默降级成 GET
                throw new ServiceException("method 不被支持: " + upper);
            }
            OutboundRequest request = new OutboundRequest(url.trim(), upper, headers, queryParams, body,
                    parseTimeout(timeout), authType, credentialId);
            return new OutboundSubmission(tenantId,
                    bizType == null || bizType.isBlank() ? BIZ_TYPE : bizType,
                    bizTraceId == null ? traceId() : bizTraceId,
                    idempotencyKey, request, maxAttempts);
        }

        /** 时长解析失败按非法参数拒，而不是回退默认值：回退会让「配了 5 分钟实际跑 10 秒」变成静默故障 */
        static Duration parseTimeout(String text)
        {
            if (text == null || text.isBlank())
            {
                return DEFAULT_TIMEOUT;
            }
            Duration parsed;
            try
            {
                parsed = Duration.parse(text.trim().toUpperCase(Locale.ROOT));
            }
            catch (RuntimeException e)
            {
                throw new ServiceException("timeout 不是合法的 ISO-8601 时长: " + text);
            }
            if (parsed.isZero() || parsed.isNegative() || parsed.compareTo(MIN_TIMEOUT) < 0)
            {
                throw new ServiceException("timeout 不得小于 " + MIN_TIMEOUT.toMillis() + "ms");
            }
            return parsed.compareTo(MAX_TIMEOUT) > 0 ? MAX_TIMEOUT : parsed;
        }

        public String getUrl()
        {
            return url;
        }

        public void setUrl(String url)
        {
            this.url = url;
        }

        public String getMethod()
        {
            return method;
        }

        public void setMethod(String method)
        {
            this.method = method;
        }

        public Map<String, String> getHeaders()
        {
            return headers;
        }

        public void setHeaders(Map<String, String> headers)
        {
            this.headers = headers;
        }

        public Map<String, Object> getQueryParams()
        {
            return queryParams;
        }

        public void setQueryParams(Map<String, Object> queryParams)
        {
            this.queryParams = queryParams;
        }

        public Object getBody()
        {
            return body;
        }

        public void setBody(Object body)
        {
            this.body = body;
        }

        public String getTimeout()
        {
            return timeout;
        }

        public void setTimeout(String timeout)
        {
            this.timeout = timeout;
        }

        public String getCredentialId()
        {
            return credentialId;
        }

        public void setCredentialId(String credentialId)
        {
            this.credentialId = credentialId;
        }

        public String getAuthType()
        {
            return authType;
        }

        public void setAuthType(String authType)
        {
            this.authType = authType;
        }

        public String getBizType()
        {
            return bizType;
        }

        public void setBizType(String bizType)
        {
            this.bizType = bizType;
        }

        public String getBizTraceId()
        {
            return bizTraceId;
        }

        public void setBizTraceId(String bizTraceId)
        {
            this.bizTraceId = bizTraceId;
        }

        public Integer getMaxAttempts()
        {
            return maxAttempts;
        }

        public void setMaxAttempts(Integer maxAttempts)
        {
            this.maxAttempts = maxAttempts;
        }

        public String getIdempotencyKey()
        {
            return idempotencyKey;
        }

        public void setIdempotencyKey(String idempotencyKey)
        {
            this.idempotencyKey = idempotencyKey;
        }
    }
}
