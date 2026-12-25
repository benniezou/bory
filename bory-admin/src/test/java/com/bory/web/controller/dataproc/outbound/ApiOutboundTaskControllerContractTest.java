package com.bory.web.controller.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletResponse;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.domain.OutboundRequest;
import com.bory.dataproc.outbound.service.OutboundSubmission;

/**
 * 外呼网关运维端点契约（写操作必须有权限 + 幂等 + 审计三件套）。
 *
 * <p>为什么值得单独锁一个用例：{@code submit} / {@code execute} 能让服务器主动向外发请求，
 * 是网关上唯一的 SSRF 入口，漏挂 {@code @PreAuthorize} 就等于把内网探测开放给任意登录用户；
 * 漏挂 {@code @RepeatSubmit} 则双击一次 = 对端收到两条同样的报文。
 *
 * <p>分页也在这里锁：本仓 {@code BaseController.startPage()} 返回 {@code Page} 而不是写
 * ThreadLocal，所以「查列表」必须把它显式喂给查询方法，否则分页静默失效（返回全量）。
 *
 * @author bory
 */
@DisplayName("外呼运维端点契约：权限 / 幂等 / 审计 / 分页")
class ApiOutboundTaskControllerContractTest
{
    private static final String PERMS_PREFIX = "system:outbound:";

    /** 写端点：动作 -> 方法名，权限串必须由动作推出 */
    private static final Object[][] WRITE_ENDPOINTS = {
            { "submit", "submit", BusinessType.INSERT },
            { "execute", "executeNow", BusinessType.OTHER },
            { "replay", "replay", BusinessType.UPDATE },
            { "cancel", "cancel", BusinessType.UPDATE } };

    /** 读端点：只要求读权限，且不得挂幂等/审计（挂了每次刷新都写一条操作日志） */
    private static final String[] READ_ENDPOINTS = { "list", "getInfo", "attempts", "stats",
            "allowlistList", "allowlistTenants", "allowlistInfo" };

    /**
     * 白名单与导出的写端点：方法名 -> HTTP 动词注解、审计类型、是否必须幂等、权限位后缀。
     *
     * <p>权限串按行显式声明而不是从方法名派生：白名单四个动作刻意共用
     * {@code system:outbound:allowlist} 一个授权位（它是「谁能改出网范围」这一个决定），
     * 拆成 add/edit/remove 只会让 sys_menu 里长出一堆必须同时勾选才生效的碎权限；
     * 导出另立一位，因为台账里有对端域名与报文摘要，属于另一类数据出口。
     *
     * <p>第四列「是否必须挂 {@code @RepeatSubmit}」：refresh 与导出天然可重复（多清一次缓存、
     * 多下一次表），增删改连点则会造出重复登记或错改。
     */
    private static final Object[][] GUARDED_WRITE_ENDPOINTS = {
            { "allowlistAdd", PostMapping.class, BusinessType.INSERT, Boolean.TRUE, "allowlist" },
            { "allowlistUpdate", PutMapping.class, BusinessType.UPDATE, Boolean.TRUE, "allowlist" },
            { "allowlistRemove", DeleteMapping.class, BusinessType.DELETE, Boolean.TRUE, "allowlist" },
            { "allowlistRefresh", PostMapping.class, BusinessType.CLEAN, Boolean.FALSE, "allowlist" },
            { "export", PostMapping.class, BusinessType.EXPORT, Boolean.FALSE, "export" },
            { "allowlistExport", PostMapping.class, BusinessType.EXPORT, Boolean.FALSE, "export" } };

