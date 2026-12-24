package com.bory.common.json;

import java.text.SimpleDateFormat;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * BORY JSON mapper 构造工厂。
 *
 * <p>Web 响应使用的 mapper 与 {@link BoryJsonCodec} 内部使用的 mapper 必须来自同一个工厂，
 * 两者数据规则相同，仅 null 输出不同：</p>
 * <ul>
 *   <li>{@link #apply}：Web 响应使用，值为 null 的字段照常输出</li>
 *   <li>{@link #compact}：工具类使用，值为 null 的字段不输出</li>
 *   <li>{@link #wire}：对外报文（泛微 E10 等第三方契约）使用，不套统一数据规则</li>
 * </ul>
 *
 * @author bory
 */
public final class BoryJsonMappers
{
    private BoryJsonMappers()
    {
    }

    /**
     * 应用 BORY 统一数据规则。
     *
     * @param builder mapper 构造器
     * @return 同一个构造器
     */
    public static JsonMapper.Builder apply(JsonMapper.Builder builder)
    {
        return builder.addModule(new BoryJsonModule());
    }

    /**
     * 在统一数据规则基础上，省略值为 null 的字段。
     *
     * <p>实测（Jackson 3.1.9）：只设置值的 null 策略时，Map 中值为 null 的条目不会被省略；
     * 同时设置内容的 null 策略后，对象的 null 字段与 Map 的 null 条目都会被省略，
     * 而 List 中的 null 元素仍然保留。</p>
     *
     * @param builder mapper 构造器
     * @return 同一个构造器
     */
    public static JsonMapper.Builder compact(JsonMapper.Builder builder)
    {
        return apply(builder).changeDefaultPropertyInclusion(
                value -> value.withValueInclusion(JsonInclude.Include.NON_NULL)
                        .withContentInclusion(JsonInclude.Include.NON_NULL));
    }

    /**
     * 创建用于输出的 mapper（省略 null 字段）。
     *
     * @return mapper
     */
    public static JsonMapper newCompactMapper()
    {
        return compact(JsonMapper.builder()).build();
    }

    /**
     * 对外报文 mapper（fastjson2迁移 B4-0）：对端是第三方系统契约，不能套 {@link #apply} 的规则。
     *
     * <p>与 WEB 侧的差异是刻意的：</p>
     * <ul>
     *   <li>不套 Long→String（{@code BoryJsonModule}）——对端字段按 JSON 数字校验</li>
     *   <li>{@code java.util.Date} 输出 {@code yyyy-MM-dd HH:mm:ss}——对齐 fastjson2 默认行为</li>
     *   <li>null 字段与 Map null 值省略——对齐 fastjson2 默认（原请求体依赖该跳过语义）</li>
     *   <li>浮点读为 {@code BigDecimal}（保 scale）——对齐 fastjson2 字面量形态（B5 实测：
     *       {@code 1.10} 两侧均产出 "1.10"；Jackson 默认 Double 会变 "1.1"，科学计数法仍有
     *       残差，见对账 §十六）</li>
     * </ul>
     *
     * @param builder mapper 构造器
     * @return 同一个构造器
     */
    public static JsonMapper.Builder wire(JsonMapper.Builder builder)
    {
        return builder
                .defaultDateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"))
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .changeDefaultPropertyInclusion(
                        value -> value.withValueInclusion(JsonInclude.Include.NON_NULL)
                                .withContentInclusion(JsonInclude.Include.NON_NULL));
    }

    /**
     * 创建对外报文 mapper。
     *
     * @return mapper
     */
    public static JsonMapper newWireMapper()
    {
        return wire(JsonMapper.builder()).build();
    }
}
