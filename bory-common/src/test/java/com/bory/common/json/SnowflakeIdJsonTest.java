package com.bory.common.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.bory.common.json.deserializer.SnowflakeIdDeserializer;
import com.bory.common.json.serializer.SnowflakeIdSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.json.JsonMapper;

/**
 * Snowflake ID 字段级序列化测试（JSON-06.3 J-003 ~ J-006）。
 *
 * <p>同时验证两种 Long 规则下注解的行为：</p>
 * <ul>
 *   <li>现有全局规则（所有包装型 Long 为字符串）</li>
 *   <li>仅注解规则（去掉全局规则后，只有被标记的 ID 为字符串）</li>
 * </ul>
 */
class SnowflakeIdJsonTest
{
    private static final long ID = 1987654321098765432L;

    private static final BoryJsonCodec CURRENT = new JacksonBoryJsonCodec(
            BoryJsonMappers.apply(JsonMapper.builder()).build(), BoryJsonMappers.newCompactMapper());

    /** 不加载 BoryJsonModule：模拟“只对 ID 字段转字符串”的规则 */
    private static final JsonMapper ANNOTATION_ONLY = JsonMapper.builder().build();

    record IdSample(
            @JsonSerialize(using = SnowflakeIdSerializer.class)
            @JsonDeserialize(using = SnowflakeIdDeserializer.class) Long id,
            Long qty)
    {
    }

    record Plain(Long qty)
    {
    }

    @Test
    void J003_SnowflakeID_两种规则下均输出字符串()
    {
        assertEquals("{\"id\":\"1987654321098765432\",\"qty\":\"100\"}", CURRENT.toJson(new IdSample(ID, 100L)),
                "现有全局规则");
        assertEquals("{\"id\":\"1987654321098765432\",\"qty\":100}",
                ANNOTATION_ONLY.writeValueAsString(new IdSample(ID, 100L)), "仅注解规则");
    }

    @Test
    void 普通Long_仅注解规则下保持数字_现有规则下为字符串()
    {
        assertEquals("{\"qty\":100}", ANNOTATION_ONLY.writeValueAsString(new Plain(100L)), "仅注解规则");
        assertEquals("{\"qty\":\"100\"}", CURRENT.toJson(new Plain(100L)), "现有全局规则（接口现状）");
    }

    @Test
    void J004_SnowflakeID_字符串输入精确还原()
    {
        assertEquals(ID, CURRENT.fromJson("{\"id\":\"1987654321098765432\"}", IdSample.class).id());
        assertEquals(ID, ANNOTATION_ONLY.readValue("{\"id\":\"1987654321098765432\"}", IdSample.class).id());
    }

    @Test
    void J005_SnowflakeID_兼容整数输入()
    {
        assertEquals(ID, CURRENT.fromJson("{\"id\":1987654321098765432}", IdSample.class).id());
        assertNull(CURRENT.fromJson("{\"id\":\"\"}", IdSample.class).id(), "空字符串视为未提供");
    }

    @Test
    void J006_Long边界值_不溢出不截断()
    {
        assertEquals(Long.MAX_VALUE, CURRENT.fromJson("{\"id\":\"9223372036854775807\"}", IdSample.class).id());
        assertEquals(Long.MIN_VALUE, CURRENT.fromJson("{\"id\":\"-9223372036854775808\"}", IdSample.class).id());
        assertEquals(Long.MAX_VALUE, CURRENT.fromJson("{\"id\":9223372036854775807}", IdSample.class).id());

        assertThrows(BoryJsonException.class,
                () -> CURRENT.fromJson("{\"id\":\"9223372036854775808\"}", IdSample.class), "超出 Long 范围的字符串报错");
        assertThrows(BoryJsonException.class,
                () -> CURRENT.fromJson("{\"id\":1.5}", IdSample.class), "小数报错");
    }
}
