package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import com.bory.dataproc.outbound.config.OutboundProperties;

/**
 * P-07 配置漂移的收口证明：{@code bory.outbound.*} 是唯一命名集，且 YAML 真的能绑上。
 *
 * <p>原参考实现里 {@code GatewayProperties} 的字段名和 {@code application.yml} 的键是两套
 * （一边写 {@code http.readCeiling}，一边写 {@code gateway.http.read-ceiling-ms}），
 * 结果是配置项静默失效、改环境等于改代码。这里用三条互锁断言堵死：
 * <ol>
 *   <li>类里每个叶子属性都必须在样例 YAML 里出现（漏一个 = 文档没有的隐藏开关）；</li>
 *   <li>样例 YAML 里每个键都必须能被类接住（多一个 = 写了不生效的假配置）；</li>
 *   <li>绑定后的值必须逐项不同于 Java 默认值（否则等于 binder 没干活，读到的是 getter 默认）。</li>
 * </ol>
 *
 * <p>三条都带采集下限：叶子数与键数不够时先报「采集范围异常」，避免反射漏遍导致假绿。
 *
 * @author bory
 */
@DisplayName("外呼网关配置绑定：bory.outbound.* 单一口径（P-07）")
class OutboundPropertiesBindingTest
{
    private static final String PREFIX = "bory.outbound";

    /** 样例 YAML 摊平后的键（含 list 下标），值已去掉 OriginTrackedValue 包装 */
    private static Map<String, Object> yamlProperties;

    /** 原始属性源：绑定时必须用它，摊平成普通 Map 会把 origin 信息丢掉、boolean 都转不出来 */
    private static List<PropertySource<?>> yamlSources;

    @BeforeAll
    static void loadYaml() throws Exception
    {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("bory-outbound-docs", new ClassPathResource("outbound/bory-outbound-docs.yml"));
        assertEquals(1, sources.size(), "样例 YAML 应当只摊出一个属性源");
        yamlSources = List.copyOf(sources);
        Map<String, Object> flat = new java.util.LinkedHashMap<>();
        for (PropertySource<?> source : sources)
        {
            collect(source, flat);
        }
        yamlProperties = flat;
        assertTrue(flat.size() >= 39, "YAML 采集范围异常，键数=" + flat.size());
    }

    @SuppressWarnings("unchecked")
    private static void collect(PropertySource<?> source, Map<String, Object> out)
    {
        if (source instanceof CompositePropertySource composite)
        {
            composite.getPropertySources().forEach(s -> collect(s, out));
            return;
        }
        Object value = source.getSource();
        if (value instanceof Map<?, ?> map)
        {
            ((Map<String, Object>) map).forEach((k, v) ->
            {
                if (v != null)
                {
                    out.put(k, v instanceof org.springframework.boot.origin.OriginTrackedValue tracked
                            ? tracked.getValue() : v);
                }
            });
            return;
        }
        throw new IllegalStateException("不认识的属性源形态: " + source.getClass());
    }

    // ==========================================================================

    @Test
    @DisplayName("前缀唯一：@ConfigurationProperties 只认 bory.outbound")
    void prefixIsSingleSourceOfTruth()
    {
        ConfigurationProperties ann = OutboundProperties.class.getAnnotation(ConfigurationProperties.class);
        assertNotNull(ann, "OutboundProperties 必须自己声明 @ConfigurationProperties");
        assertEquals(PREFIX, ann.value().isEmpty() ? ann.prefix() : ann.value());

        // 类上有 @Component（与 bory.dataproc.jdbc 同款口径），不需要额外的 @EnableConfigurationProperties
        boolean component = java.util.Arrays.stream(OutboundProperties.class.getAnnotations())
                .map(Annotation::annotationType)
                .anyMatch(t -> t.getName().equals("org.springframework.stereotype.Component"));
        assertTrue(component, "缺 @Component 的话现网装配不上，只能靠扫描白名单");
    }

