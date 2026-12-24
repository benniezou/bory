package com.bory.dataproc.outbound.openapi;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;

/**
 * 对外接入层的鉴权与限流闸门（纯 Java，不依赖 servlet，便于在 bory-dataproc 内单测）。
 *
 * <p>四条不可协商的口径：
 * <ol>
 *   <li><b>默认关闭</b>：{@code enabled=false} 时任何请求都是 401/503，不给「代码先上、key 后配」
 *       留一条谁都能投的出网通道 —— 这条通道能让服务器按调用方给的 URL 发请求，等价于内网探测入口；</li>
 *   <li><b>租户只认表头</b>：调用主体由 {@code X-Api-Key + X-Tenant-Id} 共同确定，key 与租户不一致
 *       直接 401。绝不从请求体里取 tenantId，否则 A 租户拿自己的 key 就能投到 B 租户的白名单与配额下；</li>
 *   <li><b>只存摘要</b>：配置里是密钥的 SHA-256（hex），比对时对入参算摘要再做定长比较，
 *       原文既不落库也不进日志（与 {@code CredentialResolver}、{@code dispatch_source.password} 同一口径）；</li>
 *   <li><b>限流失败即拒</b>：{@code rate-per-minute <= 0} 视为「不放行」而不是「不限制」，
 *       配错一个 0 就放开闸门是典型的兜底反向错误。</li>
 * </ol>
 *
 * <p>限流是<b>本 JVM 窗口</b>：多节点各算各的，因此它是「单节点不被一个租户刷爆」的护栏，
 * 不是全局配额 —— 全局收敛由 {@code quota.pending-per-tenant}（按库内未完成行数）负责。
 *
 * @author bory
 */
public class OutboundOpenApiGuard
{
    private static final Logger log = LoggerFactory.getLogger(OutboundOpenApiGuard.class);

    public static final String HEADER_API_KEY = "X-Api-Key";

    public static final String HEADER_TENANT_ID = "X-Tenant-Id";

    public static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";

    /** 契约上限：租户 64、幂等键 128（超长直接拒，不给下游列宽制造截断） */
    static final int MAX_TENANT_LEN = 64;

    static final int MAX_IDEMPOTENCY_LEN = 128;

    /** 摘要必须是 64 位十六进制；形态不对的配置条目一律丢弃而不是当通配 */
    private static final Pattern HEX64 = Pattern.compile("^[0-9a-f]{64}$");

    private final OutboundProperties props;

    /** 租户 -> 允许的历史摘要（轮换期可并存），构造期定稿 */
    private final Map<String, List<String>> digests;

    /** 租户 -> 当前分钟窗口。上限是防止「有效租户数」被写成无限（正常部署里只有几十条） */
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    private static final int WINDOW_PRUNE_THRESHOLD = 512;

    public OutboundOpenApiGuard(OutboundProperties props)
    {
        this.props = props;
        this.digests = resolveDigests(props.getOpenapi());
        if (isEnabled() && digests.isEmpty())
        {
            log.warn("外呼对外接入层已开启但没有登记任何 client，所有请求都会被拒（fail-closed）");
        }
        else if (!digests.isEmpty())
        {
            log.info("外呼对外接入层就绪：enabled={} 租户 {} 个，单租户每分钟上限 {}",
                    isEnabled(), digests.size(), ratePerMinute());
        }
    }

    public boolean isEnabled()
    {
        return props.getOpenapi().isEnabled();
    }

    public int ratePerMinute()
    {
        return props.getOpenapi().getRatePerMinute();
    }

    /** 已登记的租户集合（只读，供运维页与自证：没有登记就等于通道不存在） */
    public List<String> tenants()
    {
        return List.copyOf(digests.keySet());
    }

