package com.bory.wecom.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.bory.common.exception.ServiceException;
import com.bory.wecom.auth.WecomJsapiTicketManager;
import com.bory.wecom.auth.WecomJsapiTicketManager.TicketType;
import com.bory.wecom.config.WecomJssdkProperties;
import com.bory.wecom.config.WecomProperties;

/**
 * 企业微信 JS-SDK 配置签名服务（仅 {@code bory.wecom.jssdk.enabled=true} 时注册）。
 *
 * <p>签名口径与官方一致：
 * <pre>
 * raw = "jsapi_ticket=" + ticket + "&noncestr=" + nonceStr
 *     + "&timestamp=" + timestamp + "&url=" + 去掉 # 片段后的当前页面完整 URL
 * signature = SHA-1(raw) 的小写十六进制
 * </pre>
 *
 * <p>两个安全约束：
 * <ol>
 *   <li><b>URL 白名单是组件级比较，不是字符串 startswith</b>：
 *       {@code https://a.com.evil.com/} 不会被 {@code https://a.com} 前缀放过；
 *       空白名单直接拒绝（fail-closed），避免本服务沦为任意页面的免费签名机。</li>
 *   <li><b>ticket 只经 {@link WecomJsapiTicketManager} 直连获取并缓存</b>，
 *       签名包里不含 ticket、access_token 或任何凭据；日志只记类型与耗时。</li>
 * </ol>
 *
 * <p>{@code ww.register} 需要 config 签名；用到 agentConfig 时另调
 * {@link #signAgentConfig(String)}（同一算法，换成 {@code agent_config} ticket）。
 *
 * @author bory
 */
@Component
@ConditionalOnProperty(prefix = "bory.wecom.jssdk", name = "enabled", havingValue = "true")
public class WecomJsSdkSignature
{
    private static final Logger log = LoggerFactory.getLogger(WecomJsSdkSignature.class);

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int NONCE_BYTES = 16;

    private final WecomProperties props;
    private final WecomJsapiTicketManager ticketManager;

    public WecomJsSdkSignature(WecomProperties props, WecomJsapiTicketManager ticketManager)
    {
        this.props = props;
        this.ticketManager = ticketManager;
    }

    /** 前端 {@code ww.register} 需要的完整签名包（不含 ticket 本身） */
    public record ConfigSignature(String corpId, int agentId, long timestamp,
                                  String nonceStr, String signature, String url)
    {
    }

    /** 生成 JS-SDK config 签名（jsapi_ticket） */
    public ConfigSignature sign(String pageUrl)
    {
        return sign(pageUrl, TicketType.JSAPI);
    }

    /** 生成 agentConfig 签名（agent_config ticket），算法相同、ticket 不同 */
    public ConfigSignature signAgentConfig(String pageUrl)
    {
        return sign(pageUrl, TicketType.AGENT_CONFIG);
    }

    private ConfigSignature sign(String pageUrl, TicketType type)
    {
        String url = normalizeAndAuthorize(pageUrl);
        String ticket = ticketManager.getTicket(type);
        long timestamp = Instant.now().getEpochSecond();
        String nonceStr = nonce();
        String signature = sha1(ticket, nonceStr, timestamp, url);
        log.info("企业微信 JS-SDK 签名完成: type={} agentId={}", type.name().toLowerCase(), props.getAgentId());
        return new ConfigSignature(props.getCorpId(), props.getAgentId(), timestamp, nonceStr, signature, url);
    }

    /** 纯函数签名，供测试向量与外部复用；不做 URL 白名单校验（调用方负责） */
    public static String sha1(String ticket, String nonceStr, long timestamp, String url)
    {
        String raw = "jsapi_ticket=" + ticket + "&noncestr=" + nonceStr
                + "&timestamp=" + timestamp + "&url=" + url;
        try
        {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(raw.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("JDK 缺少 SHA-1", e);
        }
    }

    /** 去掉 # 及之后片段，并按 scheme/host/port/path 组件校验可信前缀 */
    public String normalizeAndAuthorize(String pageUrl)
    {
        if (pageUrl == null || pageUrl.isBlank())
        {
            throw new ServiceException("签名页面 URL 不能为空");
        }
        int hash = pageUrl.indexOf('#');
        String url = hash >= 0 ? pageUrl.substring(0, hash) : pageUrl;
        URI uri;
        try
        {
            uri = URI.create(url);
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException("签名页面 URL 格式非法");
        }
        if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null
                || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())))
        {
            throw new ServiceException("签名页面 URL 必须是无用户信息的绝对 http(s) 地址");
        }
        WecomJssdkProperties cfg = props.getJssdk();
        List<String> prefixes = cfg.getAllowedUrlPrefixes();
        if (prefixes == null || prefixes.isEmpty())
        {
            throw new ServiceException("未配置 bory.wecom.jssdk.allowed-url-prefixes，拒绝签发（fail-closed）");
        }
        for (String prefix : prefixes)
        {
            if (matches(uri, prefix))
            {
                return url;
            }
        }
        throw new ServiceException("签名页面 URL 不在允许的前缀内");
    }

    /** 组件级匹配，杜绝 host 后缀混淆与路径越界 */
    private static boolean matches(URI candidate, String prefix)
    {
        if (prefix == null || prefix.isBlank())
        {
            return false;
        }
        URI p;
        try
        {
            p = URI.create(prefix.trim());
        }
        catch (IllegalArgumentException e)
        {
            log.warn("忽略非法的 allowed-url-prefixes 配置项");
            return false;
        }
        if (!p.isAbsolute() || p.getHost() == null
                || !p.getScheme().equalsIgnoreCase(candidate.getScheme())
                || !p.getHost().equalsIgnoreCase(candidate.getHost())
                || effectivePort(p) != effectivePort(candidate))
        {
            return false;
        }
        String pp = p.getRawPath() == null || p.getRawPath().isEmpty() ? "/" : p.getRawPath();
        String cp = candidate.getRawPath() == null || candidate.getRawPath().isEmpty()
                ? "/" : candidate.getRawPath();
        if ("/".equals(pp))
        {
            return true;
        }
        String base = pp.endsWith("/") ? pp.substring(0, pp.length() - 1) : pp;
        return cp.equals(base) || cp.startsWith(base + "/");
    }

    private static int effectivePort(URI uri)
    {
        if (uri.getPort() != -1)
        {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static String nonce()
    {
        byte[] bytes = new byte[NONCE_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes).toLowerCase(Locale.ROOT);
    }
}
