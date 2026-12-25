package com.bory.web.controller.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.Ordered;
import org.springframework.core.env.PropertySource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Anonymous;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;

/**
 * 双轨契约的结构锁：机器接入层 {@code /api/v1/outbound/**} 与运维控制台 {@code /outbound/task/**}。
 *
 * <p>两条链路各自的不变量都是被别人的顺手改动打破的，所以这里锁形态而不是行为：
 * <ul>
 *   <li>机器端点若被加上 {@code @PreAuthorize}，对端拿不到 JWT 就全线 403 —— 这类改动在评审里
 *       看起来完全像「补安全」；</li>
 *   <li>运维端点若被加上 {@code @Anonymous}，等于把台账导出与白名单写接口挂到公网；</li>
 *   <li>请求体里一旦出现 {@code tenantId} 字段，「租户只来自认证结果」这条硬约束就只剩文档在守。</li>
 * </ul>
 * 过滤器注册路径同理：漂到 {@code /*} 之后，后台接口也会要求带 {@code X-Api-Key}。
 *
 * @author bory
 */
@DisplayName("外呼网关：对外/运维双轨契约结构")
class OutboundOpenApiControllerContractTest
{
    /** 交付契约锁定的机器端点（api/docs/openapi.yaml 的 paths），形态为「动词 路径」 */
    private static final Set<String> MACHINE_ENDPOINTS = Set.of(
            "POST /execute", "POST /tasks", "GET /tasks/{executionId}");

    /** 现役运维端点（前端已在调用，改名即断） */
    private static final Set<String> OPS_ENDPOINTS = Set.of(
            "GET /list", "POST /submit", "POST /{taskId}/execute", "POST /{taskId}/replay",
            "POST /{taskId}/cancel", "POST /export", "POST /allowlist", "GET /allowlist/list",
            "POST /allowlist/refresh");

    /** 收集带 HTTP 动词注解的 handler，元素形态为「动词 路径」 */
    private static Set<String> handlerMappings(Class<?> type, String prefix)
    {
        Set<String> out = new LinkedHashSet<>();
        for (Method m : type.getDeclaredMethods())
        {
            String verb = null;
            String[] paths = new String[0];
            for (Object[] pair : List.of(new Object[] { "POST", PostMapping.class },
                    new Object[] { "GET", GetMapping.class }, new Object[] { "PUT", PutMapping.class },
                    new Object[] { "DELETE", DeleteMapping.class }, new Object[] { "PATCH", PatchMapping.class }))
            {
                Annotation merged = AnnotatedElementUtils.findMergedAnnotation(m,
                        (Class<? extends Annotation>) pair[1]);
                if (merged != null)
                {
                    verb = (String) pair[0];
                    paths = pathsOf(merged);
                    break;
                }
            }
            if (verb == null)
            {
                continue;
            }
            for (String path : paths)
            {
                assertTrue(out.add(verb + " " + path), m.getName() + " 与既有 handler 完全重复: " + verb + " " + path);
            }
        }
        RequestMapping root = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
        assertNotNull(root, type.getSimpleName() + " 缺少 @RequestMapping 前缀");
        assertEquals(1, root.path().length);
        assertEquals(prefix, root.path()[0], "路由前缀漂移会同时打断对端 SDK 与前端");
        return out;
    }