    @Test
    @DisplayName("写端点：路径 + 权限 + 幂等 + 审计四件齐备")
    void writeEndpointsAreFullyGuarded() throws Exception
    {
        assertTrue(WRITE_ENDPOINTS.length >= 4, "写端点采集范围异常");
        Set<String> paths = new LinkedHashSet<>();
        for (Object[] row : WRITE_ENDPOINTS)
        {
            String action = (String) row[0];
            Method m = controllerMethod((String) row[1]);
            assertNotNull(m.getAnnotation(PostMapping.class), action + " 必须是 POST");
            paths.add("/mapper/outbound/task/" + mappingOf(m));

            PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
            assertNotNull(pa, action + " 裸奔：没有 @PreAuthorize");
            assertEquals("@ss.hasPermi('" + PERMS_PREFIX + action + "')", pa.value(),
                    action + " 权限串漂移，前端按钮会整片失效");

            assertNotNull(m.getAnnotation(RepeatSubmit.class), action + " 缺 @RepeatSubmit，双击就是双发");

            Log log = m.getAnnotation(Log.class);
            assertNotNull(log, action + " 缺 @Log，运维改状态没有审计");
            assertEquals("外呼网关", log.title());
            assertEquals((BusinessType) row[2], log.businessType(), action + " 的审计类型不对");
        }
        assertEquals(4, paths.size(), "端点路径重复，说明路由挂错了");
    }

    @Test
    @DisplayName("读端点：有权限、无幂等、无审计噪音")
    void readEndpointsAreQueriedNotLogged() throws Exception
    {
        assertTrue(READ_ENDPOINTS.length >= 4, "读端点采集范围异常");
        for (String name : READ_ENDPOINTS)
        {
            Method m = controllerMethod(name);
            assertNotNull(m.getAnnotation(GetMapping.class), name + " 应为 GET");
            PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
            assertNotNull(pa, name + " 裸奔：没有 @PreAuthorize");
            assertTrue(pa.value().startsWith("@ss.hasPermi('" + PERMS_PREFIX),
                    name + " 权限串不在约定命名空间: " + pa.value());
            assertNullish(m.getAnnotation(RepeatSubmit.class), name + " 是查询，不该挂幂等");
            assertNullish(m.getAnnotation(Log.class), name + " 是查询，挂 @Log 会把操作表写满");
        }
    }

    @Test
    @DisplayName("分页读端点显式接住 startPage()，导出走行数上限")
    void pagedReadsAndExportsUseBaseController() throws Exception
    {
        Method list = controllerMethod("list");
        assertEquals(TableDataInfo.class, list.getReturnType(),
                "列表必须返回 TableDataInfo，前端表格按 rows/total 取数");
        String source = controllerSource();
        assertTrue(source.length() > 8000, "控制器源码采集异常，长度=" + source.length());

        Set<String> paged = new LinkedHashSet<>();
        Set<String> exports = new LinkedHashSet<>();
        for (Method m : ApiOutboundTaskController.class.getDeclaredMethods())
        {
            if (TableDataInfo.class.equals(m.getReturnType()))
            {
                paged.add(m.getName());
            }
            else if (void.class.equals(m.getReturnType()) && takesResponse(m))
            {
                exports.add(m.getName());
            }
        }
        assertTrue(paged.size() >= 2 && exports.size() >= 2,
                "端点采集范围异常: paged=" + paged + " export=" + exports);

        for (String name : paged)
        {
            String body = bodyOf(source, name);
            // 本仓 BaseController.startPage() 返回 Page 而不是写 ThreadLocal，
            // 不显式喂给查询方法就是全量返回，分页形同虚设
            assertTrue(body.contains("startPage()"), name + " 没接住 startPage() 的返回值");
            assertEquals(1, count(body, "startPage()"), name + " 的 startPage() 出现多次，分页语义可能重复");
            assertFalse(body.contains("PageHelper"), name + " 绕过了 BaseController 直接用 PageHelper");
        }
        for (String name : exports)
        {
            String body = bodyOf(source, name);
            assertTrue(body.contains("startExport()"), name + " 没走导出行数上限，大表会把整表拉进 JVM");
            assertTrue(body.contains("checkExportRows("), name + " 缺超量拦截");
            assertEquals(1, count(body, "startExport()"), name + " 的 startExport() 出现多次");
        }
        assertFalse(source.contains("PageHelper.startPage"), "不许绕过 BaseController 直接用 PageHelper");
    }

