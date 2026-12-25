package com.bory.dataproc.outbound.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.exec.OutboundBulkhead;
import com.bory.dataproc.outbound.exec.OutcomeClassifier;
import com.bory.dataproc.outbound.mapper.ApiOutboundAttemptMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;
import com.bory.dataproc.outbound.policy.TenantQuotaGuard;

/**
 * 编排门面（P-05 缺失件之一）：投递 → 领取 → 执行 → 落终态，闭环只有这一条路径。
 *
 * <p>调度器与同步端点都从这里走，避免「同步端点忘了写 attempt 历史」这类两套实现的偏差。
 *
 * <p>两个关键事务边界，都是踩过坑的：
 * <ul>
 *   <li><b>领取必须在发 HTTP 之前提交</b>（{@link Propagation#NOT_SUPPORTED}）：
 *       如果 claim 与执行同处一个事务，进程崩溃时 claim 回滚、请求却已经发出去了 ——
 *       对端收到两次，而库里看起来「一次都没试」。租约的意义就是让别的实例敢接管，
 *       未提交的租约等于没有租约；</li>
 *   <li><b>结果写入必须带 fencing 并检查影响行数</b>：返回 0 行表示租约已被接管，
 *       本次结果必须丢弃，否则会把别人刚写入的 RETRY_WAIT 覆盖成过期的 SUCCESS。</li>
 * </ul>
 *
 * @author bory
 */
@Service
public class ApiOutboundFacade
{
    private static final Logger log = LoggerFactory.getLogger(ApiOutboundFacade.class);

    private static final int MAX_ERROR_MSG = 500;

    private final OutboundProperties props;
    private final ApiOutboundTaskMapper taskMapper;
    private final ApiOutboundAttemptMapper attemptMapper;
    private final OutboundSubmissionService submissionService;
    private final OutboundApiExecutor executor;
    private final OutboundBulkhead bulkhead;
    private final CanonicalJson json;
    private final DeadLetterAlerter alerter;
    private final ApiAuthRouter authRouter;
    private final List<OutcomeClassifier> classifiers;
    /** 同步入口的租户并发闸；Spring 注入，测试/旧构造可回退到 submissionService 内的同一实例 */
    private TenantQuotaGuard quotaGuard;

    /** 本机工作标识：只用于排障归因，不参与并发正确性（正确性靠 lease_token） */
    private final String workerId = "gw-" + UUID.randomUUID().toString().substring(0, 8);

    /** 既有签名不变：无业务层分类器时走原 HTTP 结局判定 */
    public ApiOutboundFacade(OutboundProperties props, ApiOutboundTaskMapper taskMapper,
                             ApiOutboundAttemptMapper attemptMapper, OutboundSubmissionService submissionService,
                             OutboundApiExecutor executor, OutboundBulkhead bulkhead, CanonicalJson json,
                             DeadLetterAlerter alerter, ApiAuthRouter authRouter)
    {
        this(props, taskMapper, attemptMapper, submissionService, executor, bulkhead, json,
                alerter, authRouter, List.of());
    }

    @Autowired
    public ApiOutboundFacade(OutboundProperties props, ApiOutboundTaskMapper taskMapper,
                             ApiOutboundAttemptMapper attemptMapper, OutboundSubmissionService submissionService,
                             OutboundApiExecutor executor, OutboundBulkhead bulkhead, CanonicalJson json,
                             DeadLetterAlerter alerter, ApiAuthRouter authRouter,
                             List<OutcomeClassifier> classifiers)
    {
        this.props = props;
        this.taskMapper = taskMapper;
        this.attemptMapper = attemptMapper;
        this.submissionService = submissionService;
        this.executor = executor;
        this.bulkhead = bulkhead;
        this.json = json;
        this.alerter = alerter;
        this.authRouter = authRouter;
        this.classifiers = classifiers == null ? List.of() : List.copyOf(classifiers);
    }

    public String workerId()
    {
        return workerId;
    }

    @Autowired(required = false)
    public void setQuotaGuard(TenantQuotaGuard quotaGuard)
    {
        this.quotaGuard = quotaGuard;
    }

    private TenantQuotaGuard quotaGuard()
    {
        if (quotaGuard != null)
        {
            return quotaGuard;
        }
        return submissionService == null ? null : submissionService.quotaGuard();
    }

    private static String guardTenant(String tenantId)
    {
        return tenantId == null || tenantId.isBlank() ? null : tenantId.trim();
    }

