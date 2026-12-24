package com.bory.common.json.deserializer;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;
import com.bory.common.json.BoryJsonException;

/**
 * Snowflake ID 反序列化器。
 *
 * <p>兼容规则：字符串形式的十进制整数与 JSON 整数均可；
 * 小数、超出 Long 范围的字符串一律报错，不截断。</p>
 *
 * @author bory
 */
public final class SnowflakeIdDeserializer extends StdDeserializer<Long>
{
    private static final long serialVersionUID = 1L;

    public SnowflakeIdDeserializer()
    {
        super(Long.class);
    }

    @Override
    public Long deserialize(JsonParser p, DeserializationContext ctxt)
    {
        JsonToken token = p.currentToken();
        if (token == JsonToken.VALUE_NUMBER_INT)
        {
            return p.getLongValue();
        }
        if (token == JsonToken.VALUE_STRING)
        {
            String text = p.getValueAsString();
            if (text == null || text.isBlank())
            {
                return null;
            }
            try
            {
                return Long.parseLong(text.trim());
            }
            catch (NumberFormatException e)
            {
                throw new BoryJsonException("deserialize", Long.class, null, e);
            }
        }
        throw new BoryJsonException("deserialize", Long.class, null,
                new IllegalArgumentException("Snowflake ID 不接受 " + token + " 类型"));
    }
}
