package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import com.bory.wecom.config.WecomProperties;

/**
 * 企业微信配置漂移的收口证明：{@code bory.wecom.*} 是唯一命名集，且 YAML 真的能绑上。
 *
 * <p>与 {@code OutboundPropertiesBindingTest} 同款三互锁断言：类里每个叶子必须在样例
 * YAML 出现、样例里每个键必须被类接住、绑定后逐项不同于 Java 默认值。企业微信配置
 * 自成一个子域且已迁至 {@code com.bory.wecom}，外呼网关那份契约不会覆盖到它。
 *
 * <p>样例取值全部偏离默认值，因此这是绑定证明而非部署建议；生产口径见
 * {@code src/main/resources/mapper/wecom/wecom-example.yml}。
 *
 * @author bory
 */
@DisplayName("企业微信配置绑定：bory.wecom.* 单一口径")
class WecomPropertiesBindingTest
{
    private static final String PREFIX = "bory.wecom";

    /** 样例 YAML 摊平后的键（含 list 下标），值已去掉 OriginTrackedValue 包装 */
    private static Map<String, Object> yamlProperties;

    /** 原始属性源：绑定时必须用它，摊平成普通 Map 会把 origin 信息丢掉、boolean 都转不出来 */
    private static List<PropertySource<?>> yamlSources;

