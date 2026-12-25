package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.policy.AllowlistTargetPolicy;
import com.bory.dataproc.outbound.policy.TenantAllowlistSource;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;

/**
 * 白名单分层的判定口径（动态优先 / YAML 兜底 / 两边皆空仍拒）。
 *
 * <p>这一层真正要证明的不是「能不能连上」，而是「哪一层说了算」：
 * <ul>
 *   <li>动态层非空时它<b>替换</b>而不是并上 YAML —— 运维在库里删掉一条域名必须真的生效，
 *       否则「收紧」动作被 YAML 兜底悄悄推翻，等于改了个寂寞；</li>
 *   <li>动态层为空（含读失败、抛异常）时回退 YAML，而不是放行也不是判死；</li>
 *   <li>两边都空一律 {@code TENANT_NOT_CONFIGURED} —— 兜底不是放行口子。</li>
 * </ul>
 *
 * <p>地址层用固定公网 IP 的桩校验器，避免用例依赖 DNS（离线构建里 example.com 都能解析失败）。
 * 「白名单命中 ≠ 地址校验豁免」单独用真实校验器验一次。
 *
 * @author bory
 */
@DisplayName("外呼白名单分层：动态优先、YAML 兜底、fail-closed")
class OutboundAllowlistPolicyTest
{
    private OutboundProperties props;
    private UrlSecurityValidator realValidator;

    @BeforeEach
    void setUp()
    {
        props = new OutboundProperties();
        props.getPolicy().setTenantAllowlist(new LinkedHashMap<>());
        realValidator = new UrlSecurityValidator(props.getHttp());
    }

    /** host 名单照判，地址一律当作公网可路由：把 DNS 从这组用例里摘出去 */
    private UrlSecurityValidator offlineValidator()
    {
        return new UrlSecurityValidator(props.getHttp())
        {
            @Override
            public List<InetAddress> resolveAndCheck(String host)
            {
                try
                {
                    // IP 字面量不走 DNS，离线构建里也稳定
                    return List.of(InetAddress.getByName("93.184.216.34"));
                }
                catch (UnknownHostException e)
                {
                    throw new IllegalStateException(e);
                }
            }
        };
    }

    private AllowlistTargetPolicy policy(TenantAllowlistSource source)
    {
        return new AllowlistTargetPolicy(props, offlineValidator(), source);
    }

    private static TenantAllowlistSource sourceOf(Map<String, List<String>> rows)
    {
        return tenant -> rows.getOrDefault(tenant, List.of());
    }

    private static Map<String, List<String>> rows(String tenant, String... patterns)
    {
        Map<String, List<String>> out = new LinkedHashMap<>();
        out.put(tenant, List.of(patterns));
        return out;
    }

    private void yaml(String tenant, String... patterns)
    {
        props.getPolicy().getTenantAllowlist().put(tenant, List.of(patterns));
    }

    @Test
    @DisplayName("动态层非空即替换 YAML：库里删掉的域名不会被子串兜底放行")
    void dynamicLayerReplacesYaml()
    {
        yaml("T_MIX", "yaml.example.com");
        AllowlistTargetPolicy policy = policy(sourceOf(rows("T_MIX", "db.example.com")));

        assertTrue(policy.isAllowed("T_MIX", "https://db.example.com/api", "POST"),
                "库里登记的域名被拒: " + policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_MIX", "https://yaml.example.com/api", "POST"),
                "YAML 兜底把动态层已删的域名放了出来");
        assertEquals("HOST_NOT_ALLOWED", policy.lastRejectCode());
    }

