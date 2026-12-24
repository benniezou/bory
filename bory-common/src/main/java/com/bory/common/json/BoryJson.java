package com.bory.common.json;

import tools.jackson.databind.json.JsonMapper;

/**
 * {@link BoryJsonCodec} 的静态门面，供不在 Spring 容器中的代码使用。
 *
 * <p>默认实例与 Spring 管理的实例使用同一个构造工厂，数据规则一致。
 * 能取得 Spring bean 时应优先注入 {@link BoryJsonCodec}。</p>
 *
 * @author bory
 */
public final class BoryJson
{
    private static final BoryJsonCodec DEFAULT = new JacksonBoryJsonCodec(
            BoryJsonMappers.apply(JsonMapper.builder()).build(),
            BoryJsonMappers.newCompactMapper());

    private static final JsonMapper WIRE_MAPPER = BoryJsonMappers.newWireMapper();

    /** 对外报文编解码器（fastjson2迁移 B4-0）：规则独立于 WEB，见 {@link BoryJsonMappers#wire} */
    private static final BoryJsonCodec WIRE = new JacksonBoryJsonCodec(WIRE_MAPPER, WIRE_MAPPER);

    private BoryJson()
    {
    }

    /**
     * 默认编解码器。
     *
     * @return 编解码器
     */
    public static BoryJsonCodec codec()
    {
        return DEFAULT;
    }

    /**
     * 对外报文编解码器（第三方系统请求体序列化，如泛微 E10）。
     *
     * @return 编解码器
     */
    public static BoryJsonCodec wire()
    {
        return WIRE;
    }
}