    /** 各 *Mapping 注解的 path/value 是别名，只能按合并后的形态取值 */
    private static String[] pathsOf(Annotation mapping)
    {
        try
        {
            Object value = mapping.annotationType().getMethod("path").invoke(mapping);
            String[] path = (String[]) value;
            if (path.length > 0)
            {
                return path;
            }
            return (String[]) mapping.annotationType().getMethod("value").invoke(mapping);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("机器端点恰为 execute/tasks/tasks{id}，动词与契约一致")
    void machineEndpointsMatchDeliveredContract()
    {
        assertTrue(OutboundOpenApiController.class.isAnnotationPresent(RestController.class));
        Set<String> mapped = handlerMappings(OutboundOpenApiController.class, "/api/v1/outbound");
        assertEquals(MACHINE_ENDPOINTS, mapped,
                "对外路径或动词增删即契约变更，必须同步改 openapi.yaml");
        assertEquals("/api/v1/outbound", OutboundOpenApiWebConfiguration.OPEN_API_PREFIX);
    }

    @Test
    @DisplayName("运维端点齐件且与机器前缀互不相交")
    void twoTracksDoNotOverlap()
    {
        Set<String> ops = handlerMappings(ApiOutboundTaskController.class, "/mapper/outbound/task");
        assertTrue(ops.containsAll(OPS_ENDPOINTS),
                "运维端点缺件会直接打断前端现役调用: " + ops);
        for (String entry : ops)
        {
            assertFalse(entry.contains(" /api/v1"), "运维端点不应挂进机器前缀: " + entry);
        }
        Set<String> machine = handlerMappings(OutboundOpenApiController.class, "/api/v1/outbound");
        for (String entry : machine)
        {
            assertFalse(ops.contains(entry), "两套端点不能靠同动词同路径互相「顺手复用」: " + entry);
        }
    }

    @Test
    @DisplayName("机器控制器匿名放行、无 RBAC、无逐次操作日志；运维控制器相反")
    void authTracksStayIsolated()
    {
        assertTrue(OutboundOpenApiController.class.isAnnotationPresent(Anonymous.class),
                "@Anonymous 缺失会让 SecurityConfig 拦掉所有机器调用（对端拿不到 JWT）");
        assertFalse(ApiOutboundTaskController.class.isAnnotationPresent(Anonymous.class),
                "运维控制器一旦匿名，台账导出与白名单写接口就裸露在公网");

        for (Method m : OutboundOpenApiController.class.getDeclaredMethods())
        {
            for (Annotation a : m.getAnnotations())
            {
                Class<? extends Annotation> type = a.annotationType();
                assertFalse("PreAuthorize".equals(type.getSimpleName()),
                        "机器端点 " + m.getName() + " 挂了 RBAC 注解，对端 SDK 必然 403");
                assertFalse(type.equals(Log.class),
                        "机器调用量级下 @Log 会把 sys_oper_log 变成噪音源");
                assertFalse(type.equals(RepeatSubmit.class),
                        "机器端点的重复保护是 Idempotency-Key，不是基于会话的 @RepeatSubmit");
            }
        }
        // 运维侧反向锁：写接口必须带 RBAC（逐条细则由 ApiOutboundTaskControllerContractTest 覆盖）
        long guarded = 0;
        for (Method m : ApiOutboundTaskController.class.getDeclaredMethods())
        {
            if (!m.isAnnotationPresent(PostMapping.class))
            {
                continue;
            }
            for (Annotation a : m.getAnnotations())
            {
                if ("PreAuthorize".equals(a.annotationType().getSimpleName()))
                {
                    guarded++;
                }
            }
        }
        assertTrue(guarded >= 5, "运维写接口的 RBAC 注解数量异常: " + guarded);
    }

    @Test
    @DisplayName("请求体 DTO 不暴露 tenantId —— 租户只能来自认证结果")
    void bodyCarriesNoTenantField()
    {
        List<String> fields = new ArrayList<>();
        for (Field f : OutboundOpenApiController.CallRequest.class.getDeclaredFields())
        {
            if (!f.isSynthetic())
            {
                fields.add(f.getName());
            }
        }
        assertFalse(fields.contains("tenantId"),
                "体内 tenantId 一旦被读取，任意合法 key 都能借用别的租户白名单");
        assertTrue(fields.containsAll(List.of("url", "method", "headers", "queryParams", "body",
                "timeout", "credentialId", "authType", "bizType", "bizTraceId", "maxAttempts")),
                "契约字段缺件: " + fields);
        // idempotencyKey 允许存在（对端可能整对象回显），但不参与赋值：见 toSubmission 只取入参
        assertTrue(fields.contains("idempotencyKey"));
    }

    @Test
    @DisplayName("认证过滤器只挂机器前缀，且排在 traceId 过滤器之后")
    void filterStaysScopedToMachinePrefix()
    {
        OutboundProperties props = new OutboundProperties();
        props.getOpenapi().setEnabled(true);
        var registration = new OutboundOpenApiWebConfiguration()
                .outboundOpenApiAuthFilterRegistration(new OutboundOpenApiGuard(props), new CanonicalJson());
        assertEquals(Set.of("/api/v1/outbound/*"), Set.copyOf(registration.getUrlPatterns()),
                "过滤器漂到 /* 会让后台接口也要求 X-Api-Key");
        assertEquals(Ordered.HIGHEST_PRECEDENCE + 100, registration.getOrder(),
                "必须晚于 traceId 过滤器，否则 problem+json 里没有 traceId");
        assertEquals(OutboundOpenApiAuthFilter.class, registration.getFilter().getClass());
        assertEquals("bory.outbound.openapi.tenant", OutboundOpenApiAuthFilter.TENANT_ATTRIBUTE);
    }

    @Test
    @DisplayName("机器前缀被排除在 XSS 清洗之外（透传体不得被静默改写）")
    void machinePrefixBypassesXssFilter() throws IOException
    {
        Map<String, String> base = load("application.yml");
        String excludes = base.get("xss.excludes");
        assertNotNull(excludes, "application.yml 缺少 xss.excludes");
        assertTrue(List.of(excludes.split(",")).contains("/api/v1/outbound/**"),
                "XSS 清洗会改掉对端应当收到的原文: " + excludes);
    }

    @Test
    @DisplayName("接入层默认关闭，限流与白名单键在启动期即可解析")
    void openapiChannelDefaultsOffAndPolicyStructureParses() throws IOException
    {
        Map<String, String> base = load("application.yml");
        assertEquals("${BORY_OUTBOUND_OPENAPI_ENABLED:false}", base.get("bory.outbound.openapi.enabled"),
                "默认开启等于在没有登记任何 key 时就放出一条出网通道");
        assertEquals("${BORY_OUTBOUND_OPENAPI_RATE:120}", base.get("bory.outbound.openapi.rate-per-minute"),
                "限流阈值必须可不发版调整");
        assertEquals("${BORY_OUTBOUND_OPENAPI_CLIENT_SEED:}", base.get("bory.outbound.openapi.client-seed"));
        assertEquals("${BORY_OUTBOUND_DYNAMIC_ENABLED:true}", base.get("bory.outbound.policy.dynamic-enabled"),
                "关掉动态层就等于回到「改白名单要发版」");
        assertEquals("${BORY_OUTBOUND_REFRESH_INTERVAL:30s}", base.get("bory.outbound.policy.refresh-interval"));
        assertEquals("GET,POST,PUT,PATCH,DELETE", base.get("bory.outbound.policy.allowed-methods"));
    }

    /** 与 ProfileConfigContractTest 同一读法：把 yaml 摊平成 property -> 字符串值 */
    private static Map<String, String> load(String fileName) throws IOException
    {
        Path path = locate(fileName);
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load(fileName, new FileSystemResource(path.toFile()));
        Map<String, String> values = new HashMap<>();
        for (PropertySource<?> source : sources)
        {
            if (source instanceof EnumerablePropertySource<?> enumerable)
            {
                for (String name : enumerable.getPropertyNames())
                {
                    Object value = enumerable.getProperty(name);
                    if (value != null)
                    {
                        values.put(name, String.valueOf(value));
                    }
                }
            }
        }
        return values;
    }

    private static Path locate(String relativeToModuleResources)
    {
        for (Path candidate : List.of(
                Path.of("src/main/resources", relativeToModuleResources),
                Path.of("bory-admin", "src/main/resources", relativeToModuleResources),
                Path.of("..", "src/main/resources", relativeToModuleResources)))
        {
            if (Files.isRegularFile(candidate))
            {
                return candidate;
            }
        }
        return fail("未找到配置文件：" + relativeToModuleResources);
    }
}