    @Test
    @DisplayName("动态层为空才回退 YAML；两边都空仍旧拒绝")
    void emptyDynamicLayerFallsBackThenCloses()
    {
        yaml("T_YAML", "yaml.example.com");
        AllowlistTargetPolicy policy = policy(sourceOf(Map.of()));

        assertTrue(policy.isAllowed("T_YAML", "https://yaml.example.com/api", "GET"),
                "没登记的租户应当走 YAML 兜底: " + policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_NONE", "https://yaml.example.com/api", "GET"));
        assertEquals("TENANT_NOT_CONFIGURED", policy.lastRejectCode(),
                "两边都空必须落回未配置，而不是放行");
    }

    @Test
    @DisplayName("开关关闭时动态层整体失效（现网可按 YAML 运行）")
    void dynamicDisabledReadsYamlOnly()
    {
        yaml("T_OFF", "yaml.example.com");
        props.getPolicy().setDynamicEnabled(false);
        AllowlistTargetPolicy policy = policy(sourceOf(rows("T_OFF", "db.example.com")));

        assertTrue(policy.isAllowed("T_OFF", "https://yaml.example.com/api", "GET"));
        assertFalse(policy.isAllowed("T_OFF", "https://db.example.com/api", "GET"),
                "dynamic-enabled=false 还去读库，配置开关形同虚设");
    }

    /**
     * 存储层抛异常时按「没登记」处理：回退 YAML。
     * 这条既防「缓存抖动把已放行租户判死」，也防「读失败当成空名单以外的第三种状态而放行」。
     */
    @Test
    @DisplayName("动态层抛异常/返回 null：回退 YAML，绝不静默放开")
    void dynamicLayerFailureFallsBackNeverAllows()
    {
        yaml("T_BOOM", "yaml.example.com");
        TenantAllowlistSource boom = tenant ->
        {
            throw new IllegalStateException("connection refused");
        };
        AllowlistTargetPolicy policy = policy(boom);

        assertTrue(policy.isAllowed("T_BOOM", "https://yaml.example.com/api", "GET"),
                "库不可用把 YAML 兜底也一并打死: " + policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_UNKNOWN", "https://anything.example.net/api", "GET"),
                "读失败 + 没兜底 = 放行，这是开放代理");

        AllowlistTargetPolicy nullish = policy(tenant -> null);
        assertTrue(nullish.isAllowed("T_BOOM", "https://yaml.example.com/api", "GET"),
                "来源返回 null 没被当作空集");
    }

    @Test
    @DisplayName("通配只吃子域：*.example.com 不放行裸域，也不跨租户借域名")
    void wildcardMatchesSubdomainOnly()
    {
        AllowlistTargetPolicy policy = policy(sourceOf(rows("T_WILDCARD", "*.partner.example.com")));

        assertTrue(policy.isAllowed("T_WILDCARD", "https://api.partner.example.com/hook", "POST"));
        assertFalse(policy.isAllowed("T_WILDCARD", "https://partner.example.com/hook", "POST"),
                "裸域被通配放行，白名单范围被放大了一级");
        assertEquals("HOST_NOT_ALLOWED", policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_OTHER", "https://api.partner.example.com/hook", "POST"),
                "别的租户借用了这套白名单");
        assertEquals("TENANT_NOT_CONFIGURED", policy.lastRejectCode());
    }

    /** 白名单是「允许去哪些域名」，SSRF 是「这些域名解析到哪」，两道闸不能互相豁免。 */
    @Test
    @DisplayName("白名单命中仍受地址校验：登记 127.0.0.1 也进不去内网")
    void allowlistHitStillSubjectToAddressChecks()
    {
        yaml("T_SSRF", "127.0.0.1");
        AllowlistTargetPolicy policy = new AllowlistTargetPolicy(props, realValidator);

        assertFalse(policy.isAllowed("T_SSRF", "https://127.0.0.1/latest/meta-data", "GET"));
        String code = policy.lastRejectCode();
        assertTrue(code.startsWith("TARGET_"), "没走地址层校验，直接放行了: " + code);
        assertNotEquals("TARGET_DNS_UNRESOLVED", code, "本机字面量应当被内网段拦下，而不是解析失败");
    }

    @Test
    @DisplayName("方法/租户缺失先拒，不消耗白名单查询")
    void rejectsBeforeConsultingAllowlist()
    {
        int[] calls = { 0 };
        AllowlistTargetPolicy policy = policy(tenant ->
        {
            calls[0]++;
            return List.of("db.example.com");
        });

        assertFalse(policy.isAllowed("  ", "https://db.example.com/api", "GET"));
        assertEquals("TENANT_MISSING", policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_A", "https://db.example.com/api", "OPTIONS"));
        assertEquals("METHOD_NOT_ALLOWED", policy.lastRejectCode());
        assertFalse(policy.isAllowed("T_A", "not-a-url", "GET"));
        assertEquals("URL_MALFORMED", policy.lastRejectCode());
        assertEquals(0, calls[0], "前置校验没拦住，白名单层被空跑");
    }

    @Test
    @DisplayName("lastRejectCode 按线程隔离：并发判定互不串码")
    void lastRejectCodeIsThreadIsolated() throws Exception
    {
        AllowlistTargetPolicy policy = policy(sourceOf(rows("T_A", "allowed.example.com")));
        CountDownLatch aRejected = new CountDownLatch(1);
        CountDownLatch bRejected = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try
        {
            Future<String> a = pool.submit(() ->
            {
                assertFalse(policy.isAllowed("T_A", "https://denied.example.com/api", "GET"));
                String first = policy.lastRejectCode();
                aRejected.countDown();
                assertTrue(bRejected.await(5, TimeUnit.SECONDS), "线程 B 未完成判定");
                return first + "|" + policy.lastRejectCode();
            });
            assertTrue(aRejected.await(5, TimeUnit.SECONDS), "线程 A 未完成判定");
            Future<String> b = pool.submit(() ->
            {
                assertFalse(policy.isAllowed("T_B", "https://allowed.example.com/api", "GET"));
                String first = policy.lastRejectCode();
                bRejected.countDown();
                return first + "|" + policy.lastRejectCode();
            });
            assertEquals("HOST_NOT_ALLOWED|HOST_NOT_ALLOWED", a.get(5, TimeUnit.SECONDS),
                    "线程 B 的拒绝码覆盖了线程 A 的 ThreadLocal 结果");
            assertEquals("TENANT_NOT_CONFIGURED|TENANT_NOT_CONFIGURED", b.get(5, TimeUnit.SECONDS),
                    "线程 B 的拒绝码在自身线程内不稳定");
        }
        finally
        {
            pool.shutdownNow();
        }
        assertEquals("ALLOWED", policy.lastRejectCode(), "工作线程的判定污染了调用线程的拒绝码");
    }
}