    @BeforeAll
    static void loadYaml() throws Exception
    {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("wecom-binding-docs", new ClassPathResource("wecom/wecom-binding-docs.yml"));
        assertEquals(1, sources.size(), "样例 YAML 应当只摊出一个属性源");
        yamlSources = List.copyOf(sources);
        Map<String, Object> flat = new java.util.LinkedHashMap<>();
        for (PropertySource<?> source : sources)
        {
            collect(source, flat);
        }
        yamlProperties = flat;
        assertTrue(flat.size() >= 20, "YAML 采集范围异常，键数=" + flat.size());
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
    @DisplayName("前缀唯一：@ConfigurationProperties 只认 bory.wecom")
    void prefixIsSingleSourceOfTruth()
    {
        ConfigurationProperties ann = WecomProperties.class.getAnnotation(ConfigurationProperties.class);
        assertNotNull(ann, "WecomProperties 必须自己声明 @ConfigurationProperties");
        assertEquals(PREFIX, ann.value().isEmpty() ? ann.prefix() : ann.value());

        boolean component = java.util.Arrays.stream(WecomProperties.class.getAnnotations())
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

        WecomProperties bound = Binder.get(env)
                .bind(PREFIX, Bindable.of(WecomProperties.class))
                .orElseThrow(() -> new IllegalStateException(PREFIX + " 一个键都没绑上"));

        WecomProperties defaults = new WecomProperties();
        Set<String> leaves = leaves(WecomProperties.class, PREFIX, new LinkedHashSet<>());
        assertTrue(leaves.size() >= 20, "属性采集范围异常，叶子数=" + leaves.size());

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
    @DisplayName("解析后的值逐项可读（Duration/List/boolean 都不掉链）")
    void resolvedValuesAreSemanticallyCorrect()
    {
        WecomProperties p = bindViaSpringContext();

        assertTrue(p.isEnabled());
        assertEquals("http://127.0.0.1:18080", p.getBaseUrl());
        assertEquals("wwTESTCORP0000001", p.getCorpId());
        assertEquals(1000002, p.getAgentId());
        assertEquals("WECOM_CORP_SECRET_TEST", p.getCredentialKey());
        assertEquals("T_WECOM_TEST", p.getTenantId());
        assertEquals(240, p.getRefreshMarginSeconds());
        assertEquals(Duration.ofSeconds(8), p.getTimeout());
        assertEquals("zhangsan|lisi", p.getAlertUserId());

        var cb = p.getCallback();
        assertTrue(cb.isEnabled());
        assertEquals("/wecom/callback-test", cb.getPath());
        assertEquals("WECOM_CALLBACK_TOKEN_TEST", cb.getTokenCredentialKey());
        assertEquals("WECOM_CALLBACK_AES_KEY_TEST", cb.getEncodingAesKeyCredentialKey());
        assertEquals("wx5823bf96d3bd56c7", cb.getReceiveId());
        assertEquals("", cb.getDefaultReply());
        assertEquals(240L, cb.getTimestampToleranceSeconds());
        assertEquals(3600, cb.getReplayWindowSeconds());
        assertEquals(5000, cb.getMaxReplayEntries());
        assertEquals(32768, cb.getMaxBodyBytes());
        assertEquals(List.of("10.20.0.0/16"), cb.getIpAllowlist());

        var js = p.getJssdk();
        assertTrue(js.isEnabled());
        assertEquals(240, js.getTicketRefreshMarginSeconds());
        assertEquals(List.of("https://wecom.example.com/app", "https://wecom.example.com/scan"),
                js.getAllowedUrlPrefixes());

        var scan = p.getScan();
        assertTrue(scan.isEnabled());
        assertEquals(4096, scan.getMaxResultBytes());
        assertEquals(5000, scan.getDedupMaxEntries());
        assertEquals(1800L, scan.getDedupWindowSeconds());
    }

    @Test
    @DisplayName("双向无孤儿键：类有的键 YAML 必须有，YAML 有的键类必须接得住")
    void noOrphanKeysInEitherDirection()
    {
        Set<String> leaves = leaves(WecomProperties.class, PREFIX, new LinkedHashSet<>());
        Set<String> documented = new LinkedHashSet<>();
        for (String key : yamlProperties.keySet())
        {
            assertTrue(key.startsWith(PREFIX + "."), "样例 YAML 里混进了别的口径: " + key);
            documented.add(key.replaceAll("\\[\\d+]", ""));
        }

        // List 型叶子在 YAML 里会摊成 ip-allowlist[0] 这种子键，因此「覆盖」按前缀算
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

        assertTrue(leaves.size() >= 20 && documented.size() >= 20,
                "采集范围异常: leaves=" + leaves.size() + " yaml=" + documented.size());
    }

    /** 防止有人把默认值改成和样例 YAML 一样，让「不同于默认值」这条断言失去意义 */
    @Test
    @DisplayName("样例值与默认值确实不同源（防自我证明）")
    void sampleValuesAreNotDefaults()
    {
        WecomProperties d = new WecomProperties();
        assertFalse(String.valueOf(d.getTimeout())
                .equals(String.valueOf(yamlProperties.get(PREFIX + ".timeout"))));
        assertFalse(String.valueOf(d.getCallback().getMaxBodyBytes())
                .equals(String.valueOf(yamlProperties.get(PREFIX + ".callback.max-body-bytes"))));
        assertTrue(yamlProperties.keySet().stream().anyMatch(k -> k.startsWith(PREFIX + ".callback.")));
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================

    /** 走一次真的容器装配：@EnableConfigurationProperties 那条路径，而不是手工 new */
    private WecomProperties bindViaSpringContext()
    {
        org.springframework.context.annotation.AnnotationConfigApplicationContext ctx =
                new org.springframework.context.annotation.AnnotationConfigApplicationContext();
        ctx.getBeanFactory().setConversionService(new ApplicationConversionService());
        Environment environment = ctx.getEnvironment();
        if (environment instanceof ConfigurableEnvironment ce)
        {
            addYaml(ce);
            ce.setConversionService(new ApplicationConversionService());
        }
        ctx.register(BindingConfiguration.class);
        ctx.refresh();
        try
        {
            return ctx.getBean(WecomProperties.class);
        }
        finally
        {
            ctx.close();
        }
    }

    private static void addYaml(ConfigurableEnvironment env)
    {
        // 倒序 addFirst，保证 YAML 内部键的相对顺序与原文件一致
        for (int i = yamlSources.size() - 1; i >= 0; i--)
        {
            env.getPropertySources().addFirst(yamlSources.get(i));
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(WecomProperties.class)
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
}