    @Test
    @DisplayName("白名单与导出端点：权限 + 审计齐备，幂等按动作性质分档")
    void guardedWriteEndpointsAreCovered() throws Exception
    {
        assertTrue(GUARDED_WRITE_ENDPOINTS.length >= 6, "写端点采集范围异常");
        Set<String> perms = new LinkedHashSet<>();
        for (Object[] row : GUARDED_WRITE_ENDPOINTS)
        {
            String name = (String) row[0];
            Method m = controllerMethod(name);

            PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
            assertNotNull(pa, name + " 裸奔：没有 @PreAuthorize");
            String perm = PERMS_PREFIX + row[4];
            assertEquals("@ss.hasPermi('" + perm + "')", pa.value(), name + " 权限串漂移");
            perms.add(perm);

            Log log = m.getAnnotation(Log.class);
            assertNotNull(log, name + " 缺 @Log，改了出网范围没有留痕");
            assertEquals(name.startsWith("allowlist") ? "外呼白名单" : "外呼网关", log.title());
            assertEquals((BusinessType) row[2], log.businessType(), name + " 审计类型漂移");

            // 动词注解按声明校验：白名单编辑用 PUT、删除用 DELETE，与前端 REST 口径一致
            assertNotNull(m.getAnnotation((Class<? extends java.lang.annotation.Annotation>) row[1]),
                    name + " 的 HTTP 动词不符");
            boolean repeat = m.getAnnotation(RepeatSubmit.class) != null;
            assertEquals(row[3], repeat, name + " 的幂等档位不对（连点是否会造重复数据）");
        }
        assertEquals(Set.of(PERMS_PREFIX + "allowlist", PERMS_PREFIX + "export"), perms);
    }

    @Test
    @DisplayName("权限串收敛在 system:outbound:*，供 sys_menu 落库")
    void permsStayInOneNamespace() throws Exception
    {
        Set<String> perms = new LinkedHashSet<>();
        for (Method m : ApiOutboundTaskController.class.getDeclaredMethods())
        {
            PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
            if (pa == null)
            {
                continue;
            }
            Matcher matcher = Pattern.compile("hasPermi\\('([^']+)'\\)").matcher(pa.value());
            assertTrue(matcher.find(), "权限表达式形态异常: " + pa.value());
            perms.add(matcher.group(1));
        }
        assertTrue(perms.size() >= 7, "权限采集范围异常: " + perms);
        assertTrue(perms.stream().allMatch(p -> p.startsWith(PERMS_PREFIX)), "越界权限串: " + perms);
        assertTrue(perms.containsAll(Set.of(PERMS_PREFIX + "list", PERMS_PREFIX + "submit",
                PERMS_PREFIX + "execute", PERMS_PREFIX + "replay", PERMS_PREFIX + "cancel",
                PERMS_PREFIX + "allowlist", PERMS_PREFIX + "export")),
                "少了交付契约要求的权限位（sys_menu 种子必须逐条对齐）: " + perms);

        RequestMapping rm = ApiOutboundTaskController.class.getAnnotation(RequestMapping.class);
        assertNotNull(rm);
        assertEquals("/mapper/outbound/task", rm.value()[0]);
    }