    @Test
    @DisplayName("样例 YAML 每个键都绑上了，且没有一项读回 Java 默认值")
    void yamlKeysBindAndBeatDefaults()
    {
        org.springframework.core.env.StandardEnvironment env = new org.springframework.core.env.StandardEnvironment();
        addYaml(env);
        env.setConversionService(new ApplicationConversionService());

        // 真实 Binder 走一遍（与 @ConfigurationProperties 同一条转换链），
        // 孤儿键由 noOrphanKeysInEitherDirection 的双向集合比对兜住
        OutboundProperties bound = Binder.get(env)
                .bind(PREFIX, Bindable.of(OutboundProperties.class))
                .orElseThrow(() -> new IllegalStateException(PREFIX + " 一个键都没绑上"));

        OutboundProperties defaults = new OutboundProperties();
        Set<String> leaves = leaves(OutboundProperties.class, PREFIX, new LinkedHashSet<>());
        assertTrue(leaves.size() >= 39, "属性采集范围异常，叶子数=" + leaves.size());

        Set<String> sameAsDefault = new TreeSet<>();
        int compared = 0;
        for (String path : leaves)
        {
            Object a = read(bound, path.substring(PREFIX.length() + 1));
            Object b = read(defaults, path.substring(PREFIX.length() + 1));
            compared++;
            if (String.valueOf(a).equals(String.valueOf(b)))
            {
                sameAsDefault.add(path + " -> " + a);
            }
        }
        assertEquals(leaves.size(), compared, "逐叶比对数量对不上，反射漏遍");
        assertTrue(sameAsDefault.isEmpty(),
                "这些键绑定后仍等于 Java 默认值，说明 YAML 没生效: " + sameAsDefault);
    }

    @Test
    @DisplayName("解析后的值逐项可读（Duration/DataSize/List/Map 都不掉链）")
    void resolvedValuesAreSemanticallyCorrect()
    {
        OutboundProperties p = bindViaSpringContext();

        assertFalse(p.isEnabled(), "enabled=false 应当真的关掉网关");
        assertEquals(Duration.ofSeconds(7), p.getHttp().getConnectTimeout());
        assertEquals(Duration.ofSeconds(25), p.getHttp().getReadCeiling());
        assertEquals(3L * 1024 * 1024, p.getHttp().getMaxResponseBytes().toBytes());
        assertEquals(256L * 1024, p.getHttp().getMaxRequestBodyBytes().toBytes());
        assertEquals(List.of("https"), p.getHttp().getAllowedSchemes());
        assertEquals(List.of(443, 8443), p.getHttp().getAllowedPorts());
        assertEquals(1024, p.getHttp().getMaxUrlLength());
        assertFalse(p.getHttp().isBlockUserinfo());
        assertEquals(List.of("100.64.0.0/10", "198.18.0.0/15"), p.getHttp().getDenyCidrs());

        assertEquals(17, p.getRetry().getBatchSize());
        assertEquals(8, p.getRetry().getMaxAttempts());
        assertEquals(611, p.getRetry().getLeaseSeconds());
        assertEquals(Duration.ofMillis(1500), p.getRetry().getBaseDelay());
        assertEquals(2.5D, p.getRetry().getMultiplier());
        assertEquals(Duration.ofSeconds(90), p.getRetry().getMaxDelay());
        assertEquals(0.45D, p.getRetry().getJitterRatio());
        assertEquals(Duration.ofMinutes(4), p.getRetry().getRetryAfterCeiling());
        assertEquals(Duration.ofSeconds(3), p.getRetry().getPollInterval());
        assertEquals(Duration.ofSeconds(45), p.getRetry().getLeaseSweepInterval());

        assertEquals(137, p.getBulkhead().getGlobalPermits());
        assertEquals(9, p.getBulkhead().getPerHostPermits());
        assertEquals(77, p.getBulkhead().getHostCacheMaxSize());
        assertEquals(Duration.ofMinutes(6), p.getBulkhead().getHostCacheExpire());

        assertEquals(3, p.getQuota().getConcurrencyPerTenant());
        assertEquals(41, p.getQuota().getPendingPerTenant());
        assertEquals(Duration.ofHours(12), p.getQuota().getIdempotencyWindow());

        assertEquals(List.of("api.partner-a.example.com"), p.getPolicy().getTenantAllowlist().get("T_PARTNER_A"));
        assertEquals(List.of("*.partner-b.example.com"), p.getPolicy().getTenantAllowlist().get("T_PARTNER_B"));
        assertEquals(2, p.getPolicy().getTenantAllowlist().size(), "租户白名单 Map 只绑进了一半");
        assertEquals(List.of("GET", "POST"), p.getPolicy().getAllowedMethods());
        assertEquals(List.of("https://intranet.example.com"), p.getPolicy().getTrustedInternalOrigins());
        assertEquals(List.of("10.20.0.0/16"), p.getPolicy().getTrustedInternalCidrs());
        assertFalse(p.getPolicy().isDynamicEnabled(), "dynamic-enabled=false 没绑上：白名单会去读库而不是只读 YAML");
        assertEquals(Duration.ofSeconds(45), p.getPolicy().getRefreshInterval(), "动态层缓存时长没绑上");

        assertTrue(p.getOpenapi().isEnabled(), "openapi.enabled 没绑上：对外接入层起不来");
        assertEquals(85, p.getOpenapi().getRatePerMinute());
        assertEquals(1, p.getOpenapi().getClients().get("T_PARTNER_A").size());
        assertEquals(1, p.getOpenapi().getClients().size(), "clients Map 只该有样例里那一个租户");
        assertTrue(p.getOpenapi().getClientSeed().startsWith("T_PARTNER_B="),
                "client-seed 没原样绑定（env 注入的那条路径就断了）");

        assertEquals(7, p.getRetention().getRetainDays());
        assertEquals(500, p.getRetention().getBatchSize());
        assertEquals(5, p.getRetention().getMaxBatches());
        assertFalse(p.getRetention().isArchiveEnabled());
        assertEquals(25L, p.getRetention().getBatchSleepMillis());

        assertEquals(Duration.ofMinutes(3), p.getAlert().getWindow());
        assertEquals(6, p.getAlert().getMaxPerMinute());
        assertEquals(2, p.getAlert().getInFlightCap());
    }

