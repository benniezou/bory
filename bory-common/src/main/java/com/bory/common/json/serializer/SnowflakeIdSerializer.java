package com.bory.common.json.serializer;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

/**
 * Snowflake ID 序列化器：Long 输出为十进制字符串，避免 JavaScript 精度丢失。
 *
 * <p>null 值由 Jackson 的 null 处理流程负责，不会进入本方法。</p>
 *
 * @author bory
 */
public final class SnowflakeIdSerializer extends StdSerializer<Long>
{
    private static final long serialVersionUID = 1L;

    public SnowflakeIdSerializer()
    {
        super(Long.class);
    }

    @Override
    public void serialize(Long value, JsonGenerator generator, SerializationContext context)
    {
        generator.writeString(value.toString());
    }
}
