package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OpenApiRejectException;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiErrors;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;

/**
 * 对外机器接入层闸门的行为锁。
 *
 * <p>这里盯的不是「能不能通过」而是<b>拒绝时泄露了什么</b>：一个把「租户不存在」和「key 不对」
 * 分成 404/401 或分成不同文案的实现，等于给持有任意一把合法 key 的人开了租户枚举接口；
 * 一个把配置里非法摘要条目当成放行的实现，等于配错一行 YAML 就打开整条出网通道。
 * 所以断言里既有正例也有形态异常的配置。
 *
 * @author bory
 */
@DisplayName("外呼对外接入层：鉴权与限流")
class OutboundOpenApiGuardTest
{
    private static final String TENANT = "mes-line3";

    /** 配置里存的是摘要，明文只存在于调用方 */
    private static final String RAW_KEY = "sk_live_0f3a9c7b41e64d82a5c1";

    private static String digest(String raw)
    {
        return CanonicalJson.sha256Hex(raw.getBytes(StandardCharsets.UTF_8));
    }

    private static OutboundProperties props(boolean enabled, int ratePerMinute,
            Map<String, List<String>> clients, String seed)
    {
        OutboundProperties.Openapi openapi = new OutboundProperties.Openapi();
        openapi.setEnabled(enabled);
        openapi.setRatePerMinute(ratePerMinute);
        openapi.setClients(clients);
        openapi.setClientSeed(seed);
        OutboundProperties props = new OutboundProperties();
        props.setOpenapi(openapi);
        return props;
    }

    private static OutboundOpenApiGuard guard(Map<String, List<String>> clients)
    {
        return new OutboundOpenApiGuard(props(true, 120, clients, ""));
    }

    private static Map<String, List<String>> oneTenant()
    {
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put(TENANT, List.of(digest(RAW_KEY)));
        return clients;
    }

    /** 拒绝码/状态取回，便于逐条断言「不泄露差异」 */
    private static OpenApiRejectException reject(OutboundOpenApiGuard guard, String tenant, String key)
    {
        return assertThrows(OpenApiRejectException.class, () -> guard.authenticate(tenant, key));
    }

