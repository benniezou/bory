package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.bory.common.core.domain.entity.DictData;
import com.bory.common.json.BoryJsonCodec;
import tools.jackson.databind.json.JsonMapper;

/**
 * JSON-06.3.4：Spring 容器集成测试，确认编解码器由 Spring Boot 管理的 JsonMapper 构造。
 */
class BoryJsonConfigurationTest
{
    @Test
    void 编解码器复用Spring管理的JsonMapper()
    {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext())
        {
            context.register(JacksonAutoConfiguration.class, JacksonConfig.class, BoryJsonConfiguration.class);
            context.refresh();

            JsonMapper springMapper = context.getBean(JsonMapper.class);
            BoryJsonCodec codec = context.getBean(BoryJsonCodec.class);
            assertNotNull(codec);

            DictData dict = new DictData();
            dict.setDictCode(1987654321098765432L);
            assertEquals("1987654321098765432", springMapper.readTree(springMapper.writeValueAsString(dict))
                    .path("dictCode").asString(), "Spring 管理的 mapper 应用了统一数据规则");

            Map<String, Object> map = new LinkedHashMap<>();
            map.put("name", null);
            map.put("age", 1);
            assertEquals("{\"name\":null,\"age\":1}", springMapper.writeValueAsString(map), "Web 层保留 null");
            assertEquals("{\"age\":1}", codec.toJson(map), "codec 省略 null");

            DictData parsed = codec.fromJson("{\"dictCode\":1987654321098765432,\"dictLabel\":\"男\"}", DictData.class);
            assertEquals("男", parsed.getDictLabel());
            assertEquals(1987654321098765432L, parsed.getDictCode());
        }
    }
}
