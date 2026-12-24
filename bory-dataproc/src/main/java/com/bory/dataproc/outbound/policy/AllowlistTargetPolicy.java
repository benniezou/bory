package com.bory.dataproc.outbound.policy;

import com.bory.dataproc.outbound.config.OutboundProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * 白名单实现：租户 -&gt; host 清单 + 地址层校验，四条判定任何一条不满足就拒（fail-closed）。
 *
 * <p>未配置白名单的租户直接拒：「没配置就放行」等于开了个开放代理。
 * 通配 {@code *.example.com} 只匹配子域、不匹配裸域 —— 「通配吃掉根域」是白名单最常见的越权来源。
 *
 * <p>host 清单两层来源，动态优先、静态兜底：{@link TenantAllowlistSource}（库/缓存）里该租户
 * 有启用行就以它为准，一条都没有才回退 {@code bory.outbound.policy.tenant-allowlist}。
 * 兜底不是放行口子 —— 两边都空仍然落回 {@code TENANT_NOT_CONFIGURED}；来源读失败同样按「没登记」
 * 处理，让动态层出故障时行为退回改动前，而不是静默放开。
 *
 * @author bory
 */
public class AllowlistTargetPolicy implements TargetPolicy
{
    private static final Logger log = LoggerFactory.getLogger(AllowlistTargetPolicy.class);

    private final OutboundProperties props;
    private final UrlSecurityValidator validator;
    private final TrustedOriginPolicy trustedOrigins;
    private final TenantAllowlistSource dynamicSource;

    private volatile String lastRejectCode = "ALLOWED";

    public AllowlistTargetPolicy(OutboundProperties props, UrlSecurityValidator validator,
                                TrustedOriginPolicy trustedOrigins)
    {
        this(props, validator, trustedOrigins, null);
    }

    public AllowlistTargetPolicy(OutboundProperties props, UrlSecurityValidator validator,
                                 TrustedOriginPolicy trustedOrigins, TenantAllowlistSource dynamicSource)
    {
        this.props = props;
        this.validator = validator;
        this.trustedOrigins = trustedOrigins;
        this.dynamicSource = dynamicSource;
    }

    @Override
    public String lastRejectCode()
    {
        return lastRejectCode;
    }

    @Override
    public boolean isAllowed(String tenantId, String url, String method)
    {
        if (isBlank(tenantId))
        {
            return reject("TENANT_MISSING", "租户标识为空");
        }
        if (isBlank(method))
        {
            return reject("METHOD_MISSING", "方法为空");
        }
        List<String> methods = props.getPolicy().getAllowedMethods();
        if (methods == null || !methods.contains(method.trim().toUpperCase(Locale.ROOT)))
        {
            return reject("METHOD_NOT_ALLOWED", "方法不在白名单: " + method);
        }
        String host = hostOf(url);
        if (host == null)
        {
            return reject("URL_MALFORMED", "URL 无法解析出主机名");
        }
        List<String> dynamic = dynamicPatterns(tenantId);
        List<String> allowed = dynamic;
        String layer = "DB";
        if (allowed.isEmpty())
        {
            List<String> yaml = props.getPolicy().getTenantAllowlist().get(tenantId);
            allowed = yaml == null ? List.of() : yaml;
            layer = "YAML";
        }
        if (allowed.isEmpty())
        {
            return reject("TENANT_NOT_CONFIGURED", "租户未配置出网白名单: " + tenantId);
        }
        if (!matchesAny(host, allowed))
        {
            return reject("HOST_NOT_ALLOWED", "host 不在租户白名单（" + layer + " 层）: " + host);
        }
        // 受信任内网 origin（泛微 OA 这类固定目标）：origin + 网段双匹配才放行
        if (trustedOrigins.isTrusted(url))
        {
            lastRejectCode = "ALLOWED";
            return true;
        }
        try
        {
            validator.validate(url);
        }
        catch (UrlSecurityValidator.TargetRejectedException e)
        {
            return reject("TARGET_" + e.code(), "目标地址校验失败: " + e.getMessage());
        }
        lastRejectCode = "ALLOWED";
        return true;
    }

    /**
     * 动态层读取。没接来源或开关关闭时返回空集，行为与纯 YAML 时代逐字一致；
     * 这里再兜一层异常，是为了换实现或库没建时不会把投递链路炸断 —— 读不到就回退兜底，
     * 而不是静默放开。
     */
    private List<String> dynamicPatterns(String tenantId)
    {
        if (dynamicSource == null || !props.getPolicy().isDynamicEnabled())
        {
            return List.of();
        }
        try
        {
            List<String> patterns = dynamicSource.patternsOf(tenantId);
            return patterns == null ? List.of() : patterns;
        }
        catch (RuntimeException e)
        {
            log.warn("动态白名单读取异常，回退 YAML 兜底: tenant={} err={}", tenantId, e.toString());
            return List.of();
        }
    }

    private boolean reject(String code, String message)
    {
        lastRejectCode = code;
        log.debug("外呼目标被策略拒绝: code={} msg={}", code, message);
        return false;
    }

    private static boolean isBlank(String s)
    {
        return s == null || s.trim().isEmpty();
    }

    static String hostOf(String url)
    {
        if (url == null || url.isBlank())
        {
            return null;
        }
        try
        {
            return URI.create(url.trim()).getHost();
        }
        catch (Exception e)
        {
            return null;
        }
    }

    static boolean matchesAny(String host, List<String> patterns)
    {
        String h = host.toLowerCase(Locale.ROOT);
        for (String pattern : patterns)
        {
            if (pattern == null || pattern.isBlank())
            {
                continue;
            }
            String p = pattern.trim().toLowerCase(Locale.ROOT);
            if (p.startsWith("*."))
            {
                String suffix = p.substring(1);
                if (h.endsWith(suffix) && h.length() > suffix.length())
                {
                    return true;
                }
            }
            else if (h.equals(p))
            {
                return true;
            }
        }
        return false;
    }
}
