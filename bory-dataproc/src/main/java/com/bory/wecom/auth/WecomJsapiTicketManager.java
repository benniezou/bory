package com.bory.wecom.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.auth.ApiAuthRouter;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.wecom.api.WecomApiPaths;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.config.WecomTokenCache;

/**
 * 企业微信 JS-SDK ticket 生命周期：{@code jsapi_ticket} 与 {@code agent_config} ticket。
 *
 * <p>与 {@link WecomAccessTokenManager} 同构的三条设计：
 * <ol>
 *   <li><b>直连瞬态执行，不进 Outbox</b>：签名接口需要同步拿到 ticket 才能算 SHA-1，
 *       Outbox 只能返回任务行拿不到响应体；ticket 与 token 一样是可缓存凭证，无需留痕重试；</li>
 *   <li><b>{@code access_token} 不自己注入</b>：请求带 {@code auth_type=WECOM_ACCESS_TOKEN}，
 *       由 {@link ApiAuthRouter} 作为 {@code RequestPreparer} 在 URI 定稿前注入，
 *       因此本类完全不接触 corpsecret，也不复制一份 token 获取逻辑；</li>
 *   <li><b>{@link ObjectProvider} 延迟取执行器 + 虚拟线程单飞</b>：避免与
 *       {@code ApiAuthRouter → WecomAccessTokenAuthStrategy} 形成构造环，并发首次取
 *       ticket 的 N 个请求共享一个 {@link CompletableFuture}。</li>
 * </ol>
 *
 * <p>缓存键只含 corpId、ticket 类型与凭据引用键的摘要；条件失效防止旧请求误删新 ticket。
 *
 * @author bory
 */
@Component
public class WecomJsapiTicketManager
{
    private static final Logger log = LoggerFactory.getLogger(WecomJsapiTicketManager.class);

    private static final String TICKET_CACHE_PREFIX = "dataproc:wecom:ticket:";
    private static final int MIN_TTL_SECONDS = 60;
    /** token 失效类 errcode：通知策略条件失效，下一次发送瞬间会带上新 token */
    private static final Set<Integer> INVALID_TOKEN_ERRCODES = Set.of(40014, 42001);

    /** 两种官方 ticket，各自带路径与额外 query（已剥离出路径常量表） */
    public enum TicketType
    {
        JSAPI(WecomApiPaths.Core.GET_JSAPI_TICKET, Map.of()),
        AGENT_CONFIG(WecomApiPaths.Core.GET_AGENT_CONFIG_TICKET, Map.of("type", "agent_config"));

        private final String path;
        private final Map<String, Object> query;

        TicketType(String path, Map<String, Object> query)
        {
            this.path = path;
            this.query = query;
        }

        public String path()
        {
            return path;
        }

        public Map<String, Object> query()
        {
            return query;
        }
    }

    private final WecomProperties props;
    private final ObjectProvider<OutboundApiExecutor> executorProvider;
    private final OutboundApiExecutor executor;
    private final ObjectProvider<ApiAuthRouter> routerProvider;
    private final ApiAuthRouter router;
    private final CanonicalJson json;
    private final WecomTokenCache cache;
    private final ConcurrentHashMap<String, CompletableFuture<String>> inflight = new ConcurrentHashMap<>();
    private final Executor virtualThreads = Executors.newVirtualThreadPerTaskExecutor();

    /** Spring 装配入口：执行器与路由都延迟解析，打破策略 ↔ 执行器的构造环 */
    @Autowired
    public WecomJsapiTicketManager(WecomProperties props,
                                   ObjectProvider<OutboundApiExecutor> executorProvider,
                                   ObjectProvider<ApiAuthRouter> routerProvider,
                                   CanonicalJson json, WecomTokenCache cache)
    {
        this.props = props;
        this.executorProvider = executorProvider;
        this.executor = null;
        this.routerProvider = routerProvider;
        this.router = null;
        this.json = json;
        this.cache = cache;
    }

    /** 直连构造：供单元测试注入本地 stub 执行器与路由 */
    public WecomJsapiTicketManager(WecomProperties props, OutboundApiExecutor executor,
                                   ApiAuthRouter router, CanonicalJson json, WecomTokenCache cache)
    {
        this.props = props;
        this.executorProvider = null;
        this.executor = executor;
        this.routerProvider = null;
        this.router = router;
        this.json = json;
        this.cache = cache;
    }

