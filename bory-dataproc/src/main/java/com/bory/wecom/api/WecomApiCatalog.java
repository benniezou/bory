package com.bory.wecom.api;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 企业微信 API 路径目录：反射收集 {@link WecomApiPaths} 全部嵌套类中的路径常量。
 *
 * <p>单一数据源是 {@code WecomApiPaths} 本身，本类不重复登记任何路径，因此新增常量后
 * 目录自动同步，不会出现「常量加了但目录漏了」的漂移；格式与唯一性由
 * {@code WecomApiCatalogTest} 在构建期兜住。
 *
 * <p>典型用法（后续 Controller / 服务）：
 * <pre>{@code
 * String path = WecomApiPaths.User.USER_SIMPLELIST;
 * if (WecomApiCatalog.contains(path)) { ... }
 * List<WecomApiSpec> oaApis = WecomApiCatalog.byCategory("Oa");
 * }</pre>
 *
 * @author bory
 */
public final class WecomApiCatalog
{
    private static final List<WecomApiSpec> ALL = collect();
    private static final Map<String, List<WecomApiSpec>> BY_PATH = indexByPath(ALL);
    private static final Map<String, List<WecomApiSpec>> BY_CATEGORY = indexByCategory(ALL);

    private WecomApiCatalog()
    {
    }

    /** 全部目录项，按分类与常量名稳定排序，不可修改。 */
    public static List<WecomApiSpec> all()
    {
        return ALL;
    }

    /** 按精确路径检索；同一路径在不同分类下可能有多个语义别名，故返回列表。 */
    public static List<WecomApiSpec> byPath(String path)
    {
        return BY_PATH.getOrDefault(path, List.of());
    }

    /** 按官方功能分类检索（分类名为嵌套类简名，如 {@code Oa}）。 */
    public static List<WecomApiSpec> byCategory(String category)
    {
        return BY_CATEGORY.getOrDefault(category, List.of());
    }

    public static boolean contains(String path)
    {
        return BY_PATH.containsKey(path);
    }

    /** 全部分类名，按字母序。 */
    public static Set<String> categories()
    {
        return BY_CATEGORY.keySet();
    }

    public static int size()
    {
        return ALL.size();
    }

    /** 唯一路径数（跨分类别名合并后）。 */
    public static int distinctPathCount()
    {
        return BY_PATH.size();
    }

    private static List<WecomApiSpec> collect()
    {
        List<WecomApiSpec> specs = new ArrayList<>();
        Class<?>[] groups = WecomApiPaths.class.getDeclaredClasses();
        java.util.Arrays.sort(groups, java.util.Comparator.comparing(Class::getSimpleName));
        for (Class<?> group : groups)
        {
            if (!Modifier.isStatic(group.getModifiers()))
            {
                continue;
            }
            Field[] fields = group.getDeclaredFields();
            java.util.Arrays.sort(fields, java.util.Comparator.comparing(Field::getName));
            for (Field f : fields)
            {
                if (!Modifier.isStatic(f.getModifiers()) || !Modifier.isFinal(f.getModifiers())
                        || f.getType() != String.class)
                {
                    continue;
                }
                String value;
                try
                {
                    value = (String) f.get(null);
                }
                catch (IllegalAccessException e)
                {
                    throw new IllegalStateException("无法读取企业微信 API 常量: " + f.getName(), e);
                }
                specs.add(new WecomApiSpec(group.getSimpleName(), f.getName(), value));
            }
        }
        return Collections.unmodifiableList(specs);
    }

    private static Map<String, List<WecomApiSpec>> indexByPath(List<WecomApiSpec> specs)
    {
        Map<String, List<WecomApiSpec>> map = new LinkedHashMap<>();
        for (WecomApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.path(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, List<WecomApiSpec>> indexByCategory(List<WecomApiSpec> specs)
    {
        Map<String, List<WecomApiSpec>> map = new LinkedHashMap<>();
        for (WecomApiSpec spec : specs)
        {
            map.computeIfAbsent(spec.category(), k -> new ArrayList<>()).add(spec);
        }
        map.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(new java.util.TreeMap<>(map));
    }

    /** 供测试与排障使用：返回目录中的全部唯一路径（保持插入序）。 */
    public static Set<String> paths()
    {
        return Collections.unmodifiableSet(new LinkedHashSet<>(BY_PATH.keySet()));
    }
}