    @Test
    @DisplayName("投递请求体：默认值与下限都补齐，空 url 直接拒")
    void submitRequestMapsToSubmission()
    {
        ApiOutboundTaskController.SubmitRequest req = new ApiOutboundTaskController.SubmitRequest();
        req.setTenantId("T_WEB");
        req.setIdempotencyKey("KEY-WEB-1");
        req.setUrl("https://partner.example.com/hook");
        req.setBody(java.util.Map.of("orderNo", "SO-9"));

        OutboundSubmission s = req.toSubmission("tester");
        assertEquals("T_WEB", s.tenantId());
        assertEquals("KEY-WEB-1", s.idempotencyKey());
        assertEquals("MANUAL", s.bizType(), "运维补发默认业务类型应是 MANUAL");
        assertEquals("tester", s.bizTraceId(), "缺链路号时用操作人兜底，轨迹才追得到人");
        OutboundRequest r = s.request();
        assertEquals("POST", r.method(), "方法默认 POST");
        assertEquals(10_000L, r.timeout().toMillis(), "缺省超时 10s");

        req.setTimeoutMs(1);
        assertEquals(200L, req.toSubmission("tester").request().timeout().toMillis(),
                "超时下限 200ms 没生效，等于给自己发一个必然失败的请求");

        req.setTimeoutMs(null);
        req.setMethod("PATCH");
        assertEquals("PATCH", req.toSubmission("tester").request().method());

        ApiOutboundTaskController.SubmitRequest blank = new ApiOutboundTaskController.SubmitRequest();
        blank.setTenantId("T_WEB");
        assertThrows(ServiceException.class, () -> blank.toSubmission("tester"), "空 url 必须拦住");

        // 非法方法要在进入服务层之前就叫，别把脏数据写进任务表
        ApiOutboundTaskController.SubmitRequest bad = new ApiOutboundTaskController.SubmitRequest();
        bad.setUrl("https://partner.example.com/hook");
        bad.setMethod("TRACE");
        assertThrows(IllegalArgumentException.class, () -> bad.toSubmission("tester"));

    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    private static Method controllerMethod(String name)
    {
        for (Method m : ApiOutboundTaskController.class.getDeclaredMethods())
        {
            if (m.getName().equals(name))
            {
                return m;
            }
        }
        throw new AssertionError("找不到端点方法: " + name);
    }

    private static boolean takesResponse(Method m)
    {
        for (Class<?> type : m.getParameterTypes())
        {
            if (HttpServletResponse.class.equals(type))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 抠出某个端点的方法体（从签名的第一个 { 到配对的 }）。
     *
     * <p>计数只在方法体里做：javadoc 里出现过 {@code startExport()} 这种字样，
     * 全文计数会把注释算进去，断言就变成了数文档。
     */
    private static String bodyOf(String source, String methodName)
    {
        Matcher m = Pattern.compile("\\b" + methodName + "\\s*\\(").matcher(source);
        while (m.find())
        {
            int head = source.lastIndexOf('\n', m.start());
            int open = source.indexOf('{', m.end());
            if (open < 0 || head < 0)
            {
                continue;
            }
            if (!source.substring(head, m.start()).contains("public "))
            {
                continue;
            }
            int depth = 0;
            for (int i = open; i < source.length(); i++)
            {
                char c = source.charAt(i);
                if (c == '{')
                {
                    depth++;
                }
                else if (c == '}' && --depth == 0)
                {
                    return source.substring(open, i + 1);
                }
            }
        }
        throw new AssertionError("读不到端点方法体: " + methodName);
    }

    private static String mappingOf(Method m)
    {
        PostMapping post = m.getAnnotation(PostMapping.class);
        assertNotNull(post, m.getName() + " 不是 POST 端点");
        String[] value = post.value().length > 0 ? post.value() : post.path();
        assertEquals(1, value.length, m.getName() + " 路径不唯一");
        return value[0].replaceAll("^/", "");
    }

    private static String controllerSource()
    {
        Path p = Path.of("src/main/java/com/bory/web/controller/dataproc/outbound/ApiOutboundTaskController.java");
        if (!Files.exists(p))
        {
            // surefire 工作目录不保证，退回到 target 的上一级
            p = Path.of("bory-admin/src/main/java/com/bory/web/controller/dataproc/outbound/ApiOutboundTaskController.java");
        }
        assertTrue(Files.exists(p), "找不到控制器源码，分页断言失去意义: " + p);
        try
        {
            return Files.readString(p);
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static int count(String haystack, String needle)
    {
        int at = 0;
        int n = 0;
        while ((at = haystack.indexOf(needle, at)) >= 0)
        {
            n++;
            at += needle.length();
        }
        return n;
    }

    private static void assertNullish(Object value, String message)
    {
        assertTrue(value == null, message);
    }
}
