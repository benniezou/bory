package com.bory.wecom.auth;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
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

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.config.WecomTokenCache;

/**
 * 企业微信 access_token 生命周期管理：缓存、进程内单飞、条件失效与强制重取。
 *
 * <p>三个刻意的设计：
 * <ol>
 *   <li><b>gettoken 直连瞬态执行，不进 Outbox</b>：corpsecret 必须出现在 query 中，落任务表就等于
 *       把密钥抄进可导出的文本列；这里直接走 {@link OutboundApiExecutor}（仍保有 DNS 钉扎与
 *       SSRF 校验），只在发送瞬间的栈上持有明文；</li>
 *   <li><b>用 {@link ObjectProvider} 延迟取执行器</b>：执行器依赖 {@code ApiAuthRouter}，路由又依赖
 *       {@code WecomAccessTokenAuthStrategy}，后者依赖本类；直接构造注入会形成 Spring 单例环；</li>
 *   <li><b>JDK 25 虚拟线程承载单飞</b>：并发首次取 token 的 N 个请求共享同一个
 *       {@link CompletableFuture}，只发出一次 gettoken。</li>
 * </ol>
 *
 * @author bory
 */
@Component
public class WecomAccessTokenManager
{
    private static final Logger log = LoggerFactory.getLogger(WecomAccessTokenManager.class);

    public static final String TOKEN_QUERY_PARAM = "access_token";
    private static final String TOKEN_CACHE_PREFIX = "dataproc:wecom:token:";
    private static final String OFFICIAL_HOST = "qyapi.weixin.qq.com";
    private static final int MIN_TTL_SECONDS = 60;

    private final WecomProperties props;
    private final CredentialResolver credentialResolver;
    private final ObjectProvider<OutboundApiExecutor> executorProvider;
    private final OutboundApiExecutor executor;
    private final CanonicalJson json;
    private final WecomTokenCache cache;
    private final ConcurrentHashMap<String, CompletableFuture<String>> inflight = new ConcurrentHashMap<>();
    private final Executor virtualThreads = Executors.newVirtualThreadPerTaskExecutor();

    /** Spring 装配入口：只在真正调用 gettoken 时解析执行器，打破策略 ↔ 执行器的构造环 */
    @Autowired
    public WecomAccessTokenManager(WecomProperties props,
                                   @Autowired(required = false) CredentialResolver credentialResolver,
                                   ObjectProvider<OutboundApiExecutor> executorProvider,
                                   CanonicalJson json, WecomTokenCache cache)
    {
        assertTrustedBaseUrl(props.getBaseUrl());
        this.props = props;
        this.credentialResolver = credentialResolver;
        this.executorProvider = executorProvider;
        this.executor = null;
        this.json = json;
        this.cache = cache;
    }

    /** 直连构造：供单元测试注入本地 stub 执行器 */
    public WecomAccessTokenManager(WecomProperties props, CredentialResolver credentialResolver,
                                   OutboundApiExecutor executor, CanonicalJson json, WecomTokenCache cache)
    {
        assertTrustedBaseUrl(props.getBaseUrl());
        this.props = props;
        this.credentialResolver = credentialResolver;
        this.executorProvider = null;
        this.executor = executor;
        this.json = json;
        this.cache = cache;
    }

    public String getToken(String credentialKey)
    {
        String key = cacheKey(credentialKey);
        String cached = cache.get(key);
        if (cached != null && !cached.isBlank())
        {
            return cached;
        }
        CompletableFuture<String> future = inflight.computeIfAbsent(key,
                k -> CompletableFuture.supplyAsync(() -> fetch(credentialKey, k), virtualThreads));
        try
        {
            return future.join();
        }
        catch (CompletionException e)
        {
            // join() 会把业务失败包成 CompletionException；解开后让调用方看到真实原因
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re)
            {
                throw re;
            }
            throw new IllegalStateException("获取企业微信 access_token 失败", cause);
        }
        finally
        {
            inflight.remove(key, future);
        }
    }

    /** 条件失效：仅当缓存 token 与失败请求所用 token 一致（或 usedToken 为空强制失效） */
    public void invalidate(String credentialKey, String usedToken)
    {
        String key = cacheKey(credentialKey);
        if (usedToken == null)
        {
            cache.invalidateIfMatch(key, cache.get(key));
            return;
        }
        cache.invalidateIfMatch(key, usedToken);
    }

    private String fetch(String credentialKey, String key)
    {
        if (credentialResolver == null)
        {
            throw new IllegalStateException("未配置 CredentialResolver，无法获取企业微信 corpsecret（fail-closed）");
        }
        String secret = credentialResolver.resolve(props.getTenantId(), credentialKey);
        if (secret == null || secret.isBlank())
        {
            throw new IllegalStateException("企业微信凭据不存在: " + credentialKey);
        }
        // query 里的 corpsecret 只在本次调用栈上存在，绝不落库或记日志
        OutboundRequest request = new OutboundRequest(
                props.url("/cgi-bin/gettoken"), "GET", Map.of(),
                Map.of("corpid", props.getCorpId(), "corpsecret", secret),
                null, props.getTimeout(), null, null);
        OutboundApiExecutor activeExecutor = executor != null ? executor : executorProvider.getObject();
        OutboundResult result = activeExecutor.execute(request);
        if (!result.success())
        {
            throw new IllegalStateException("获取企业微信 access_token 失败: outcome=" + result.outcome()
                    + " errorCode=" + result.errorCode());
        }
        Map<String, Object> body = json.toObjectMap(result.body());
        if (body == null)
        {
            throw new IllegalStateException("企业微信 gettoken 响应不是合法 JSON");
        }
        Object code = body.get("errcode");
        if (code instanceof Number n && n.intValue() != 0)
        {
            throw new IllegalStateException("企业微信 gettoken 被拒绝: errcode=" + n.intValue());
        }
        Object token = body.get("access_token");
        Object expires = body.get("expires_in");
        if (!(token instanceof String s) || s.isBlank() || !(expires instanceof Number n) || n.longValue() <= 0)
        {
            throw new IllegalStateException("企业微信 gettoken 响应缺少 access_token 或 expires_in");
        }
        // 提前刷新窗口不得超过有效期的一半，避免把短有效期 token 缓存成已过期
        int margin = Math.max(0, Math.min(props.getRefreshMarginSeconds(),
                (int) Math.max(0, n.longValue() / 2)));
        long ttl = Math.max(MIN_TTL_SECONDS, n.longValue() - margin);
        cache.put(key, s, Duration.ofSeconds(ttl));
        log.info("企业微信 access_token 已刷新: corpId={} agentId={} ttl={}s",
                props.getCorpId(), props.getAgentId(), ttl);
        return s;
    }

    /** 缓存键只含 corpId 与凭据引用键的摘要，不含 secret */
    private String cacheKey(String credentialKey)
    {
        String ref = credentialKey == null ? "" : credentialKey;
        return TOKEN_CACHE_PREFIX + CanonicalJson.sha256Hex(
                (props.getCorpId() + ":" + ref).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 防 secret 被错误配置外带到任意主机：生产仅允许官方域名；
     * 环回地址仅供本地 Mock 测试，不构成对外 exfiltration 通道。
     */
    private static void assertTrustedBaseUrl(String baseUrl)
    {
        URI uri = URI.create(baseUrl);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean loopback = "127.0.0.1".equals(host) || "localhost".equals(host);
        if (loopback)
        {
            return;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !OFFICIAL_HOST.equals(host))
        {
            throw new IllegalArgumentException("bory.wecom.base-url 必须为 https://" + OFFICIAL_HOST);
        }
    }
}