    /**
     * 校验一次机器调用并占用限流额度。
     *
     * @return 归一化后的租户号（后续所有落库与查询只允许用它）
     * @throws OpenApiRejectException 通道未开、缺头、key 不匹配、超频
     */
    public String authenticate(String tenantId, String apiKey)
    {
        if (!isEnabled())
        {
            // 码用 GATEWAY_DISABLED 而不是 UNAUTHORIZED：这是部署状态，调用方换 key 没用，
            // 给它 UNAUTHORIZED 只会让人围着凭证排障，而真正要做的是去配 clients/client-seed
            throw new OpenApiRejectException(OutboundOpenApiErrors.GATEWAY_DISABLED, 503,
                    "对外接入层未启用（bory.outbound.openapi.enabled=false）");
        }
        String tenant = tenantId == null ? "" : tenantId.trim();
        if (tenant.isEmpty() || tenant.length() > MAX_TENANT_LEN)
        {
            // 与 key 错误同码同状态：不区分「租户不存在」与「租户没填」，免得拿 401/404 差值枚举租户
            throw new OpenApiRejectException(OpenApiRejectException.UNAUTHORIZED, 401,
                    "缺少或非法的 " + HEADER_TENANT_ID);
        }
        List<String> allowed = digests.get(tenant);
        if (allowed == null || allowed.isEmpty() || apiKey == null || apiKey.isBlank())
        {
            throw new OpenApiRejectException(OpenApiRejectException.UNAUTHORIZED, 401,
                    "凭证校验未通过");
        }
        byte[] presented = CanonicalJson.sha256Hex(apiKey.getBytes(StandardCharsets.UTF_8))
                .getBytes(StandardCharsets.UTF_8);
        boolean matched = false;
        for (String hex : allowed)
        {
            // 定长比较：轮换期多条摘要逐条比，任何一条命中即通过，命中与否不通过耗时区分
            if (MessageDigest.isEqual(presented, hex.getBytes(StandardCharsets.UTF_8)))
            {
                matched = true;
                break;
            }
        }
        if (!matched)
        {
            log.warn("外呼接入层鉴权失败: tenant={}（key 摘要不匹配，来源已记入访问日志）", tenant);
            throw new OpenApiRejectException(OpenApiRejectException.UNAUTHORIZED, 401,
                    "凭证校验未通过");
        }
        if (!tryAcquire(tenant))
        {
            throw new OpenApiRejectException(OpenApiRejectException.QUOTA_EXCEEDED, 429,
                    "租户 " + tenant + " 超出每分钟 " + ratePerMinute() + " 次的外呼投递限制");
        }
        return tenant;
    }

    /**
     * 异步投递必须有幂等键：对端超时重发时，没有键就是双发。
     * 同步 {@code /execute} 允许不带（调用方拿的是即时结果，重放由它自己决定）。
     */
    public String requireIdempotencyKey(String idempotencyKey)
    {
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (key.isEmpty() || key.length() > MAX_IDEMPOTENCY_LEN)
        {
            throw new OpenApiRejectException(OpenApiRejectException.INVALID_REQUEST, 400,
                    HEADER_IDEMPOTENCY_KEY + " 必填且长度不超过 " + MAX_IDEMPOTENCY_LEN);
        }
        return key;
    }

    /** 固定分钟窗口：窗口切换即重置，跨节点不共享（见类注释） */
    private boolean tryAcquire(String tenant)
    {
        int limit = ratePerMinute();
        if (limit <= 0)
        {
            return false;
        }
        long bucket = System.currentTimeMillis() / 60_000L;
        if (windows.size() > WINDOW_PRUNE_THRESHOLD)
        {
            windows.entrySet().removeIf(e -> e.getValue().minute != bucket);
        }
        Window w = windows.compute(tenant, (k, old) ->
                old != null && old.minute == bucket ? old : new Window(bucket));
        return w.count.incrementAndGet() <= limit;
    }

    private static final class Window
    {
        private final long minute;

        private final AtomicInteger count = new AtomicInteger();

        private Window(long minute)
        {
            this.minute = minute;
        }
    }

    /**
     * clients 与 client-seed 合并，条目按 hex 形态过滤。
     *
     * <p>{@code client-seed} 是给 env 用的单行写法（{@code t=hex,t2=hex}）：K8s Secret / 配置中心
     * 塞一段字符串比塞嵌套 YAML 可靠得多，但它同样只允许摘要，明文进 env 也不进仓库。
     */
    private static Map<String, List<String>> resolveDigests(OutboundProperties.Openapi cfg)
    {
        Map<String, List<String>> out = new LinkedHashMap<>();
        cfg.getClients().forEach((tenant, list) ->
        {
            for (String hex : list)
            {
                addDigest(out, tenant, hex, "clients");
            }
            out.putIfAbsent(normalize(tenant), List.of());
        });
        String seed = cfg.getClientSeed();
        if (seed != null && !seed.isBlank())
        {
            for (String pair : seed.split(","))
            {
                int at = pair.indexOf('=');
                if (at <= 0)
                {
                    log.warn("忽略形态异常的 client-seed 片段（应为 tenant=sha256hex）: {}", pair.trim());
                    continue;
                }
                addDigest(out, pair.substring(0, at), pair.substring(at + 1), "client-seed");
            }
        }
        Map<String, List<String>> frozen = new LinkedHashMap<>();
        out.forEach((tenant, list) ->
        {
            if (!list.isEmpty())
            {
                frozen.put(tenant, Collections.unmodifiableList(new ArrayList<>(list)));
            }
        });
        return Collections.unmodifiableMap(frozen);
    }

    private static void addDigest(Map<String, List<String>> sink, String tenant, String hex, String from)
    {
        String t = normalize(tenant);
        String h = hex == null ? "" : hex.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty() || !HEX64.matcher(h).matches())
        {
            log.warn("忽略 {} 里非法的 key 摘要（必须是 64 位 hex 的 SHA-256）: tenant={}", from, tenant);
            return;
        }
        List<String> list = sink.computeIfAbsent(t, k -> new ArrayList<>());
        if (!list.contains(h))
        {
            list.add(h);
        }
    }

    private static String normalize(String tenant)
    {
        return tenant == null ? "" : tenant.trim();
    }
}
