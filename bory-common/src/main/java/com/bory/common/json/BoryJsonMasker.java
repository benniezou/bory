package com.bory.common.json;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 按字段名递归剔除后的 JSON 输出，用于操作日志这类「先序列化、后除敏」的场景。
 *
 * <p>等价替代 fastjson2 的 {@code JSON.toJSONString(obj, SimplePropertyPreFilter)}（fastjson2迁移 B2）：
 * 属性排除在 fastjson2 侧同样递归覆盖嵌套对象与 Map 键（{@code LogAspectResponseSanitizationTest}
 * 的 AjaxResult/行集用例锁过这一语义），所以这里走「序列化 → 树 → 递归删键 → 输出」而不是
 * bean 级 PropertyFilter——后者不覆盖 Map。</p>
 *
 * <p>输出规则与 {@link BoryJson} 的 codec 一致（省略 null 字段、包装 Long 转字符串），
 * 保证同一条 {@code AjaxResult} 在响应体与操作日志里形状相同。</p>
 *
 * @author bory
 */
public final class BoryJsonMasker
{
    private static final JsonMapper MAPPER = BoryJsonMappers.newCompactMapper();

    private BoryJsonMasker()
    {
    }

    /**
     * 序列化并递归剔除指定字段名。
     *
     * @param value 待序列化对象，为 null 时返回 "null"
     * @param excludeNames 要剔除的字段名（精确匹配 JSON 键名），null 或空表示不剔除
     * @return JSON 字符串
     * @throws BoryJsonException 序列化或解析失败
     */
    public static String toJsonMasked(Object value, String... excludeNames)
    {
        if (value == null)
        {
            return "null";
        }
        try
        {
            JsonNode tree = MAPPER.readTree(MAPPER.writeValueAsString(value));
            if (excludeNames != null && excludeNames.length > 0)
            {
                removeRecursively(tree, new HashSet<>(Arrays.asList(excludeNames)));
            }
            return tree.toString();
        }
        catch (JacksonException e)
        {
            throw new BoryJsonException("mask", value.getClass(), null, e);
        }
    }

    private static void removeRecursively(JsonNode node, Set<String> names)
    {
        if (node.isObject())
        {
            ObjectNode object = (ObjectNode) node;
            for (String name : names)
            {
                object.remove(name);
            }
            for (JsonNode child : object.values())
            {
                removeRecursively(child, names);
            }
        }
        else if (node instanceof ArrayNode array)
        {
            for (JsonNode child : array)
            {
                removeRecursively(child, names);
            }
        }
    }
}