    @Test
    @DisplayName("通道未开启时一律 503，凭证正确也不放行")
    void disabledChannelRefusesEvenValidCredentials()
    {
        OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props(false, 120, oneTenant(), ""));
        OpenApiRejectException reject = reject(guard, TENANT, RAW_KEY);
        assertEquals(503, reject.getHttpStatus(),
                "未启用是部署状态而不是调用方凭证问题，不能和 401 混用状态码");
        assertEquals(OutboundOpenApiErrors.GATEWAY_DISABLED, reject.getCode(),
                "码也必须区别于鉴权失败：给 UNAUTHORIZED 会让调用方围着 key 排障");
        assertTrue(guard.tenants().contains(TENANT), "登记关系与开关是两件事：关掉通道不该抹掉配置");
    }

    @Test
    @DisplayName("登记为空即全拒（fail-closed）")
    void emptyRegistryRefusesEverything()
    {
        OutboundOpenApiGuard guard = guard(Map.of());
        assertEquals(List.of(), guard.tenants());
        OpenApiRejectException reject = reject(guard, TENANT, RAW_KEY);
        assertEquals(OpenApiRejectException.UNAUTHORIZED, reject.getCode());
        assertEquals(401, reject.getHttpStatus());
    }

    @Test
    @DisplayName("缺租户、超长按、未知租户、错 key 四种情况口径完全一致")
    void rejectionsCarryNoEnumerationOracle()
    {
        OutboundOpenApiGuard guard = guard(oneTenant());
        // 表头形态问题归一类，凭证问题归一类，两类之间只有码相同、没有状态码或 404/409 之类的差值
        OpenApiRejectException absent = reject(guard, null, RAW_KEY);
        OpenApiRejectException blank = reject(guard, "   ", RAW_KEY);
        OpenApiRejectException tooLong = reject(guard, "t".repeat(65), RAW_KEY);
        assertEquals(absent.getMessage(), blank.getMessage());
        assertEquals(absent.getMessage(), tooLong.getMessage());

        OpenApiRejectException unknown = reject(guard, "erp-not-registered", RAW_KEY);
        OpenApiRejectException wrongKey = reject(guard, TENANT, "sk_wrong");
        OpenApiRejectException missingKey = reject(guard, TENANT, null);
        // 「租户没登记」与「key 不对」必须同文案同码同状态，否则这条端点就是租户枚举探针
        assertEquals(wrongKey.getMessage(), unknown.getMessage());
        assertEquals(wrongKey.getMessage(), missingKey.getMessage());

        for (OpenApiRejectException r : List.of(absent, blank, tooLong, unknown, wrongKey, missingKey))
        {
            assertEquals(OpenApiRejectException.UNAUTHORIZED, r.getCode(), "拒绝码不得区分拒绝原因");
            assertEquals(401, r.getHttpStatus(),
                    "状态码不得区分拒绝原因，尤其不能给未知租户 404: " + r.getMessage());
        }
    }

    @Test
    @DisplayName("密钥按原样比对，不做 trim（避免两侧口径不一致的静默失败）")
    void apiKeyIsComparedVerbatim()
    {
        OutboundOpenApiGuard guard = guard(oneTenant());
        assertEquals(401, reject(guard, TENANT, null).getHttpStatus());
        assertEquals(401, reject(guard, TENANT, "").getHttpStatus());
        assertEquals(401, reject(guard, TENANT, "  ").getHttpStatus());
        // 表头里多一个空格是客户端配置事故，必须表现为 401 而不是「悄悄匹配上另一个密钥」
        assertEquals(401, reject(guard, TENANT, " " + RAW_KEY).getHttpStatus());
        assertEquals(401, reject(guard, TENANT, RAW_KEY + " ").getHttpStatus());
    }

    @Test
    @DisplayName("正确租户 + 正确 key 放行，租户号归一化后返回")
    void validPairAuthenticates()
    {
        assertEquals(TENANT, guard(oneTenant()).authenticate(TENANT, RAW_KEY));
        // 租户号两侧空白是常见客户端行为，归一化后仍应命中同一个租户
        assertEquals(TENANT, guard(oneTenant()).authenticate("  " + TENANT + " ", RAW_KEY));
    }

    @Test
    @DisplayName("轮换期两条摘要并存，新旧 key 都能过")
    void rotatedDigestsCoexist()
    {
        String oldKey = "sk_old_aaaaaaaaaaaaaaaaaaaa";
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put(TENANT, List.of(digest(oldKey), digest(RAW_KEY)));
        OutboundOpenApiGuard guard = guard(clients);
        assertEquals(TENANT, guard.authenticate(TENANT, oldKey));
        assertEquals(TENANT, guard.authenticate(TENANT, RAW_KEY));
        assertEquals(401, reject(guard, TENANT, "sk_retired").getHttpStatus());
    }

    @Test
    @DisplayName("key 属于别的租户时不放行（租户与凭证必须成对）")
    void credentialsAreScopedToTheirTenant()
    {
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put("wms", List.of(digest("sk_wms")));
        clients.put(TENANT, List.of(digest(RAW_KEY)));
        OutboundOpenApiGuard guard = guard(clients);
        assertEquals(401, reject(guard, "wms", RAW_KEY).getHttpStatus());
        assertEquals(401, reject(guard, TENANT, "sk_wms").getHttpStatus());
    }

    @Test
    @DisplayName("非 64 位 hex 的摘要条目只会被丢弃，永远不会变成通配")
    void malformedDigestEntriesNeverBecomeWildcards()
    {
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put("wild", List.of("*"));
        clients.put("short", List.of("abc123"));
        clients.put("plain", List.of(RAW_KEY));
        clients.put("blank", List.of(""));
        clients.put("nonhex", List.of("z".repeat(64)));
        OutboundOpenApiGuard guard = guard(clients);
        assertEquals(List.of(), guard.tenants(),
                "只剩非法条目的租户等于没登记，必须从可用租户里消失而不是放行");
        for (String tenant : List.of("wild", "short", "plain", "blank", "nonhex"))
        {
            assertEquals(401, reject(guard, tenant, RAW_KEY).getHttpStatus(),
                    tenant + " 的非法摘要被当成了放行条件");
            assertEquals(401, reject(guard, tenant, "*").getHttpStatus());
        }
    }

    @Test
    @DisplayName("大写 hex 摘要归一化后可用（YAML 里常有人抄成大写）")
    void uppercaseDigestStillWorks()
    {
        Map<String, List<String>> clients = new LinkedHashMap<>();
        clients.put(TENANT, List.of(digest(RAW_KEY).toUpperCase(Locale.ROOT)));
        assertEquals(TENANT, guard(clients).authenticate(TENANT, RAW_KEY));
    }

    @Test
    @DisplayName("client-seed 与 clients 合并，形态异常片段只记日志不吞成通配")
    void seedMergesWithClientsAndIgnoresMalformedPairs()
    {
        String wmsKey = "sk_wms_1234567890";
        String seed = "wms=" + digest(wmsKey) + ",noequals,=onlyhex," + digest(RAW_KEY);
        OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props(true, 120, oneTenant(), seed));
        assertEquals(TENANT, guard.authenticate(TENANT, RAW_KEY));
        assertEquals("wms", guard.authenticate("wms", wmsKey));
        // 片段缺 tenant 时，整段 hex 不能被当成任意租户的 key
        assertEquals(401, reject(guard, "unknown-tenant", RAW_KEY).getHttpStatus());
        assertTrue(guard.tenants().containsAll(List.of(TENANT, "wms")));
        assertEquals(2, guard.tenants().size(), "非法片段不应产生新租户: " + guard.tenants());
    }

    @Test
    @DisplayName("超过每分钟上限即 429，且按租户独立计数")
    void rateLimitIsPerTenantAndReturns429()
    {
        Map<String, List<String>> clients = oneTenant();
        clients.put("wms", List.of(digest("sk_wms")));
        OutboundProperties props = props(true, 2, clients, "");
        OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props);

        assertEquals(TENANT, guard.authenticate(TENANT, RAW_KEY));
        assertEquals(TENANT, guard.authenticate(TENANT, RAW_KEY));
        OpenApiRejectException third = reject(guard, TENANT, RAW_KEY);
        assertEquals(OpenApiRejectException.QUOTA_EXCEEDED, third.getCode());
        assertEquals(429, third.getHttpStatus(), "限流必须是 429，对端 SDK 靠它做退避");
        assertTrue(third.getMessage().contains(TENANT), "限流文案要指认是哪个租户，便于运维定位刷量方");

        // 别的租户不受影响：限流是「单租户刷不爆」，不是全局熔断
        assertEquals("wms", guard.authenticate("wms", "sk_wms"));
    }

    @Test
    @DisplayName("rate-per-minute<=0 视为拒绝而不是无限放行")
    void zeroRateMeansDenyNotUnlimited()
    {
        for (int rate : new int[] { 0, -1 })
        {
            OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props(true, rate, oneTenant(), ""));
            OpenApiRejectException reject = reject(guard, TENANT, RAW_KEY);
            assertEquals(OpenApiRejectException.QUOTA_EXCEEDED, reject.getCode(),
                    "rate=" + rate + " 时错把「配 0」当成了「不限制」");
            assertEquals(429, reject.getHttpStatus());
        }
    }

    @Test
    @DisplayName("鉴权失败的请求不占用限流额度（否则错 key 重放能锁死合法调用方）")
    void failedAuthDoesNotConsumeQuota()
    {
        OutboundProperties props = props(true, 1, oneTenant(), "");
        OutboundOpenApiGuard guard = new OutboundOpenApiGuard(props);
        assertEquals(401, reject(guard, TENANT, "sk_wrong").getHttpStatus());
        assertEquals(TENANT, guard.authenticate(TENANT, RAW_KEY),
                "一次失败的探测不应把合法调用方的额度吃掉");
        assertEquals(429, reject(guard, TENANT, RAW_KEY).getHttpStatus());
    }

    @Test
    @DisplayName("幂等键：缺失、纯空白、超长一律 400")
    void idempotencyKeyContract()
    {
        OutboundOpenApiGuard guard = guard(oneTenant());
        OpenApiRejectException missing = assertThrows(OpenApiRejectException.class,
                () -> guard.requireIdempotencyKey(null));
        assertEquals(OpenApiRejectException.INVALID_REQUEST, missing.getCode());
        assertEquals(400, missing.getHttpStatus());
        assertEquals(400, assertThrows(OpenApiRejectException.class,
                () -> guard.requireIdempotencyKey("   ")).getHttpStatus());
        assertEquals(400, assertThrows(OpenApiRejectException.class,
                () -> guard.requireIdempotencyKey("k".repeat(129))).getHttpStatus(),
                "超过列宽上限必须拒，交给下游截断会让重放判定失效");
        assertEquals(128, guard.requireIdempotencyKey("k".repeat(128)).length(),
                "128 是列宽上限，边界值必须可用");
        assertEquals("req-1", guard.requireIdempotencyKey("  req-1  "), "入库前需归一化");
    }

    @Test
    @DisplayName("表头名与 openapi.yaml 一致（改名等于对端 SDK 全断）")
    void headerNamesArePinned()
    {
        assertEquals("X-Api-Key", OutboundOpenApiGuard.HEADER_API_KEY);
        assertEquals("X-Tenant-Id", OutboundOpenApiGuard.HEADER_TENANT_ID);
        assertEquals("Idempotency-Key", OutboundOpenApiGuard.HEADER_IDEMPOTENCY_KEY);
    }
}
