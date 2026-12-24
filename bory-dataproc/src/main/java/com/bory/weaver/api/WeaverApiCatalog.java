package com.bory.weaver.api;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 泛微 API 路径目录检索：反射收集 {@link WeaverApiPaths} 全部常量，
 * 建立按路径 / 按分类索引。用法：
 * <pre>
 * List&lt;WeaverApiSpec&gt; v2 = WeaverApiCatalog.byCategory("Ebuilder");
 * boolean exists = WeaverApiCatalog.contains("/papi/openapi/api/hrm/restful/syncDepartment");
 * </pre>
 *
 * @author bory
 */
public final class WeaverApiCatalog
{
    private static final List<WeaverApiSpec> ALL = collect();
    private static final Map<String, List<WeaverApiSpec>> BY_PATH = indexByPath(ALL);
    private static final Map<String, List<WeaverApiSpec>> BY_CATEGORY = indexByCategory(ALL);
    /** 以 E10 风格归一路径（{@link WeaverApiPaths#e10Absolute(String)}）为键的目录层索引。 */
    private static final Map<String, List<WeaverApiSpec>> BY_E10_ABSOLUTE = indexByE10Absolute(ALL);
    /** 按固化 HTTP method 分组的索引。 */
    private static final Map<WeaverApiPaths.HttpMethod, List<WeaverApiSpec>> BY_METHOD = indexByMethod(ALL);

    private WeaverApiCatalog() {}

    /** 全部目录项（不可变）。 */
    public static List<WeaverApiSpec> all()
    {
        return ALL;
    }

    /** 按纯路径精确检索。 */
    public static List<WeaverApiSpec> byPath(String path)
    {
        return BY_PATH.getOrDefault(path, List.of());
    }

    /** 按模块分类检索。 */
    public static List<WeaverApiSpec> byCategory(String category)
    {
        return BY_CATEGORY.getOrDefault(category, List.of());
    }

    public static boolean contains(String path)
    {
        return BY_PATH.containsKey(path);
    }

    public static Set<String> categories()
    {
        return BY_CATEGORY.keySet();
    }

    public static int size()
    {
        return ALL.size();
    }

    public static int distinctPathCount()
    {
        return BY_PATH.size();
    }

    public static Set<String> paths()
    {
        return BY_PATH.keySet();
    }

    /** 按 E10 风格归一路径检索（仅目录层视图，非官方接口）。 */
    public static List<WeaverApiSpec> byE10Absolute(String e10AbsolutePath)
    {
        return BY_E10_ABSOLUTE.getOrDefault(e10AbsolutePath, List.of());
    }

    /** 全部 E10 风格归一路径（不可变）。 */
    public static Set<String> e10AbsolutePaths()
    {
        return BY_E10_ABSOLUTE.keySet();
    }

    /** 无 E10 官方文档支撑的 E9 遗留目录项。 */
    public static List<WeaverApiSpec> e9Legacy()
    {
        return ALL.stream().filter(s -> !s.e10Documented()).toList();
    }

    public static int e9LegacyCount()
    {
        return e9Legacy().size();
    }

    /** 按固化 HTTP method 检索目录项。 */
    public static List<WeaverApiSpec> byMethod(WeaverApiPaths.HttpMethod method)
    {
        return BY_METHOD.getOrDefault(method, List.of());
    }

    public static int methodCount(WeaverApiPaths.HttpMethod method)
    {
        return byMethod(method).size();
    }

    private static List<WeaverApiSpec> collect()
    {
        List<WeaverApiSpec> specs = new ArrayList<>();
        for (Class<?> group : WeaverApiPaths.class.getDeclaredClasses())
        {
            if (!Modifier.isPublic(group.getModifiers())) { continue; }
            String category = group.getSimpleName();
            for (Field f : group.getDeclaredFields())
            {
                int m = f.getModifiers();
                if (!Modifier.isPublic(m) || !Modifier.isStatic(m) || !Modifier.isFinal(m)
                        || f.getType() != String.class)
                {
                    continue;
                }
                try
                {
                    String path = (String) f.get(null);
                    specs.add(new WeaverApiSpec(category, f.getName(), path,
                            WeaverApiPaths.prefixKindOf(path), WeaverApiPaths.queryHint(path)));
                }
                catch (IllegalAccessException e)
                {
                    throw new IllegalStateException("无法读取路径常量 " + category + "." + f.getName(), e);
                }
            }
        }
        specs.sort(Comparator.comparing(WeaverApiSpec::category).thenComparing(WeaverApiSpec::name));
        return Collections.unmodifiableList(specs);
    }

    private static Map<String, List<WeaverApiSpec>> indexByPath(List<WeaverApiSpec> specs)
    {
        Map<String, List<WeaverApiSpec>> map = new LinkedHashMap<>();
        for (WeaverApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.path(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, List<WeaverApiSpec>> indexByE10Absolute(List<WeaverApiSpec> specs)
    {
        Map<String, List<WeaverApiSpec>> map = new LinkedHashMap<>();
        for (WeaverApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.e10AbsolutePath(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(map);
    }

    private static Map<WeaverApiPaths.HttpMethod, List<WeaverApiSpec>> indexByMethod(List<WeaverApiSpec> specs)
    {
        Map<WeaverApiPaths.HttpMethod, List<WeaverApiSpec>> map = new java.util.EnumMap<>(WeaverApiPaths.HttpMethod.class);
        for (WeaverApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.method(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, List<WeaverApiSpec>> indexByCategory(List<WeaverApiSpec> specs)
    {
        Map<String, List<WeaverApiSpec>> map = new LinkedHashMap<>();
        for (WeaverApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.category(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(new java.util.TreeMap<>(map));
    }
}
