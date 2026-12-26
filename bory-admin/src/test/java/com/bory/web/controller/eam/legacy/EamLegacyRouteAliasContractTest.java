package com.bory.web.controller.eam.legacy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.bory.web.controller.eam.inspection.InspLibraryController;
import com.bory.web.controller.eam.inspection.InspPlanController;
import com.bory.web.controller.eam.inspection.InspRecordController;
import com.bory.web.controller.eam.inspection.InspRectificationController;
import com.bory.web.controller.eam.inspection.InspScanController;
import com.bory.web.controller.eam.inspection.InspTaskController;
import com.bory.web.controller.eam.maintenance.EamMaintenanceController;

/**
 * EAM-06 C4 旧路由兼容别名契约：旧路径 deprecated 一个版本，新旧路由落同一处理方法且同参同响应。
 */
class EamLegacyRouteAliasContractTest
{
    private static final List<AliasPair> PAIRS = List.of(
            new AliasPair(InspLibraryController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspLibraryController",
                    "/eam/insp", "/gad/insp", "/items/1"),
            new AliasPair(InspPlanController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspPlanController",
                    "/eam/insp/plans", "/gad/insp/plans", "/1"),
            new AliasPair(InspRecordController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspRecordController",
                    "/eam/insp/records", "/gad/insp/records", "/1"),
            new AliasPair(InspRectificationController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspRectificationController",
                    "/eam/insp/rectifications", "/gad/insp/rectifications", "/1"),
            new AliasPair(InspScanController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspScanController",
                    "/eam/insp/scan", "/gad/insp/scan", "/detail?objectType=EQUIPMENT&code=EQ-1"),
            new AliasPair(InspTaskController.class,
                    "com.bory.web.controller.eam.legacy.LegacyInspTaskController",
                    "/eam/insp/tasks", "/gad/insp/tasks", "/1"),
            new AliasPair(EamMaintenanceController.class,
                    "com.bory.web.controller.eam.legacy.LegacyEamMaintenanceController",
                    "/eam/maint", "/gad/eam/maint", "/standards/1"));

    @Test
    void legacyAliasesAreDeprecatedSubclassesOfCurrentControllers()
    {
        for (AliasPair pair : PAIRS)
        {
            Class<?> alias = loadAlias(pair);
            assertTrue(Modifier.isPublic(alias.getModifiers()), alias.getName() + " 须为 public");
            assertFalse(Modifier.isAbstract(alias.getModifiers()), alias.getName() + " 不得为 abstract");
            assertTrue(alias.isAnnotationPresent(RestController.class), alias.getName() + " 须标注 @RestController");
            assertTrue(alias.isAnnotationPresent(Deprecated.class), alias.getName() + " 须标注 @Deprecated");
            assertEquals(pair.primary(), alias.getSuperclass(),
                    alias.getName() + " 须继承 " + pair.primary().getName());

            RequestMapping currentMapping = pair.primary().getDeclaredAnnotation(RequestMapping.class);
            assertNotNull(currentMapping, pair.primary().getName() + " 缺少类级 @RequestMapping");
            assertArrayEquals(new String[] { pair.currentPrefix() }, currentMapping.value());
            RequestMapping legacyMapping = alias.getDeclaredAnnotation(RequestMapping.class);
            assertNotNull(legacyMapping, alias.getName() + " 须声明类级 @RequestMapping");
            assertArrayEquals(new String[] { pair.legacyPrefix() }, legacyMapping.value(),
                    alias.getName() + " 旧前缀不符");

            long declaredMethods = Arrays.stream(alias.getDeclaredMethods())
                    .filter(method -> !method.isSynthetic() && !method.isBridge())
                    .count();
            assertEquals(0, declaredMethods,
                    alias.getName() + " 不得重写或复制 handler 方法，须完全复用父类方法语义");
        }
    }