    @Test
    @DisplayName("双向无孤儿键：类有的键 YAML 必须有，YAML 有的键类必须接得住")
    void noOrphanKeysInEitherDirection()
    {
        Set<String> leaves = leaves(OutboundProperties.class, PREFIX, new LinkedHashSet<>());
        Set<String> documented = new LinkedHashSet<>();
        for (String key : yamlProperties.keySet())
        {
            assertTrue(key.startsWith(PREFIX + "."), "样例 YAML 里混进了别的口径: " + key);
            documented.add(key.replaceAll("\\[\\d+]", ""));
        }

        // Map / List 型叶子在 YAML 里会摊成 tenant-allowlist.T_X[0] 这种子键，
        // 因此「覆盖」按前缀算，而不是要求字符串相等
        Set<String> missingInDocs = new TreeSet<>();
        for (String leaf : leaves)
        {
            if (documented.stream().noneMatch(d -> d.equals(leaf) || d.startsWith(leaf + ".")))
            {
                missingInDocs.add(leaf);
            }
        }
        assertTrue(missingInDocs.isEmpty(), "类里有、文档没有的键（隐藏开关）: " + missingInDocs);

        Set<String> notInClass = new TreeSet<>();
        for (String key : documented)
        {
            if (leaves.stream().noneMatch(l -> key.equals(l) || key.startsWith(l + ".")))
            {
                notInClass.add(key);
            }
        }
        assertTrue(notInClass.isEmpty(), "文档里有、类接不住的键（写了不生效）: " + notInClass);

        assertTrue(leaves.size() >= 39 && documented.size() >= 39,
                "采集范围异常: leaves=" + leaves.size() + " yaml=" + documented.size());
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================

    /** 走一次真的容器装配：@EnableConfigurationProperties 那条路径，而不是手工 new */
    private OutboundProperties bindViaSpringContext()
    {
        org.springframework.context.annotation.AnnotationConfigApplicationContext ctx =
                new org.springframework.context.annotation.AnnotationConfigApplicationContext();
        ctx.getBeanFactory().setConversionService(new ApplicationConversionService());
        Environment environment = ctx.getEnvironment();
        if (environment instanceof org.springframework.core.env.ConfigurableEnvironment ce)
        {
            addYaml(ce);
            ce.setConversionService(new ApplicationConversionService());
        }
        ctx.register(BindingConfiguration.class);
        ctx.refresh();
        try
        {
            return ctx.getBean(OutboundProperties.class);
        }
        finally
        {
            ctx.close();
        }
    }

    private static void addYaml(org.springframework.core.env.ConfigurableEnvironment env)
    {
        // 倒序 addFirst，保证 YAML 内部键的相对顺序与原文件一致
        for (int i = yamlSources.size() - 1; i >= 0; i--)
        {
            env.getPropertySources().addFirst(yamlSources.get(i));
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(OutboundProperties.class)
    static class BindingConfiguration
    {
    }

    /** 反射收集叶子属性路径（kebab-case），嵌套组类继续下钻 */
    private static Set<String> leaves(Class<?> type, String path, Set<String> out)
    {
        for (Field f : type.getDeclaredFields())
        {
            if (f.isSynthetic() || Modifier.isStatic(f.getModifiers()))
            {
                continue;
            }
            String child = path + "." + kebab(f.getName());
            if (f.getType().getName().startsWith("com.bory."))
            {
                leaves(f.getType(), child, out);
            }
            else
            {
                out.add(child);
            }
        }
        return out;
    }

    private static String kebab(String name)
    {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++)
        {
            char c = name.charAt(i);
            if (Character.isUpperCase(c) && i > 0)
            {
                sb.append('-');
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    private static Object read(Object root, String dotted)
    {
        Object cur = root;
        for (String seg : dotted.split("\\."))
        {
            assertNotNull(cur, "路径中断: " + dotted);
            try
            {
                Field f = findField(cur.getClass(), camel(seg));
                f.setAccessible(true);
                cur = f.get(cur);
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException("读不到属性 " + dotted, e);
            }
        }
        return cur;
    }

    /** 属性路径是运维口径（kebab-case），反射要还原成字段名 */
    private static String camel(String kebab)
    {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (int i = 0; i < kebab.length(); i++)
        {
            char c = kebab.charAt(i);
            if (c == '-')
            {
                up = true;
                continue;
            }
            sb.append(up ? Character.toUpperCase(c) : c);
            up = false;
        }
        return sb.toString();
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException
    {
        for (Field f : type.getDeclaredFields())
        {
            if (f.getName().equals(name))
            {
                return f;
            }
        }
        throw new NoSuchFieldException(type + "#" + name);
    }

    /** 防止有人把默认值改成和样例 YAML 一样，让「不同于默认值」这条断言失去意义 */
    @Test
    @DisplayName("样例值与默认值确实不同源（防自我证明）")
    void sampleValuesAreNotDefaults()
    {
        OutboundProperties d = new OutboundProperties();
        assertFalse(yamlProperties.containsKey(PREFIX + ".http.read-ceiling")
                && String.valueOf(d.getHttp().getReadCeiling()).equals(
                        String.valueOf(yamlProperties.get(PREFIX + ".http.read-ceiling"))));
        assertFalse(yamlProperties.containsKey(PREFIX + ".retry.lease-seconds")
                && String.valueOf(d.getRetry().getLeaseSeconds()).equals(
                        String.valueOf(yamlProperties.get(PREFIX + ".retry.lease-seconds"))));
        assertFalse(String.valueOf(d.getBulkhead().getGlobalPermits())
                .equals(String.valueOf(yamlProperties.get(PREFIX + ".bulkhead.global-permits"))));
        // 兜底：样例必须真的覆盖到默认前缀之外的段
        assertTrue(yamlProperties.keySet().stream().anyMatch(k -> k.startsWith(PREFIX + ".alert.")));
    }
}
