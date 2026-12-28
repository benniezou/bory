package com.bory.common.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * Snowflake ID 全局 Long→String 规则与 Long 边界测试（JSON-06.3 J-003 ~ J-006）。
 */
class SnowflakeIdJsonTest
{
    private static final long ID = 1987654321098765432L;

    private static final BoryJsonCodec CURRENT = new JacksonBoryJsonCodec(
            BoryJsonMappers.apply(JsonMapper.builder()).build(), BoryJsonMappers.newCompactMapper());

    record IdSample(Long id, Long qty)
    {
    }

    record Plain(Long qty)
    {
    }

    @Test
    void J003_SnowflakeID_输出字符串()
    {
        assertEquals("{\"id\":\"1987654321098765432\",\"qty\":\"100\"}", CURRENT.toJson(new IdSample(ID, 100L)));
    }

    @Test
    void 普通Long_现有规则下输出字符串()
    {
        assertEquals("{\"qty\":\"100\"}", CURRENT.toJson(new Plain(100L)));
    }

    @Test
    void J004_SnowflakeID_字符串输入精确还原()
    {
        assertEquals(ID, CURRENT.fromJson("{\"id\":\"1987654321098765432\"}", IdSample.class).id());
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
    }
}