    @Test
    void legacyRoutesMirrorCurrentRoutesOntoSameHandlerMethods()
    {
        StandaloneContext standalone = standaloneContext(allControllers());
        Map<RequestMappingInfo, HandlerMethod> registered = standalone.handlerMapping().getHandlerMethods();

        for (AliasPair pair : PAIRS)
        {
            Class<?> alias = loadAlias(pair);
            Map<RouteKey, HandlerMethod> currentRoutes = routesOf(registered, pair.primary());
            Map<RouteKey, HandlerMethod> legacyRoutes = routesOf(registered, alias);
            String location = pair.primary().getSimpleName() + " -> " + alias.getSimpleName();
            assertFalse(currentRoutes.isEmpty(), location + " 当前路由未注册任何端点");
            assertEquals(currentRoutes.size(), legacyRoutes.size(),
                    location + " 旧路由数量须与新路由完全一致");

            for (Map.Entry<RouteKey, HandlerMethod> entry : currentRoutes.entrySet())
            {
                RouteKey currentKey = entry.getKey();
                String currentPath = currentKey.path();
                assertTrue(currentPath.equals(pair.currentPrefix())
                                || currentPath.startsWith(pair.currentPrefix() + "/"),
                        location + " 当前路由前缀异常: " + currentPath);
                String legacyPath = pair.legacyPrefix() + currentPath.substring(pair.currentPrefix().length());
                RouteKey legacyKey = new RouteKey(currentKey.methods(), legacyPath);
                HandlerMethod legacyHandler = legacyRoutes.get(legacyKey);
                assertNotNull(legacyHandler, location + " 缺少旧路由 " + legacyKey);
                assertEquals(entry.getValue().getMethod(), legacyHandler.getMethod(),
                        location + " 新旧路由未落到同一处理方法: " + legacyKey);
            }

            for (Map.Entry<RouteKey, HandlerMethod> entry : legacyRoutes.entrySet())
            {
                RouteKey legacyKey = entry.getKey();
                String legacyPath = legacyKey.path();
                assertTrue(legacyPath.equals(pair.legacyPrefix())
                                || legacyPath.startsWith(pair.legacyPrefix() + "/"),
                        location + " 旧路由前缀异常: " + legacyPath);
                String currentPath = pair.currentPrefix() + legacyPath.substring(pair.legacyPrefix().length());
                RouteKey currentKey = new RouteKey(legacyKey.methods(), currentPath);
                HandlerMethod currentHandler = currentRoutes.get(currentKey);
                assertNotNull(currentHandler, location + " 旧路由无对应当前路由 " + currentKey);
                assertEquals(currentHandler.getMethod(), entry.getValue().getMethod(),
                        location + " 旧路由未复用当前处理方法: " + legacyKey);
            }
        }
    }

    @Test
    void legacyRoutesReturnSameResponseAndHandlerAsCurrentRoutes() throws Exception
    {
        StandaloneContext standalone = standaloneContext(allControllers());
        for (AliasPair pair : PAIRS)
        {
            String currentUrl = pair.currentPrefix() + pair.u16Suffix();
            String legacyUrl = pair.legacyPrefix() + pair.u16Suffix();
            MvcResult currentResult = standalone.mockMvc().perform(get(currentUrl))
                    .andExpect(status().isOk())
                    .andReturn();
            MvcResult legacyResult = standalone.mockMvc().perform(get(legacyUrl))
                    .andExpect(status().isOk())
                    .andReturn();

            String currentBody = new String(currentResult.getResponse().getContentAsByteArray(),
                    StandardCharsets.UTF_8);
            String legacyBody = new String(legacyResult.getResponse().getContentAsByteArray(),
                    StandardCharsets.UTF_8);
            assertTrue(currentBody.contains("\"code\":200"), currentUrl + " 未返回成功响应: " + currentBody);
            assertEquals(currentBody, legacyBody, pair.currentPrefix() + " 新旧路由同参响应不一致");

            HandlerMethod currentHandler = handlerOf(currentResult);
            HandlerMethod legacyHandler = handlerOf(legacyResult);
            assertEquals(currentHandler.getMethod(), legacyHandler.getMethod(),
                    pair.currentPrefix() + " 新旧路由命中的处理方法不一致");
            assertEquals(pair.primary(), currentHandler.getBeanType());
            assertEquals(loadAlias(pair), legacyHandler.getBeanType());
        }
    }