    /** 取指定类型的 ticket，凭据引用键取 {@code bory.wecom.credential-key} */
    public String getTicket(TicketType type)
    {
        return getTicket(type, props.getCredentialKey());
    }

    public String getTicket(TicketType type, String credentialKey)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("ticket 类型不能为空");
        }
        String key = cacheKey(type, credentialKey);
        String cached = cache.get(key);
        if (cached != null && !cached.isBlank())
        {
            return cached;
        }
        CompletableFuture<String> future = inflight.computeIfAbsent(key,
                k -> CompletableFuture.supplyAsync(() -> fetch(type, credentialKey, k), virtualThreads));
        try
        {
            return future.join();
        }
        catch (CompletionException e)
        {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re)
            {
                throw re;
            }
            throw new IllegalStateException("获取企业微信 " + type.name().toLowerCase() + " ticket 失败", cause);
        }
        finally
        {
            inflight.remove(key, future);
        }
    }

    /** 条件失效：仅当缓存值与失败请求所用 ticket 一致时删除（或传 null 强制失效当前值） */
    public void invalidate(TicketType type, String usedTicket)
    {
        String key = cacheKey(type, props.getCredentialKey());
        if (usedTicket == null)
        {
            cache.invalidateIfMatch(key, cache.get(key));
            return;
        }
        cache.invalidateIfMatch(key, usedTicket);
    }

    private String fetch(TicketType type, String credentialKey, String cacheKey)
    {
        OutboundRequest request = new OutboundRequest(
                props.url(type.path()), "GET", Map.of(), type.query(), null,
                props.getTimeout(), WecomAccessTokenAuthStrategy.TYPE, credentialKey);
        OutboundApiExecutor activeExecutor = executor != null ? executor : executorProvider.getObject();
        OutboundResult result = activeExecutor.execute(request);
        if (!result.success())
        {
            throw new IllegalStateException("获取企业微信 ticket 失败: outcome=" + result.outcome()
                    + " errorCode=" + result.errorCode());
        }
        Map<String, Object> body = json.toObjectMap(result.body());
        if (body == null)
        {
            throw new IllegalStateException("企业微信 ticket 响应不是合法 JSON");
        }
        Object code = body.get("errcode");
        if (code instanceof Number n && n.intValue() != 0)
        {
            int errcode = n.intValue();
            if (INVALID_TOKEN_ERRCODES.contains(errcode))
            {
                notifyTokenFailure(credentialKey);
            }
            throw new IllegalStateException("企业微信 ticket 被拒绝: errcode=" + errcode);
        }
        Object ticket = body.get("ticket");
        Object expires = body.get("expires_in");
        if (!(ticket instanceof String s) || s.isBlank() || !(expires instanceof Number n) || n.longValue() <= 0)
        {
            throw new IllegalStateException("企业微信 ticket 响应缺少 ticket 或 expires_in");
        }
        int margin = Math.max(0, Math.min(props.getJssdk().getTicketRefreshMarginSeconds(),
                (int) Math.max(0, n.longValue() / 2)));
        long ttl = Math.max(MIN_TTL_SECONDS, n.longValue() - margin);
        cache.put(cacheKey, s, Duration.ofSeconds(ttl));
        log.info("企业微信 ticket 已刷新: type={} corpId={} ttl={}s",
                type.name().toLowerCase(), props.getCorpId(), ttl);
        return s;
    }

    /** 直连执行路径不经过 facade 的 notifyFailure，这里补一次条件失效通知 */
    private void notifyTokenFailure(String credentialKey)
    {
        ApiAuthRouter active = router != null
                ? router : (routerProvider == null ? null : routerProvider.getIfAvailable());
        if (active != null)
        {
            active.notifyFailure(401, WecomAccessTokenAuthStrategy.TYPE, credentialKey);
        }
    }

    private String cacheKey(TicketType type, String credentialKey)
    {
        String ref = credentialKey == null ? "" : credentialKey;
        return TICKET_CACHE_PREFIX + CanonicalJson.sha256Hex(
                (props.getCorpId() + ":" + type.name() + ":" + ref).getBytes(StandardCharsets.UTF_8));
    }
}
