package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.bory.common.core.domain.entity.DictData;
import tools.jackson.databind.json.JsonMapper;

/**
 * JSON-06.3.4：Spring 容器集成测试，确认 Spring Boot 管理的 JsonMapper 应用统一数据规则。
 */
class JacksonConfigTest
{
    @Test
    void Spring管理的JsonMapper应用统一数据规则()
    {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext())
        {
            context.register(JacksonAutoConfiguration.class, JacksonConfig.class);
            context.refresh();

            JsonMapper springMapper = context.getBean(JsonMapper.class);
            assertNotNull(springMapper);

            DictData dict = new DictData();
            dict.setDictCode(1987654321098765432L);
            assertEquals("1987654321098765432", springMapper.readTree(springMapper.writeValueAsString(dict))
                    .path("dictCode").asString(), "包装类型 Long 输出为字符串");

            Map<String, Object> map = new LinkedHashMap<>();
            map.put("name", null);
            map.put("age", 1);
            assertEquals("{\"name\":null,\"age\":1}", springMapper.writeValueAsString(map), "Web 层保留 null");
        }
    }
}
