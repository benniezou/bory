package com.bory.dataproc.outbound.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.mapper.ApiOutboundOutboxMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;
import com.bory.dataproc.outbound.policy.TargetPolicy;
import com.bory.dataproc.outbound.policy.TenantQuotaGuard;

/**
 * 投递入口（P-05 补齐件）：校验 → 落任务 → 同事务落 Outbox。
 *
 * <p>四件必须做的事，缺任何一件都会在现网出事：
 * <ol>
 *   <li><b>投递前判死策略</b>：业务方传进来的是任意 URL，不在这里校验等于在业务代码里开 SSRF 口子；
 *       等到调度器再拒，任务已经带着非法目标落库，还会占用队列与告警；</li>
 *   <li><b>请求头脱敏</b>：Authorization/Cookie 绝不能进 JSON 列 —— 任务表、Outbox、操作日志
 *       三处都会读到它，等于把凭据抄进三份可导出的文本；</li>
 *   <li><b>超时夹取</b>：表上有 {@code CHECK (timeout_ms BETWEEN 200 AND 30000)}，
 *       不夹就是插入即报错；静默夹而不记日志，则会让人以为「配了 60 秒怎么还是 30 秒超时」；</li>
 *   <li><b>幂等</b>：先查后插只挡顺序重复，并发下两个线程同时过检查会双发。
 *       所以唯一索引是权威，{@link DuplicateKeyException} 兜底回读原任务。</li>
 * </ol>
 *
 * <p><b>事务语义</b>：{@code REQUIRED} 参与调用方事务 —— 业务事务回滚 = 任务不存在（正确）。
 * 不要用 {@code REQUIRES_NEW}：否则会出现「订单没审核通过，但合作方收到了通过回调」。
 * 业务侧确实不能容忍外呼失败拖垮自己的事务时，正确做法是业务侧 try/catch 降级为告警，
 * 而不是把这里改成独立事务。
 *
 * @author bory
 */
@Service
public class OutboundSubmissionService
{
    private static final Logger log = LoggerFactory.getLogger(OutboundSubmissionService.class);

    /** 凭据类头：只能由服务端在发送瞬间注入，不接受调用方带进来落库 */
    private static final Set<String> FORBIDDEN_HEADERS = Set.of(
            "authorization", "cookie", "set-cookie", "proxy-authorization",
            "x-api-key", "x-auth-token", "x-signature", "x-hmac-signature");

    private static final int MIN_TIMEOUT_MS = 200;
    private static final int MAX_TIMEOUT_MS = 30_000;
    private static final int MAX_HEADER_VALUE = 1024;
    /** 与 DDL ck_outb_attempts CHECK (max_attempts BETWEEN 1 AND 20) 保持一致 */
    private static final int MIN_MAX_ATTEMPTS = 1;
    private static final int MAX_MAX_ATTEMPTS = 20;
    private static final Duration DEFAULT_IDEMPOTENCY_WINDOW = Duration.ofDays(7);

    private final OutboundProperties props;
    private final TargetPolicy targetPolicy;
    private final TenantQuotaGuard quotaGuard;
    private final ApiOutboundTaskMapper taskMapper;
    private final ApiOutboundOutboxMapper outboxMapper;
    private final CanonicalJson json;

    public OutboundSubmissionService(OutboundProperties props, TargetPolicy targetPolicy,
                                     TenantQuotaGuard quotaGuard, ApiOutboundTaskMapper taskMapper,
                                     ApiOutboundOutboxMapper outboxMapper, CanonicalJson json)
    {
        this.props = props;
        this.targetPolicy = targetPolicy;
        this.quotaGuard = quotaGuard;
        this.taskMapper = taskMapper;
        this.outboxMapper = outboxMapper;
        this.json = json;
    }

