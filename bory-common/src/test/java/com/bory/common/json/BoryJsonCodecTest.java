package com.bory.common.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.common.core.domain.entity.DictData;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * BORY 统一 JSON 编解码层测试（JSON-06.3 J-001 ~ J-012）。
 *
 * <p>WEB 与 Spring 管理的 mapper 使用同一套数据规则（null 字段照常输出），
 * 仅缺少 Spring Boot 的配置项，因此这里不验证 spring.jackson.* 配置。</p>
 */
class BoryJsonCodecTest
{
    private static final JsonMapper WEB = BoryJsonMappers.apply(JsonMapper.builder()).build();

    private static final BoryJsonCodec CODEC = new JacksonBoryJsonCodec(WEB, BoryJsonMappers.newCompactMapper());

    private static final String SECRET = "6222020200112345678";

    enum Status
    {
        NORMAL, DISABLED
    }

    record Inner(String city)
    {
    }

    record Outer(Inner inner, String name)
    {
    }

    record Named(@JsonProperty("user_name") String userName)
    {
    }

    record PlainLong(Long qty, long total)
    {
    }

    record Money(BigDecimal amount)
    {
    }

    record TimeSample(
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime annotated,
            LocalDate day,
            LocalDateTime plain)
    {
    }

    record State(Status status)
    {
    }

    record DictVo(String dictLabel, Long dictCode)
    {
    }

    @Test
    void J001_普通对象_嵌套对象_字段命名_符合既有契约()
    {
        DictData dict = new DictData();
        dict.setDictCode(1987654321098765432L);
        dict.setDictSort(1L);
        dict.setDictLabel("男");
        dict.setDictValue("1");

        JsonNode node = CODEC.readTree(WEB.writeValueAsString(dict));
        assertEquals("1987654321098765432", node.path("dictCode").asString(), "真实实体 Long ID 输出为字符串");
        assertEquals("1", node.path("dictSort").asString(), "真实实体普通 Long 在现有规则下同样为字符串");
        assertEquals("男", node.path("dictLabel").asString());

        assertEquals("{\"inner\":{\"city\":\"苏州\"},\"name\":\"bory\"}", CODEC.toJson(new Outer(new Inner("苏州"), "bory")));
        assertEquals("{\"user_name\":\"bory\"}", CODEC.toJson(new Named("bory")), "JsonProperty 字段名保持不变");
    }

    @Test
    void J002_普通Long_在现有全局规则下输出字符串()
    {
        // 现有规则：所有包装型 Long 输出字符串，原始类型 long 输出数字
        assertEquals("{\"qty\":\"100\",\"total\":200}", CODEC.toJson(new PlainLong(100L, 200L)));
    }

    @Test
    void J007_BigDecimal_精度与尾零不变()
    {
        assertEquals("{\"amount\":0.10}", CODEC.toJson(new Money(new BigDecimal("0.10"))));
        assertEquals("{\"amount\":12345678901234567.89}",
                CODEC.toJson(new Money(new BigDecimal("12345678901234567.89"))));

        Money money = CODEC.fromJson("{\"amount\":12345678901234567.89}", Money.class);
        assertEquals(0, new BigDecimal("12345678901234567.89").compareTo(money.amount()));
    }

    @Test
    void J008_泛型集合_元素类型正确()
    {
        List<Map<String, Object>> list = CODEC.fromJson("[{\"k\":\"v\",\"n\":1}]",
                new BoryTypeReference<List<Map<String, Object>>>()
                {
                });
        assertEquals(1, list.size());
        Map<String, Object> element = assertInstanceOf(Map.class, list.get(0));
        assertEquals("v", element.get("k"));
        assertEquals(1, element.get("n"), "整数元素类型为 Integer");

        List<Long> longs = CODEC.fromJson("[1,\"2\"]", new BoryTypeReference<List<Long>>()
        {
        });
        assertEquals(List.of(1L, 2L), longs, "字符串元素可转为 Long");

        Map<String, BigDecimal> rates = CODEC.fromJson("{\"usd\":0.10}",
                new BoryTypeReference<Map<String, BigDecimal>>()
                {
                });
        assertEquals(new BigDecimal("0.10"), rates.get("usd"));
    }

