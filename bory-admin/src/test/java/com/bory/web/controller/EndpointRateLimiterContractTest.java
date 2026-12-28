package com.bory.web.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.constant.CacheConstants;
import com.bory.common.enums.LimitType;
import com.bory.web.controller.common.auth.CaptchaController;
import com.bory.web.controller.fms.gl.GlReportController;
import com.bory.web.controller.gad.report.ReportExportTaskController;
import com.bory.web.controller.gad.resource.ResourceExportTaskController;
import com.bory.web.controller.gad.supply.SupplyReportController;
import com.bory.web.controller.gad.visitor.VisitorExportController;
import com.bory.web.controller.inv.stock.InventoryReportController;
import com.bory.web.controller.production.order.ProductionStatsController;
import com.bory.web.controller.system.access.LoginController;

/**
 * N-58：登录、验证码、导出与报表类端点须启用 @RateLimiter 按 IP 限流，阈值符合口径。
 */
class EndpointRateLimiterContractTest
{
    private static final int WINDOW_SECONDS = 60;

    private static final int LOGIN_COUNT = 20;

    private static final int CAPTCHA_COUNT = 30;

    private static final int EXPORT_COUNT = 10;

    private static final int REPORT_COUNT = 30;

    @Test
    void loginAndCaptchaAreRateLimitedByIp()
    {
        assertRateLimitedByIp(LoginController.class, "login", LOGIN_COUNT);
        assertRateLimitedByIp(CaptchaController.class, "getCode", CAPTCHA_COUNT);
    }

    @Test
    void everyReportEndpointIsRateLimitedByIp()
    {
        for (Class<?> clazz : List.of(GlReportController.class, InventoryReportController.class,
                ProductionStatsController.class, SupplyReportController.class))
        {
            List<Method> endpoints = mappingMethods(clazz);
            assertFalse(endpoints.isEmpty(), clazz.getName() + " 未扫描到端点方法");
            for (Method method : endpoints)
            {
                int expectedCount = "/export".equals(primaryPath(method)) ? EXPORT_COUNT : REPORT_COUNT;
                assertRateLimitedByIp(clazz, method.getName(), expectedCount);
            }
        }
    }

    @Test
    void everyExportEndpointInControllersIsRateLimitedByIp()
    {
        int scanned = 0;
        for (Class<?> clazz : scannedControllers())
        {
            for (Method method : mappingMethods(clazz))
            {
                if (mappingPaths(method).stream().anyMatch(path -> "/export".equals(path) || path.endsWith("/export")))
                {
                    scanned++;
                    assertRateLimitedByIp(clazz, method.getName(), EXPORT_COUNT);
                }
            }
        }
        assertEquals(29, scanned, "导出端点范围发生变化，请同步核对 @RateLimiter 覆盖");
    }

    @Test
    void exportTaskCreationEndpointsAreRateLimitedByIp()
    {
        assertRateLimitedByIp(VisitorExportController.class, "create", EXPORT_COUNT);
        assertRateLimitedByIp(ReportExportTaskController.class, "create", EXPORT_COUNT);
        assertRateLimitedByIp(ResourceExportTaskController.class, "create", EXPORT_COUNT);
    }

    private static void assertRateLimitedByIp(Class<?> clazz, String methodName, int expectedCount)
    {
        Method method = null;
        for (Method candidate : clazz.getDeclaredMethods())
        {
            if (candidate.getName().equals(methodName))
            {
                method = candidate;
                break;
            }
        }
        assertNotNull(method, clazz.getName() + " 缺少方法 " + methodName);
        String location = clazz.getName() + "#" + methodName;
        RateLimiter rateLimiter = method.getAnnotation(RateLimiter.class);
        assertNotNull(rateLimiter, location + " 缺少 @RateLimiter");
        assertEquals(LimitType.IP, rateLimiter.limitType(), location + " 须按 IP 限流");
        assertEquals(WINDOW_SECONDS, rateLimiter.time(), location + " 限流窗口应为 60 秒");
        assertEquals(expectedCount, rateLimiter.count(), location + " 限流阈值不符口径");
        assertTrue(rateLimiter.key().startsWith(CacheConstants.RATE_LIMIT_KEY),
                location + " 限流键须保留 rate_limit: 前缀");
    }

    private static List<Class<?>> scannedControllers()
    {
        ClassPathScanningCandidateComponentProvider provider =
                new ClassPathScanningCandidateComponentProvider(false);
        provider.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Class<?>> classes = new ArrayList<>();
        for (String basePackage : List.of("com.bory.web.controller", "com.bory.quartz.controller"))
        {
            for (BeanDefinition definition : provider.findCandidateComponents(basePackage))
            {
                try
                {
                    classes.add(Class.forName(definition.getBeanClassName()));
                }
                catch (ClassNotFoundException e)
                {
                    throw new IllegalStateException(e);
                }
            }
        }
        return classes;
    }

    private static List<Method> mappingMethods(Class<?> clazz)
    {
        List<Method> result = new ArrayList<>();
        for (Method method : clazz.getDeclaredMethods())
        {
            if (method.isAnnotationPresent(GetMapping.class) || method.isAnnotationPresent(PostMapping.class)
                    || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class)
                    || method.isAnnotationPresent(PatchMapping.class)
                    || method.isAnnotationPresent(RequestMapping.class))
            {
                result.add(method);
            }
        }
        return result;
    }

    private static String primaryPath(Method method)
    {
        List<String> paths = mappingPaths(method);
        return paths.isEmpty() ? "" : paths.get(0);
    }

    private static List<String> mappingPaths(Method method)
    {
        List<String> paths = new ArrayList<>();
        PostMapping post = method.getAnnotation(PostMapping.class);
        if (post != null)
        {
            paths.addAll(List.of(post.value()));
            paths.addAll(List.of(post.path()));
        }
        GetMapping get = method.getAnnotation(GetMapping.class);
        if (get != null)
        {
            paths.addAll(List.of(get.value()));
            paths.addAll(List.of(get.path()));
        }
        PutMapping put = method.getAnnotation(PutMapping.class);
        if (put != null)
        {
            paths.addAll(List.of(put.value()));
            paths.addAll(List.of(put.path()));
        }
        DeleteMapping delete = method.getAnnotation(DeleteMapping.class);
        if (delete != null)
        {
            paths.addAll(List.of(delete.value()));
            paths.addAll(List.of(delete.path()));
        }
        PatchMapping patch = method.getAnnotation(PatchMapping.class);
        if (patch != null)
        {
            paths.addAll(List.of(patch.value()));
            paths.addAll(List.of(patch.path()));
        }
        RequestMapping request = method.getAnnotation(RequestMapping.class);
        if (request != null)
        {
            paths.addAll(List.of(request.value()));
            paths.addAll(List.of(request.path()));
        }
        return paths.stream().filter(path -> !path.isEmpty()).toList();
    }
}