    /**
     * 投递一条异步外呼任务。
     *
     * @return 已落库的任务行（雪花 taskId 即对外标识）
     * @throws ServiceException 参数非法、策略拒绝、配额超限
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public ApiOutboundTask submit(OutboundSubmission submission)
    {
        if (submission == null || submission.request() == null)
        {
            throw new ServiceException("投递请求不能为空");
        }
        String tenantId = requireTenant(submission.tenantId());
        OutboundRequest request = submission.request();

        // ① 策略：租户白名单 + 保留网段 + 协议/端口，投递前判死
        if (!targetPolicy.isAllowed(tenantId, request.url(), request.method()))
        {
            throw new ServiceException("目标地址被策略拒绝[" + targetPolicy.lastRejectCode() + "]，拒绝投递");
        }

        // ② 幂等窗口：窗口边界用 DB 时钟计算，命中即返回原任务，绝不新建一条然后重复打对端
        Date now = taskMapper.selectDbNow();
        if (now == null)
        {
            // 时钟取不到就不能算幂等窗口 / next_retry_time。退回应用时钟会让多节点（时区/偏移不同）
            // 算出不同的时间边界，宁可投递失败也不要写入一个错误的时间边界。
            throw new ServiceException("数据库时钟不可用，拒绝投递外呼任务");
        }
        Date cutoff = idempotencyCutoff(props, now);
        String idempotencyKey = blankToNull(submission.idempotencyKey());
        if (idempotencyKey != null)
        {
            ApiOutboundTask existing = taskMapper.selectByIdempotencyKey(tenantId, idempotencyKey, cutoff);
            if (existing != null)
            {
                log.info("外呼投递命中幂等键，返回原任务: tenant={} key={} taskId={}",
                        tenantId, idempotencyKey, existing.getTaskId());
                return existing;
            }
        }

        // ③ 配额：未完成量以 DB 行数为准（多节点同口径）。本地 tryAcquireSubmit 只是本 JVM 的
        // 并发突发闸，落库后立即释放，不再冒充累计配额。排队等许可没有意义 —— 队列本身就是等待
        int pendingLimit = props.getQuota().getPendingPerTenant();
        if (taskMapper.countUnfinished(tenantId) >= pendingLimit)
        {
            throw new ServiceException("该租户未完成外呼任务已达上限 " + pendingLimit + "，请稍后重试");
        }
        if (!quotaGuard.tryAcquireSubmit(tenantId))
        {
            throw new ServiceException("该租户未完成外呼任务已达上限 " + pendingLimit + "，请稍后重试");
        }
        try
        {
            return insertTask(submission, tenantId, idempotencyKey, request, now, cutoff);
        }
        finally
        {
            // 只释放本地并发突发闸；累计未完成量由 DB countUnfinished 统计，避免双计
            quotaGuard.releaseSubmit(tenantId);
        }
    }

    /** 幂等窗口边界：DB 时钟向前回溯 idempotencyWindow；null 配置退回默认 7 天 */
    static Date idempotencyCutoff(OutboundProperties props, Date now)
    {
        Duration window = props.getQuota().getIdempotencyWindow();
        long windowMs = (window == null ? DEFAULT_IDEMPOTENCY_WINDOW : window).toMillis();
        return new Date(now.getTime() - Math.max(0L, windowMs));
    }

