package com.bory.dataproc.outbound.auth;

import com.bory.dataproc.outbound.exec.OutboundApiExecutor;
import com.bory.dataproc.outbound.exec.OutboundApiExecutor.RequestDecorator;
import com.bory.dataproc.outbound.exec.SigningContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 鉴权路由：按任务行的 auth_type 选策略，作为 {@link RequestDecorator} 挂在执行器上。
 *
 * <p>两个刻意设计：<b>类型未知就抛（fail-closed）</b>，跳过鉴权继续发等于把需要凭据的请求
 * 裸发出去，对端回 401 后被当成本地正常、对端故障，一路重试到死信；
 * <b>构造期校验类型唯一</b>，否则运行期谁生效取决于 bean 注入顺序。
 *
 * @author bory
 */
public class ApiAuthRouter implements RequestDecorator, OutboundApiExecutor.RequestPreparer
{
    private static final Logger log = LoggerFactory.getLogger(ApiAuthRouter.class);

    private final Map<String, ApiAuthStrategy> byType = new LinkedHashMap<>();

    public ApiAuthRouter(List<ApiAuthStrategy> strategies)
    {
        for (ApiAuthStrategy s : (strategies == null ? List.<ApiAuthStrategy>of() : strategies))
        {
            String t = normalize(s.type());
            if (t == null)
            {
                throw new IllegalStateException("ApiAuthStrategy 的 type() 不能为空: " + s.getClass().getName());
            }
            ApiAuthStrategy prev = byType.putIfAbsent(t, s);
            if (prev != null)
            {
                throw new IllegalStateException("鉴权类型重复: " + t + " -> " + prev.getClass().getName()
                        + " / " + s.getClass().getName());
            }
        }
        log.info("外呼鉴权策略注册: {}", byType.keySet());
    }

    /**
     * URI 定稿前追加查询参数（企业微信 access_token 等）。
     *
     * <p>与 {@link #decorate} 一样 fail-closed：未知 authType 直接抛，绝不裸发。
     * 目标地址已在 {@code UrlSecurityValidator} 校验过后才进入本钩子，查询参数只进 path?query，
     * 不改变 host / port，因此不会打开 SSRF 缺口。
     */
    @Override
    public Map<String, Object> prepare(String authType, String credentialKey, String tenantId)
    {
        String type = normalize(authType);
        if (type == null || "NONE".equals(type))
        {
            return Map.of();
        }
        ApiAuthStrategy strategy = byType.get(type);
        if (strategy == null)
        {
            throw new IllegalStateException("未知鉴权类型: " + authType + "，可用类型: " + byType.keySet());
        }
        Map<String, Object> params = strategy.queryParams(
                new ApiAuthStrategy.AuthContext(type, credentialKey, tenantId));
        return params == null ? Map.of() : params;
    }

    @Override
    public void decorate(SigningContext ctx)
    {
        String type = normalize(ctx.authType());
        if (type == null || "NONE".equals(type))
        {
            return;
        }
        ApiAuthStrategy strategy = byType.get(type);
        if (strategy == null)
        {
            throw new IllegalStateException("未知鉴权类型: " + ctx.authType() + "，可用类型: " + byType.keySet());
        }
        try
        {
            strategy.apply(ctx, new ApiAuthStrategy.AuthContext(type, ctx.credentialKey(), ctx.tenantId()));
        }
        catch (RuntimeException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            // 策略内部异常（密钥库不可用）必须变成本地失败，让调度层按可重试处理
            throw new IllegalStateException("鉴权注入失败: type=" + type, e);
        }
    }

    /** 对端 401/403 时由调度层触发，让对应策略失效本地凭据 */
    public void notifyFailure(int statusCode, String authType, String credentialKey)
    {
        String type = normalize(authType);
        if (type == null)
        {
            return;
        }
        ApiAuthStrategy strategy = byType.get(type);
        if (strategy == null)
        {
            return;
        }
        try
        {
            strategy.onAuthFailure(statusCode, new ApiAuthStrategy.AuthContext(type, credentialKey));
        }
        catch (Exception e)
        {
            log.warn("onAuthFailure 处理失败: type={} status={}", type, statusCode, e);
        }
    }

    public int strategyCount()
    {
        return byType.size();
    }

    private static String normalize(String type)
    {
        return type == null || type.isBlank() ? null : type.trim().toUpperCase(Locale.ROOT);
    }
}