    @Test
    void J009_日期时间_出参格式不变_入参兼容三种格式()
    {
        TimeSample sample = new TimeSample(
                LocalDateTime.of(2026, 12, 24, 18, 7, 25),
                LocalDate.of(2026, 12, 24),
                LocalDateTime.of(2026, 12, 24, 18, 7, 25));
        assertEquals("{\"annotated\":\"2026-12-24 18:07:25\",\"day\":\"2026-12-24\",\"plain\":\"2026-12-24T18:07:25\"}",
                CODEC.toJson(sample), "带注解为空格格式，未带注解保持 ISO 带 T（现状）");

        assertEquals(LocalDateTime.of(2026, 12, 24, 18, 7, 25),
                CODEC.fromJson("{\"plain\":\"2026-12-24 18:07:25\"}", TimeSample.class).plain());
        assertEquals(LocalDateTime.of(2026, 12, 24, 18, 7, 25),
                CODEC.fromJson("{\"plain\":\"2026-12-24T18:07:25\"}", TimeSample.class).plain());
        assertEquals(LocalDateTime.of(2026, 12, 24, 0, 0),
                CODEC.fromJson("{\"plain\":\"2026-12-24\"}", TimeSample.class).plain());
        assertEquals("{\"status\":\"NORMAL\"}", CODEC.toJson(new State(Status.NORMAL)), "枚举按名称输出");
        assertEquals(Status.DISABLED, CODEC.fromJson("{\"status\":\"DISABLED\"}", State.class).status());
    }

    @Test
    void J010_null_Web层保留_codec省略_List中的null元素保留()
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", null);
        map.put("age", 1);
        assertEquals("{\"name\":null,\"age\":1}", WEB.writeValueAsString(map), "Web 层输出 null");
        assertEquals("{\"age\":1}", CODEC.toJson(map), "codec 省略 null");

        assertEquals("[\"a\",null]", CODEC.toJson(Arrays.asList("a", null)), "List 中的 null 元素保留");

        Map<String, Object> outer = new LinkedHashMap<>();
        outer.put("n", null);
        outer.put("list", Arrays.asList("a", null));
        assertEquals("{\"list\":[\"a\",null]}", CODEC.toJson(outer), "嵌套结构：null 条目省略，List 的 null 元素保留");
        assertEquals("{\"inner\":null,\"name\":\"bory\"}", WEB.writeValueAsString(new Outer(null, "bory")));
        assertEquals("{\"name\":\"bory\"}", CODEC.toJson(new Outer(null, "bory")), "对象的 null 字段省略");
        assertEquals("null", CODEC.toJson(null));
        assertNull(CODEC.fromJson(null, DictData.class));
        assertNull(CODEC.fromJson("  ", DictData.class));
    }

    @Test
    void J011_非法JSON_统一异常_保留原因_不含输入原文()
    {
        String bad = "{\"bankAccountNo\":\"" + SECRET + "\",\"amount\":abc}";
        assertFalse(CODEC.isValid(bad));

        BoryJsonException ex = assertThrows(BoryJsonException.class, () -> CODEC.fromJson(bad, DictData.class));
        assertEquals("deserialize", ex.getAction());
        assertEquals(DictData.class, ex.getTargetType());
        assertTrue(ex.getCause() != null, "保留原始异常");

        StringWriter trace = new StringWriter();
        ex.printStackTrace(new PrintWriter(trace));
        assertFalse(trace.toString().contains(SECRET), "异常信息与堆栈不含敏感原文");
        assertTrue(ex.getSafeMessage().contains("DictData"));
    }

    @Test
    void J012_未知字段_按现有策略忽略_不实例化未登记类型()
    {
        DictData dict = CODEC.fromJson("{\"dictLabel\":\"x\",\"notExist\":1}", DictData.class);
        assertEquals("x", dict.getDictLabel());

        DictData spoofed = CODEC.fromJson("{\"dictLabel\":\"y\",\"@class\":\"java.lang.Runtime\"}", DictData.class);
        assertEquals("y", spoofed.getDictLabel(), "类型字段只被当作未知字段，不触发多态实例化");
    }

    @Test
    void 对象转换_实体转VO()
    {
        DictData dict = new DictData();
        dict.setDictCode(1987654321098765432L);
        dict.setDictLabel("男");

        DictVo vo = CODEC.convert(dict, DictVo.class);
        assertEquals("男", vo.dictLabel());
        assertEquals(1987654321098765432L, vo.dictCode());
        assertThrows(BoryJsonException.class, () -> CODEC.convert("not-an-object", DictVo.class));
    }

    @Test
    void 树模型_只读遍历()
    {
        JsonNode node = CODEC.readTree("{\"a\":{\"b\":[1,2]}}");
        assertEquals(2, node.path("a").path("b").size());
        assertTrue(CODEC.readTree("  ") == null);
        assertNotEquals(0, BoryJson.codec().toJson(node).length());
    }
}