    private ApiOutboundTask insertTask(OutboundSubmission submission, String tenantId, String idempotencyKey,
                                       OutboundRequest request, Date now, Date cutoff)
    {
        URI uri = parseUri(request.url());
        List<Map.Entry<String, String>> headerPairs = sanitizeHeaders(request.headers());

        String bodyText = null;
        String bodySha256 = null;
        if (request.body() != null)
        {
            byte[] bytes = json.toBytes(request.body());
            long max = props.getHttp().getMaxRequestBodyBytes().toBytes();
            if (bytes.length > max)
            {
                throw new ServiceException("请求体超过上限 " + max + " 字节，实际 " + bytes.length);
            }
            bodyText = new String(bytes, StandardCharsets.UTF_8);
            bodySha256 = CanonicalJson.sha256Hex(bytes);
        }

        ApiOutboundTask task = new ApiOutboundTask();
        task.setBizType(submission.bizType());
        task.setBizTraceId(blankToNull(submission.bizTraceId()));
        task.setTenantId(tenantId);
        task.setIdempotencyKey(idempotencyKey);
        task.setTargetScheme(uri.getScheme().toLowerCase(Locale.ROOT));
        task.setTargetHost(uri.getHost().toLowerCase(Locale.ROOT));
        task.setTargetPort(uri.getPort() > 0 ? uri.getPort() : defaultPort(task.getTargetScheme()));
        task.setTargetPath(rawPath(uri));
        task.setQueryParams(request.queryParams().isEmpty() ? null
                : new String(json.toBytes(stringifyQuery(request.queryParams())), StandardCharsets.UTF_8));
        task.setHttpMethod(request.method());
        task.setRequestHeaders(headerPairs.isEmpty() ? null : headersJson(headerPairs));
        task.setBodyContentType(bodyText == null ? null : "application/json");
        task.setRequestBody(bodyText);
        task.setBodySha256(bodySha256);
        task.setAuthType(request.authType() == null || request.authType().isBlank() ? "NONE"
                : request.authType().trim().toUpperCase(Locale.ROOT));
        task.setCredentialKey(blankToNull(request.credentialKey()));
        task.setTimeoutMs(clampTimeout(request.timeout()));
        int requestedAttempts = submission.maxAttempts() == null
                ? props.getRetry().getMaxAttempts() : submission.maxAttempts();
        int maxAttempts = Math.max(MIN_MAX_ATTEMPTS, Math.min(requestedAttempts, MAX_MAX_ATTEMPTS));
        if (maxAttempts != requestedAttempts)
        {
            log.info("外呼最大尝试次数由 {} 夹取为 {}（DDL 允许 1~20）",
                    requestedAttempts, maxAttempts);
        }
        task.setMaxAttempts(maxAttempts);
        task.setStatus("PENDING");
        task.setAttemptNo(0);
        task.setNextRetryTime(now);
        task.setResponseTruncated(0);
        task.setCreateBy("SYSTEM");
        task.setGmtCreate(now);
        task.setUpdateBy("SYSTEM");
        task.setGmtModified(now);

        try
        {
            if (idempotencyKey != null)
            {
                // 窗口外复用同一业务键：先释放旧行的幂等键，否则会被唯一索引永久拦住
                taskMapper.releaseExpiredIdempotencyKey(tenantId, idempotencyKey, cutoff);
            }
            taskMapper.insert(task);
        }
        catch (DuplicateKeyException dup)
        {
            // 并发下两个线程同时过 ② 的检查：唯一索引兜底，谁先插谁赢。
            // 快照读可能看不到并发事务刚提交的行，回读必须用当前读（FOR UPDATE）
            ApiOutboundTask existing = idempotencyKey == null ? null
                    : taskMapper.selectByIdempotencyKeyForUpdate(tenantId, idempotencyKey, cutoff);
            if (existing != null)
            {
                return existing;
            }
            throw dup;
        }

        // ④ 同事务写 Outbox：跨实例唤醒与业务订阅都要它，双写才会丢事件
        insertOutbox(task, now);
        return task;
    }

    private void insertOutbox(ApiOutboundTask task, Date now)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", String.valueOf(task.getTaskId()));
        payload.put("tenantId", task.getTenantId());
        payload.put("bizType", task.getBizType());
        payload.put("bizTraceId", task.getBizTraceId());
        payload.put("target", task.getTargetHost());
        payload.put("status", task.getStatus());