    // ==========================================================================
    // 投递
    // ==========================================================================
    /** 异步投递：业务方拿 taskId（字符串对外），后续由调度器推进 */
    public ApiOutboundTask submit(OutboundSubmission submission)
    {
        return submissionService.submit(submission);
    }

    /**
     * 幂等预读：命中即返回原任务，供对外接入层区分 202（新建）与 200（重复提交）。
     *
     * <p>这里读到的行不代表「不会再投一次」——去重的权威始终是
     * {@code (tenant_id, idempotency_key)} 唯一索引。并发下两个请求都可能预读为空，
     * 然后由 {@link OutboundSubmissionService#submit} 的兜底回读收敛成同一条任务。
     */
    public ApiOutboundTask findExisting(String tenantId, String idempotencyKey)
    {
        if (tenantId == null || tenantId.isBlank() || idempotencyKey == null || idempotencyKey.isBlank())
        {
            return null;
        }
        Date now = taskMapper.selectDbNow();
        if (now == null)
        {
            return null;
        }
        return taskMapper.selectByIdempotencyKey(tenantId.trim(), idempotencyKey.trim(),
                OutboundSubmissionService.idempotencyCutoff(props, now));
    }

    /**
     * 同步投递并立即执行一次（运维/低时延场景）。
     *
     * <p>仍然走完整的 claim → execute → 落库，而不是「直接调执行器」：
     * 否则这条路径没有 attempt 历史、没有租约、也就没有并发保护，两个运维同时点重推就会双发。
     */
    public OutboundResult submitAndExecute(OutboundSubmission submission)
    {
        String tenantId = guardTenant(submission == null ? null : submission.tenantId());
        TenantQuotaGuard guard = quotaGuard();
        boolean acquired = false;
        if (guard != null && tenantId != null)
        {
            if (!guard.tryAcquire(tenantId))
            {
                throw new ServiceException("该租户同步外呼并发已达上限 "
                        + props.getQuota().getConcurrencyPerTenant() + "，请稍后重试");
            }
            acquired = true;
        }
        try
        {
            ApiOutboundTask task = submissionService.submit(submission);
            ClaimedTask claimed = claim(task.getTaskId());
            if (claimed == null)
            {
                return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "CLAIM_LOST",
                        "任务已被其他实例领取", 0L);
            }
            return runClaimed(claimed);
        }
        finally
        {
            if (acquired)
            {
                guard.release(tenantId);
            }
        }
    }

    // ==========================================================================
    // 领取：条件 UPDATE 抢租约，提交后才允许发 HTTP
    // ==========================================================================
    /** 领取成功后的上下文：attemptNo 是刚自增的值，leaseToken 是后续所有写入的 fencing 依据 */
    public record ClaimedTask(ApiOutboundTask task, String leaseToken, int attemptNo, Date claimedAt)
    {
    }

    /**
     * @return null 表示没抢到（候选行已被别人领取或已不满足条件），调用方必须直接跳过
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ClaimedTask claim(Long taskId)
    {
        if (taskId == null)
        {
            return null;
        }
        Date now = taskMapper.selectDbNow();
        String leaseToken = UUID.randomUUID().toString().replace("-", "");
        Date leaseUntil = new Date(now.getTime() + Duration.ofSeconds(props.getRetry().getLeaseSeconds()).toMillis());
        int rows = taskMapper.claimOne(taskId, workerId, leaseToken, leaseUntil, now);
        if (rows != 1)
        {
            // 0 行 = 别人拿走了。这里不能重试也不能忽略：忽略就会拿旧快照去发请求
            log.debug("领取未命中，跳过: taskId={} worker={}", taskId, workerId);
            return null;
        }
        // MySQL 没有 INSERT...RETURNING，回读拿刚自增的 attempt_no（同一条 UPDATE 之后，值已确定）
        ApiOutboundTask task = taskMapper.selectClaimed(taskId);
        if (task == null)
        {
            log.warn("领取成功但回读为空（可能已被归档清理）: taskId={}", taskId);
            return null;
        }
        if (!leaseToken.equals(task.getLeaseToken()))
        {
            // 回读到的租约不是自己的：清理与接管在同一时刻发生过，本次作废
            log.warn("回读租约与本地不一致，放弃: taskId={}", taskId);
            return null;
        }
        return new ClaimedTask(task, leaseToken, task.getAttemptNo() == null ? 1 : task.getAttemptNo(), now);
    }

    /**
     * 同步执行一条已存在的任务（运维「立即重试」）。
     *
     * <p>与 {@link #submitAndExecute} 一样必须先抢到租约：直接调执行器会绕过 attempt 历史与
     * 并发保护，两个人同时点重推就是双发。抢不到就返回拒绝，让调用方知道别人在跑。
     */
    public OutboundResult runOneNow(Long taskId)
    {
        ApiOutboundTask row = taskMapper.selectById(taskId);
        if (row == null)
        {
            return OutboundResult.fail(OutboundOutcome.UNKNOWN, 0, "TASK_NOT_FOUND", "任务不存在", 0L);
        }
        String tenantId = guardTenant(row.getTenantId());
        TenantQuotaGuard guard = quotaGuard();
        boolean acquired = false;
        if (guard != null && tenantId != null)
        {
            if (!guard.tryAcquire(tenantId))
            {
                return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "TENANT_CONCURRENCY_FULL",
                        "该租户同步外呼并发已达上限 " + props.getQuota().getConcurrencyPerTenant()
                                + "，请稍后重试", 0L);
            }
            acquired = true;
        }
        try
        {
            // 终态行没有「到期」概念，先按状态机重推（attempt 归零、next_retry_time=now）再抢；
            // 非终态但没到期的，不去动它的 next_retry_time —— 那等于绕过退避策略猛戳对端。
            if (isTerminal(row.getStatus()))
            {
                if (taskMapper.requeueForReplay(taskId, taskMapper.selectDbNow(), workerId) != 1)
                {
                    return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "STATE_CHANGED",
                            "任务状态刚被其他实例改变，请刷新后重试", 0L);
                }
            }
            ClaimedTask claimed = claim(taskId);
            if (claimed == null)
            {
                return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "CLAIM_LOST",
                        "未到执行时间或已被其他实例领取", 0L);
            }
            return runClaimed(claimed);
        }
        finally
        {
            if (acquired)
            {
                guard.release(tenantId);
            }
        }
    }

    private static boolean isTerminal(String status)
    {
        return "SUCCESS".equals(status) || "FAILED_PERMANENT".equals(status)
                || "DEAD_LETTER".equals(status) || "CANCELLED".equals(status);
    }

    // ==========================================================================
    // 执行 + 落终态
    // ==========================================================================
    public OutboundResult runClaimed(ClaimedTask claimed)
    {
        ApiOutboundTask task = claimed.task();
        long start = System.nanoTime();
        OutboundRequest request;
        try
        {
            request = toRequest(task);
        }
        catch (PayloadCorruptException e)
        {
            // 报文坏了重试一万次也还是坏，直接终结（静默发一个空 body 才是灾难）
            log.warn("外呼任务报文损坏: taskId={} cause={}", task.getTaskId(), e.getMessage());
            OutboundResult r = OutboundResult.fail(OutboundOutcome.FORBIDDEN_TARGET, 0, "PAYLOAD_CORRUPT",
                    e.getMessage(), 0L);
            finishPermanent(claimed, r);
            recordAttempt(claimed, r, "PAYLOAD_CORRUPT", start);
            return r;
        }

        OutboundResult result = invoke(request);
        long costMs = Math.max(0L, (System.nanoTime() - start) / 1_000_000L);
        OutboundResult stamped = new OutboundResult(result.success(), result.outcome(), result.statusCode(),
                result.headers(), result.body(), result.responseBytes(), result.truncated(), costMs,
                result.errorCode(), result.errorMessage());
        stamped = classifyOutcome(stamped, task);

        if ((stamped.outcome() == OutboundOutcome.HTTP_ERROR
                && (stamped.statusCode() == 401 || stamped.statusCode() == 403))
                || stamped.outcome() == OutboundOutcome.WECOM_TOKEN_INVALID)
        {
            // 对端 401 或业务层 token 失效码都要通知策略失效缓存，否则一路重试到死信
            authRouter.notifyFailure(stamped.statusCode(), task.getAuthType(), task.getCredentialKey());
        }

        boolean fenced = dispatch(claimed, stamped);
        recordAttempt(claimed, stamped, fenced ? stamped.errorCode() : "LEASE_LOST", start);
        return stamped;
    }

    /** 业务层结局修正：只调整 outcome/errorCode，不改变已发生的 HTTP 事实与耗时 */
    private OutboundResult classifyOutcome(OutboundResult raw, ApiOutboundTask task)
    {
        if (classifiers.isEmpty() || !raw.success())
        {
            return raw;
        }
        String url = task.getTargetScheme() + "://" + task.getTargetHost()
                + (task.getTargetPath() == null || task.getTargetPath().isBlank() ? "/" : task.getTargetPath());
        for (OutcomeClassifier c : classifiers)
        {
            OutboundResult adjusted = c.classify(raw, task.getAuthType(), url);
            if (adjusted != null)
            {
                return adjusted;
            }
        }
        return raw;
    }

    /** 舱壁在这里，不在执行器里：permit 的获取与释放必须同栈，跨层传就容易漏 release */
    private OutboundResult invoke(OutboundRequest request)
    {
        String host = hostOf(request.url());
        if (host != null && !bulkhead.tryAcquire(host))
        {
            // 本地排队只是把延迟转嫁给上游，而且租约在等的期间照样在流失 —— 必须快速失败
            return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "BULKHEAD_FULL",
                    "本机并发已达上限", 0L);
        }
        try
        {
            return executor.execute(request);
        }
        finally
        {
            if (host != null)
            {
                bulkhead.release(host);
            }
        }
    }

    /**
     * 按结局分派状态转移。
     *
     * @return true 表示转移已落库；false 表示租约丢失、本次结果作废
     */
    private boolean dispatch(ClaimedTask claimed, OutboundResult r)
    {
        ApiOutboundTask task = claimed.task();
        int attemptNo = claimed.attemptNo();
        int maxAttempts = task.getMaxAttempts() == null ? props.getRetry().getMaxAttempts() : task.getMaxAttempts();

        switch (r.outcome())
        {
            case OK ->
            {
                return guard(taskMapper.finishSuccess(task.getTaskId(), claimed.leaseToken(), r.statusCode(),
                        "OK", r.responseBytes(), r.truncated() ? 1 : 0,
                        (int) Math.min(Integer.MAX_VALUE, r.costMillis())), claimed, "SUCCESS");
            }
            // 本地限流：不是目标的错，退还 attempt，别把正常任务打进死信
            case REJECTED_BULKHEAD, CIRCUIT_OPEN ->
            {
                Date next = plus(claimed.claimedAt(), backoff(1, null).dividedBy(2));
                return guard(taskMapper.requeueLocalThrottle(task.getTaskId(), claimed.leaseToken(), next,
                        r.outcome().name(), r.errorCode(), trim(r.errorMessage())),
                        claimed, "RETRY_WAIT(本地限流)");
            }
            // 安全类拒绝：重试无意义
            case DNS_BLOCKED, FORBIDDEN_TARGET, REDIRECT_NOT_FOLLOWED, TOO_LARGE ->
            {
                return finishPermanent(claimed, r);
            }
            default ->
            {
                if (!r.retryable())
                {
                    return finishPermanent(claimed, r);
                }
                if (attemptNo >= maxAttempts)
                {
                    boolean ok = guard(taskMapper.moveDeadLetter(task.getTaskId(), claimed.leaseToken(),
                            r.statusCode(), r.outcome().name(), safeCode(r), trim(r.errorMessage()),
                            (int) Math.min(Integer.MAX_VALUE, r.costMillis())), claimed, "DEAD_LETTER");
                    if (ok)
                    {
                        alerter.onDeadLetter(task.getTenantId(), String.valueOf(task.getTaskId()),
                                task.getTargetHost(), r.outcome().name(), safeCode(r));
                    }
                    return ok;
                }
                Duration delay = backoff(attemptNo, retryAfter(r));
                Date next = plus(claimed.claimedAt(), delay);
                return guard(taskMapper.requeue(task.getTaskId(), claimed.leaseToken(), next, r.statusCode(),
                        r.outcome().name(), safeCode(r), trim(r.errorMessage()), retryAfterMillis(r),
                        (int) Math.min(Integer.MAX_VALUE, r.costMillis())), claimed, "RETRY_WAIT");
            }
        }
    }

    private boolean finishPermanent(ClaimedTask claimed, OutboundResult r)
    {
        ApiOutboundTask task = claimed.task();
        return guard(taskMapper.finishPermanent(task.getTaskId(), claimed.leaseToken(), r.statusCode(),
                r.outcome().name(), safeCode(r), trim(r.errorMessage()),
                (int) Math.min(Integer.MAX_VALUE, r.costMillis())), claimed, "FAILED_PERMANENT");
    }

    /** fencing 检查：0 行不是失败，是「别人接管了」，必须留痕但绝不覆盖新状态 */
    private boolean guard(int rows, ClaimedTask claimed, String target)
    {
        if (rows == 1)
        {
            return true;
        }
        log.warn("租约已丢失，本次结果作废: taskId={} -> {} attempt={} worker={}",
                claimed.task().getTaskId(), target, claimed.attemptNo(), workerId);
        return false;
    }

    // ==========================================================================
    // 退避与重试判定
    // ==========================================================================
    /** @param retryAfterHint 对端显式给的等待时间（已夹到上限），优先于指数退避 */
    Duration backoff(int attemptNo, Duration retryAfterHint)
    {
        if (retryAfterHint != null)
        {
            return retryAfterHint;
        }
        OutboundProperties.Retry p = props.getRetry();
        double base = p.getBaseDelay().toMillis();
        double raw = base * Math.pow(p.getMultiplier(), Math.max(0, attemptNo - 1));
        double capped = Math.min(raw, p.getMaxDelay().toMillis());
        // 抖动必须有：缺了它，对端恢复瞬间所有延迟任务同时打过去，二次打挂
        double jitter = 1.0 + (ThreadLocalRandom.current().nextDouble() * 2 - 1) * p.getJitterRatio();
        return Duration.ofMillis(Math.max(200L, (long) (capped * jitter)));
    }

    private Duration retryAfter(OutboundResult r)
    {
        Integer ms = retryAfterMillis(r);
        return ms == null ? null : Duration.ofMillis(ms);
    }

    private Integer retryAfterMillis(OutboundResult r)
    {
        if (r.headers() == null || r.headers().isEmpty())
        {
            return null;
        }
        String raw = null;
        for (Map.Entry<String, String> e : r.headers().entrySet())
        {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase("retry-after")
                    && e.getValue() != null && !e.getValue().isBlank())
            {
                // HTTP header 名称大小写不敏感；OutboundResult 保留了原始大小写
                raw = e.getValue();
                break;
            }
        }
        if (raw == null || raw.isBlank())
        {
            return null;
        }
        try
        {
            long sec = Long.parseLong(raw.trim());
            long ceiling = Math.max(0L, props.getRetry().getRetryAfterCeiling().toSeconds());
            // 对端回 86400 时必须夹住，否则任务挂一天，租约也早过期了
            long ms = Math.min(Math.max(sec, 0L), ceiling) * 1000L;
            return (int) Math.min(Integer.MAX_VALUE, ms);
        }
        catch (NumberFormatException e)
        {
            // HTTP-date 形式先不解析，退回指数退避
            return null;
        }
    }

    private static String safeCode(OutboundResult r)
    {
        return r.errorCode() == null ? r.outcome().name() : r.errorCode();
    }

    private static Date plus(Date base, Duration d)
    {
        return new Date(base.getTime() + d.toMillis());
    }

    private static String trim(String s)
    {
        if (s == null)
        {
            return null;
        }
        return s.length() > MAX_ERROR_MSG ? s.substring(0, MAX_ERROR_MSG) : s;
    }

    private static String hostOf(String url)
    {
        try
        {
            return java.net.URI.create(url).getHost();
        }
        catch (Exception e)
        {
            return null;
        }
    }

    // ==========================================================================
    // 行 → 请求（解析失败必须 fail-closed）
    // ==========================================================================
    OutboundRequest toRequest(ApiOutboundTask t)
    {
        Map<String, String> headers;
        Object body;
        Map<String, Object> query;
        try
        {
            headers = json.toStringMap(t.getRequestHeaders());
            body = json.toObjectMap(t.getRequestBody());
            query = json.toObjectMap(t.getQueryParams());
        }
        catch (Exception e)
        {
            // 静默返回空 Map 等于发一个没有签名、没有参数的请求 —— 必须失败
            throw new PayloadCorruptException("任务报文无法解析: " + e.getClass().getSimpleName(), e);
        }
        StringBuilder url = new StringBuilder(t.getTargetScheme()).append("://")
                .append(bracketedHost(t.getTargetHost()));
        if (t.getTargetPort() != null && !isDefaultPort(t))
        {
            url.append(':').append(t.getTargetPort());
        }
        url.append(t.getTargetPath() == null || t.getTargetPath().isBlank() ? "/" : t.getTargetPath());
        return new OutboundRequest(url.toString(), t.getHttpMethod(), headers, query,
                body == null ? Map.of() : body,
                Duration.ofMillis(t.getTimeoutMs() == null ? 10_000 : t.getTimeoutMs()),
                t.getAuthType(), t.getCredentialKey(), t.getTenantId());
    }

    private static String bracketedHost(String host)
    {
        if (host != null && host.indexOf(':') >= 0 && !(host.startsWith("[") && host.endsWith("]")))
        {
            return "[" + host + "]";
        }
        return host;
    }

    private static boolean isDefaultPort(ApiOutboundTask t)
    {
        int port = t.getTargetPort() == null ? 0 : t.getTargetPort();
        return ("http".equalsIgnoreCase(t.getTargetScheme()) && port == 80)
                || ("https".equalsIgnoreCase(t.getTargetScheme()) && port == 443);
    }

    /** 报文损坏：数据问题，不可重试 */
    static final class PayloadCorruptException extends RuntimeException
    {
        PayloadCorruptException(String msg, Throwable cause)
        {
            super(msg, cause);
        }
    }

    // ==========================================================================
    // 尝试历史（只追加）
    // ==========================================================================
    private void recordAttempt(ClaimedTask claimed, OutboundResult r, String errorCode, long startNanos)
    {
        try
        {
            ApiOutboundAttempt a = new ApiOutboundAttempt();
            a.setTaskId(claimed.task().getTaskId());
            a.setAttemptNo(claimed.attemptNo());
            a.setStartedTime(claimed.claimedAt());
            a.setFinishedTime(new Date());
            a.setStatusCode(r.statusCode());
            a.setOutcome(r.outcome().name());
            a.setErrorCode(errorCode == null ? r.outcome().name() : errorCode);
            a.setRetryAfterMs(retryAfterMillis(r));
            a.setDurationMs((int) Math.min(Integer.MAX_VALUE, Math.max(0L, r.costMillis())));
            a.setResponseBytes(r.responseBytes());
            a.setTruncated(r.truncated() ? 1 : 0);
            a.setRequestSha256(claimed.task().getBodySha256());
            a.setWorkerId(workerId);
            a.setGmtCreate(claimed.claimedAt());
            attemptMapper.insert(a);
        }
        catch (Exception e)
        {
            // 历史写失败不能改变任务状态，但必须留痕：丢了 attempt 就等于丢了签名对账依据
            log.error("写入外呼尝试历史失败: taskId={} attempt={}", claimed.task().getTaskId(),
                    claimed.attemptNo(), e);
        }
    }

    /** 运维重推：只从终态回到 PENDING，0 行表示状态不允许（如在途） */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public int requeueForReplay(Long taskId, String operator)
    {
        return taskMapper.requeueForReplay(taskId, taskMapper.selectDbNow(),
                operator == null ? "SYSTEM" : operator);
    }

    /** 运维取消：在途行不许直接取消，避免「已发出但被标记取消」 */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public int cancel(Long taskId, String operator)
    {
        return taskMapper.cancelTask(taskId, taskMapper.selectDbNow(), operator == null ? "SYSTEM" : operator);
    }

    public List<Long> dueTaskIds(int limit)
    {
        return taskMapper.selectDueCandidates(taskMapper.selectDbNow(), limit);
    }

    /** 集群统一时钟（租约、退避、清理边界都以它为准） */
    public Date dbNow()
    {
        return taskMapper.selectDbNow();
    }

    /**
     * 回收超时租约：把停在 RUNNING 且 lock_until 已过期的行退回 RETRY_WAIT，并退还本次 attempt。
     *
     * <p>这条 UPDATE 故意不带 fencing —— 清扫者本来就不是租约持有者，它以 lock_until 为准。
     *
     * @return 回收条数
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int reclaimExpiredLeases(Date now)
    {
        Date base = now == null ? taskMapper.selectDbNow() : now;
        // 到期即重派：租约本身已经是「给足原 worker 的时间窗」。若还要再等一个租约，
        // 进程被 kill 就要白等 2×lease 才有人接手。前提是 lease > 单次外呼最坏耗时
        // （connect + read-ceiling），否则不是重复投递而是必然重复投递 —— 见调度器的启动自检。
        return taskMapper.reclaimExpiredLeases(base, base);
    }

    /** 供测试与巡检：body 落库口径与实际发出字节一致（同一套序列化配置） */
    public byte[] canonicalBytes(Object body)
    {
        return json.toBytes(body);
    }

    /** 周期补发被窗口静默的死信汇总；由调度器维护入口触发 */
    public void flushDeadLetterDigest()
    {
        if (alerter != null)
        {
            alerter.flushDigest();
        }
    }

    /** 与 canonicalBytes 同源的文本形态，避免两处 toString 漂移 */
    public String canonicalText(Object body)
    {
        return new String(json.toBytes(body), StandardCharsets.UTF_8);
    }
}