    @Test
    void legacyRouteLiteralsExistOnlyInDeprecatedAliasClasses() throws IOException
    {
        Path root = repoRoot();
        Path aliasSourceRoot = root.resolve(
                "bory-admin/src/main/java/com/bory/web/controller/eam/legacy");
        Set<String> allowedFiles = PAIRS.stream()
                .map(pair -> pair.legacyClassName().substring(pair.legacyClassName().lastIndexOf('.') + 1) + ".java")
                .collect(Collectors.toSet());
        List<String> violations = new ArrayList<>();
        try (Stream<Path> modules = Files.list(root))
        {
            List<Path> moduleDirs = modules
                    .filter(Files::isDirectory)
                    .filter(dir -> dir.getFileName().toString().startsWith("bory"))
                    .filter(dir -> Files.isDirectory(dir.resolve("src/main/java")))
                    .toList();
            for (Path module : moduleDirs)
            {
                Path sourceRoot = module.resolve("src/main/java");
                try (Stream<Path> sources = Files.walk(sourceRoot))
                {
                    List<Path> javaFiles = sources
                            .filter(Files::isRegularFile)
                            .filter(path -> path.toString().endsWith(".java"))
                            .toList();
                    for (Path javaFile : javaFiles)
                    {
                        String text = Files.readString(javaFile, StandardCharsets.UTF_8);
                        if (!text.contains("/gad/insp") && !text.contains("/gad/eam"))
                        {
                            continue;
                        }
                        boolean inAllowedDirectory = javaFile.toAbsolutePath().normalize()
                                .startsWith(aliasSourceRoot.toAbsolutePath().normalize());
                        boolean allowedFile = allowedFiles.contains(javaFile.getFileName().toString());
                        if (!inAllowedDirectory || !allowedFile)
                        {
                            violations.add(root.relativize(javaFile).toString().replace('\\', '/'));
                        }
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "旧路由字面量仅允许出现在 com.bory.web.controller.eam.legacy 的 7 个 @Deprecated 别名类中，违规文件: "
                        + violations);
    }

    private static List<Object> allControllers()
    {
        List<Object> controllers = new ArrayList<>();
        for (AliasPair pair : PAIRS)
        {
            controllers.add(instantiate(pair.primary()));
            controllers.add(instantiate(loadAlias(pair)));
        }
        return controllers;
    }

    private static Class<?> loadAlias(AliasPair pair)
    {
        try
        {
            return Class.forName(pair.legacyClassName());
        }
        catch (ClassNotFoundException e)
        {
            return fail("缺少旧路由兼容别名类: " + pair.legacyClassName());
        }
    }

    private static Object instantiate(Class<?> controllerType)
    {
        Constructor<?>[] constructors = controllerType.getDeclaredConstructors();
        assertEquals(1, constructors.length, controllerType.getName() + " 应只有单一构造器");
        Constructor<?> constructor = constructors[0];
        Object[] args = Arrays.stream(constructor.getParameterTypes())
                .map(EamLegacyRouteAliasContractTest::mockDependency)
                .toArray();
        try
        {
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        }
        catch (ReflectiveOperationException e)
        {
            return fail("实例化控制器失败: " + controllerType.getName(), e);
        }
    }

    private static Object mockDependency(Class<?> type)
    {
        return Mockito.mock(type);
    }

    private static StandaloneContext standaloneContext(List<Object> controllers)
    {
        AtomicReference<RequestMappingHandlerMapping> reference = new AtomicReference<>();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controllers.toArray())
                .setCustomHandlerMapping(() -> {
                    RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
                    reference.set(mapping);
                    return mapping;
                })
                .build();
        RequestMappingHandlerMapping mapping = reference.get();
        assertNotNull(mapping, "自定义 RequestMappingHandlerMapping 未创建");
        assertFalse(mapping.getHandlerMethods().isEmpty(), "standalone 上下文未注册任何路由");
        return new StandaloneContext(mockMvc, mapping);
    }

    private static Map<RouteKey, HandlerMethod> routesOf(Map<RequestMappingInfo, HandlerMethod> registered,
                                                         Class<?> controllerType)
    {
        Map<RouteKey, HandlerMethod> routes = new LinkedHashMap<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : registered.entrySet())
        {
            HandlerMethod handler = entry.getValue();
            if (!controllerType.equals(handler.getBeanType()))
            {
                continue;
            }
            Set<RequestMethod> methods = Set.copyOf(entry.getKey().getMethodsCondition().getMethods());
            for (String path : entry.getKey().getPatternValues())
            {
                RouteKey key = new RouteKey(methods, path);
                HandlerMethod previous = routes.put(key, handler);
                assertNull(previous, "路由重复注册: " + controllerType.getSimpleName() + " " + key);
            }
        }
        return routes;
    }

    private static HandlerMethod handlerOf(MvcResult result)
    {
        Object handler = result.getHandler();
        assertTrue(handler instanceof HandlerMethod, "请求未命中 HandlerMethod: " + handler);
        return (HandlerMethod) handler;
    }

    private static Path repoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isRegularFile(current.resolve("pom.xml"))
                    && Files.isDirectory(current.resolve("bory-admin/src/main/java/com/bory/web/controller")))
            {
                return current;
            }
            current = current.getParent();
        }
        return fail("未找到 BORY 仓库根目录");
    }

    private record AliasPair(Class<?> primary, String legacyClassName, String currentPrefix,
                             String legacyPrefix, String u16Suffix)
    {
    }

    private record RouteKey(Set<RequestMethod> methods, String path)
    {
    }

    private record StandaloneContext(MockMvc mockMvc, RequestMappingHandlerMapping handlerMapping)
    {
    }
}
