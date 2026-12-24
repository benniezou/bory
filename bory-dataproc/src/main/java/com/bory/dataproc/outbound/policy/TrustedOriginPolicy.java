package com.bory.dataproc.outbound.policy;

import com.bory.dataproc.outbound.config.OutboundProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 受信任内网 origin —— 用来安全地访问内网泛微 OA，而不是「跳过 SSRF 校验」。
 *
 * <p>上一版 {@code if (trustedHosts.contains(host)) return true;} 的三个漏洞：只比 host 则端口全放开
 * （{@code http://192.168.10.50:6379} 也能打）；host 相同但解析结果由 DNS 决定（重绑定后可打到
 * 169.254.169.254）；不比 scheme 则明文打到 OA。这里要求三件事同时成立：
 * <ol>
 *   <li>scheme + host + port 精确等于配置里的一个 origin（端口必须显式写）；</li>
 *   <li>解析出的<b>每一个</b>地址都落在声明的网段内；</li>
 *   <li>URL 里没有 userinfo。</li>
 * </ol>
 * 只声明 origin 不声明网段等于没约束 —— 构造期直接拒绝启动，而不是运行期默默放行。
 *
 * @author bory
 */
public class TrustedOriginPolicy
{
    private static final Logger log = LoggerFactory.getLogger(TrustedOriginPolicy.class);

    private record Origin(String scheme, String host, int port)
    {
        static Origin of(URI uri)
        {
            if (uri.getScheme() == null || uri.getHost() == null)
            {
                return null;
            }
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            int port = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);
            return new Origin(scheme, uri.getHost().toLowerCase(Locale.ROOT), port);
        }
    }

    private final List<Origin> origins;
    private final List<CidrMatcher> cidrs;

    public TrustedOriginPolicy(OutboundProperties.Policy policy)
    {
        List<Origin> parsedOrigins = new ArrayList<>();
        for (String raw : policy.getTrustedInternalOrigins())
        {
            Origin o = parse(raw);
            if (o != null)
            {
                parsedOrigins.add(o);
            }
            else
            {
                log.warn("忽略非法的 bory.outbound.policy.trusted-internal-origin（必须带 scheme 与端口）: {}", raw);
            }
        }
        List<CidrMatcher> parsedCidrs = new ArrayList<>();
        for (String raw : policy.getTrustedInternalCidrs())
        {
            CidrMatcher c = CidrMatcher.of(raw);
            if (c != null)
            {
                parsedCidrs.add(c);
            }
            else
            {
                log.warn("忽略非法的 bory.outbound.policy.trusted-internal-cidr: {}", raw);
            }
        }
        if (!parsedOrigins.isEmpty() && parsedCidrs.isEmpty())
        {
            throw new IllegalStateException(
                    "配置了 bory.outbound.policy.trusted-internal-origins 但未配置 trusted-internal-cidrs，拒绝启动");
        }
        this.origins = List.copyOf(parsedOrigins);
        this.cidrs = List.copyOf(parsedCidrs);
    }

    /** 端口写死是硬要求，这里刻意不放开「省略端口=默认端口」的写法 */
    private static Origin parse(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            return null;
        }
        try
        {
            URI u = URI.create(raw.trim());
            if (u.getPort() <= 0)
            {
                return null;
            }
            return Origin.of(u);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    public boolean isTrusted(String url)
    {
        if (origins.isEmpty() || url == null || url.isBlank())
        {
            return false;
        }
        URI uri;
        try
        {
            uri = URI.create(url.trim());
        }
        catch (Exception e)
        {
            return false;
        }
        if (uri.getUserInfo() != null)
        {
            return false;
        }
        Origin target = Origin.of(uri);
        if (target == null || origins.stream().noneMatch(o -> o.equals(target)))
        {
            return false;
        }
        List<InetAddress> resolved;
        try
        {
            resolved = List.of(InetAddress.getAllByName(target.host()));
        }
        catch (Exception e)
        {
            log.warn("trusted origin 解析失败: {}", target.host());
            return false;
        }
        for (InetAddress a : resolved)
        {
            boolean inRange = cidrs.stream().anyMatch(c -> c.contains(a.getAddress()));
            if (!inRange)
            {
                log.warn("trusted origin {} 解析到 {}，不在声明网段内，拒绝（疑似 DNS 劫持）",
                        target.host(), a.getHostAddress());
                return false;
            }
        }
        return !resolved.isEmpty();
    }

    public int originCount()
    {
        return origins.size();
    }
}
