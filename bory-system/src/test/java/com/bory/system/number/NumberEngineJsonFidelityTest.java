package com.bory.system.number;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.common.json.BoryJson;

import tools.jackson.core.type.TypeReference;

/**
 * 号码引擎配置解析的数值形态夹具（B5 起固定为 wire 编解码器契约）。
 *
 * <p>映射配置经 {@code String.valueOf(value)} 落编码段，解析器给数字配的
 * Java 类型直接决定输出文本，故对 {@code Map<String, Object>} 逐形态锚定。</p>
 */
class NumberEngineJsonFidelityTest
{
    private Map<String, Object> wire(String json)
    {
        return BoryJson.wire().fromJson(json, new TypeReference<Map<String, Object>>() {});
    }

    @Test
    void decimalKeepsScale()
    {
        Map<String, Object> now = wire("{\"ratio\":1.10,\"zero\":-0.00}");

        assertInstanceOf(BigDecimal.class, now.get("ratio"));
        assertEquals("1.10", String.valueOf(now.get("ratio")),
                "小数经 String.valueOf 的编码段文本漂移");
        assertInstanceOf(BigDecimal.class, now.get("zero"));
        assertEquals("0.00", String.valueOf(now.get("zero")),
                "负零小数应规范为 0.00（对齐迁移前编码段文本）");
    }

    @Test
    void integersMapToExpectedBoxedTypes()
    {
        Map<String, Object> now = wire("{\"small\":5,\"big\":1234567890123456789}");

        assertInstanceOf(Integer.class, now.get("small"));
        assertEquals(5, now.get("small"));
        assertInstanceOf(Long.class, now.get("big"));
        assertEquals("1234567890123456789", String.valueOf(now.get("big")));
    }

    /**
     * 登记残差：科学计数法字面量保持 BigDecimal 形态（{@code 1E+3}），不归一为
     * "1000.0"。现网映射配置为常规十进制/字符串，出现科学计数属配置病态形态，
     * 不做归一（归一会连带破坏 1.10 的尾零保留）。
     */
    @Test
    void exponentialNotationDriftIsRegisteredNotSilent()
    {
        Map<String, Object> now = wire("{\"v\":1e3}");

        assertInstanceOf(BigDecimal.class, now.get("v"));
        assertEquals(new BigDecimal("1E+3"), now.get("v"));
        assertEquals("1E+3", String.valueOf(now.get("v")));
    }

    @Test
    void blankAndNullLiteralParseToNull()
    {
        assertNull(wire(""));
        assertNull(wire(null));
    }
}