        ApiOutboundOutbox outbox = new ApiOutboundOutbox();
        outbox.setTaskId(task.getTaskId());
        outbox.setEventType("TASK_SUBMITTED");
        outbox.setPayloadJson(new String(json.toBytes(payload), StandardCharsets.UTF_8));
        outbox.setStatus("NEW");
        outbox.setPublishAttempt(0);
        // 首轮立即尝试：跨实例唤醒越早，2s 轮询的尾延迟越不明显
        outbox.setNextAttemptTime(now);
        outbox.setGmtCreate(now);
        outboxMapper.insert(outbox);
    }

    // ==========================================================================
    // 入参整形
    // ==========================================================================
    private URI parseUri(String url)
    {
        URI uri;
        try
        {
            uri = URI.create(url.trim());
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException("目标地址无法解析: " + e.getMessage());
        }
        if (uri.getScheme() == null || uri.getHost() == null)
        {
            throw new ServiceException("目标地址必须包含协议与主机名");
        }
        return uri;
    }

    private List<Map.Entry<String, String>> sanitizeHeaders(Map<String, String> headers)
    {
        List<Map.Entry<String, String>> pairs = new ArrayList<>();
        if (headers == null)
        {
            return pairs;
        }
        for (Map.Entry<String, String> e : headers.entrySet())
        {
            String key = e.getKey() == null ? "" : e.getKey().trim();
            if (key.isEmpty())
            {
                continue;
            }
            String lower = key.toLowerCase(Locale.ROOT);
            if (FORBIDDEN_HEADERS.contains(lower))
            {
                // 只记键名不记值：值就是凭据
                log.warn("丢弃不允许透传的请求头: {}（凭据须由 auth_type + credential_key 注入）", lower);
                continue;
            }
            String v = e.getValue();
            if (v != null && v.length() > MAX_HEADER_VALUE)
            {
                throw new ServiceException("请求头值过长: " + key);
            }
            if (v != null && (v.indexOf('\r') >= 0 || v.indexOf('\n') >= 0))
            {
                // 换行 = 响应分裂/头注入，直接拒而不是剥离：剥离会让调用方以为头生效了
                throw new ServiceException("请求头含换行符: " + key);
            }
            pairs.add(Map.entry(key, v == null ? "" : v));
        }
        return pairs;
    }

    private String headersJson(List<Map.Entry<String, String>> pairs)
    {
        Map<String, String> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> p : pairs)
        {
            m.put(p.getKey(), p.getValue());
        }
        return new String(json.toBytes(m), StandardCharsets.UTF_8);
    }

    /** 查询参数落库统一成字符串形态，执行阶段再展开（数组值由执行器逐个 append） */
    private static Map<String, Object> stringifyQuery(Map<String, Object> query)
    {
        Map<String, Object> out = new LinkedHashMap<>();
        query.forEach((k, v) -> out.put(k, v == null ? "" : String.valueOf(v)));
        return out;
    }

    private int clampTimeout(Duration timeout)
    {
        long ms = timeout == null ? 10_000L : timeout.toMillis();
        long ceiling = Math.min(props.getHttp().getReadCeiling().toMillis(), MAX_TIMEOUT_MS);
        int clamped = (int) Math.max(MIN_TIMEOUT_MS, Math.min(ms, ceiling));
        if (clamped != ms)
        {
            log.info("外呼超时预算由 {}ms 夹取为 {}ms", ms, clamped);
        }
        return clamped;
    }

    private static int defaultPort(String scheme)
    {
        return "https".equals(scheme) ? 443 : 80;
    }

    private static String rawPath(URI uri)
    {
        String p = uri.getRawPath();
        return p == null || p.isEmpty() ? "/" : p;
    }

    private static String requireTenant(String tenantId)
    {
        if (tenantId == null || tenantId.isBlank())
        {
            throw new ServiceException("tenantId 不能为空（多租户隔离与配额的唯一依据）");
        }
        return tenantId.trim();
    }

    private static String blankToNull(String s)
    {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** 供门面同步入口与投递入参共用同一套租户并发闸门 */
    TenantQuotaGuard quotaGuard()
    {
        return quotaGuard;
    }

    /** 供控制器/门面在投递后立刻读行 */
    public ApiOutboundTask findById(Long taskId)
    {
        return taskId == null ? null : taskMapper.selectClaimed(taskId);
    }
}
