package com.bory.system.number;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.alibaba.fastjson2.JSON;
import com.bory.common.json.BoryJson;

import tools.jackson.core.type.TypeReference;

/**
 * fastjson2迁移 B5：号码引擎配置解析的数值形态夹具。
 *
 * <p>映射配置经 {@code String.valueOf(value)} 落编码段，解析器给数字配的
 * Java 类型直接决定输出文本，故对 {@code Map<String, Object>} 逐形态锚定，
 * 与迁移前 fastjson2 语义对撞。</p>
 */
class NumberEngineJsonFidelityTest
{
    private Map<String, Object> legacy(String json)
    {
        return JSON.parseObject(json, new com.alibaba.fastjson2.TypeReference<Map<String, Object>>() {});
    }

    private Map<String, Object> wire(String json)
    {
        return BoryJson.wire().fromJson(json, new TypeReference<Map<String, Object>>() {});
    }

    @Test
    void decimalKeepsScaleLikeFastjson2()
    {
        String json = "{\"ratio\":1.10,\"zero\":-0.00}";
        Map<String, Object> old = legacy(json);
        Map<String, Object> now = wire(json);

        assertInstanceOf(BigDecimal.class, old.get("ratio"));
        assertInstanceOf(BigDecimal.class, now.get("ratio"));
        assertEquals(String.valueOf(old.get("ratio")), String.valueOf(now.get("ratio")),
                "小数经 String.valueOf 的编码段文本漂移");
        assertEquals("1.10", String.valueOf(now.get("ratio")));
        assertEquals(String.valueOf(old.get("zero")), String.valueOf(now.get("zero")));
    }

    @Test
    void integersMapToSameBoxedTypes()
    {
        String json = "{\"small\":5,\"big\":1234567890123456789}";
        assertEquals(legacy(json).get("small").getClass(), wire(json).get("small").getClass());
        assertEquals(legacy(json).get("big").getClass(), wire(json).get("big").getClass());
        assertEquals(String.valueOf(legacy(json).get("big")), String.valueOf(wire(json).get("big")));
    }

    /**
     * 登记残差：科学计数法字面量两侧类型不同（fastjson2→Double "1000.0"，
     * Jackson BigDecimal→"1E+3"）。现网映射配置为常规十进制/字符串，出现科学计数
     * 属配置病态形态，不做归一（归一会连带破坏 1.10 的尾零保留）。
     */
    @Test
    void exponentialNotationDriftIsRegisteredNotSilent()
    {
        Map<String, Object> old = legacy("{\"v\":1e3}");
        Map<String, Object> now = wire("{\"v\":1e3}");
        assertEquals("1000.0", String.valueOf(old.get("v")));
        assertEquals(new BigDecimal("1E+3"), now.get("v"));
        assertTrue(String.valueOf(old.get("v")).compareTo(String.valueOf(now.get("v"))) != 0,
                "若此断言变红说明两侧已意外对齐，删除本登记用例即可");
    }

    @Test
    void blankAndNullLiteralParseParity()
    {
        // 旧侧 JSON.parseObject("") 与 codec fromJson 均为 null
        assertEquals(legacy(""), wire(""));
        assertEquals(legacy(null), wire(null));
    }
}
