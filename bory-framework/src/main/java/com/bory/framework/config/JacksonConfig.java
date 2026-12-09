package com.bory.framework.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Jackson 序列化配置
 *
 * @author bory
 */
@Configuration
public class JacksonConfig
{
    /**
     * 将包装类型 Long 统一序列化为 JSON 字符串
     *
     * 雪花ID为19位，超出 JS Number.MAX_SAFE_INTEGER（2^53-1），
     * 以 JSON number 下发会在浏览器 JSON.parse 时被舍入，
     * 导致按ID查询、回传、重跑等操作对不上。
     *
     * 仅注册包装类型 Long；原始类型 long（分页 total、进度 totalRows、expireAt 等
     * 数值语义字段）保持 JSON number，避免影响分页组件与前端数值计算。
     */
    @Bean
    public JsonMapperBuilderCustomizer longToStringCustomizer()
    {
        return builder -> {
            SimpleModule module = new SimpleModule("BoryJacksonModule");
            module.addSerializer(Long.class, ToStringSerializer.instance);
            module.addDeserializer(LocalDateTime.class, new FlexibleLocalDateTimeDeserializer());
            builder.addModule(module);
        };
    }

    /**
     * 兼容 "yyyy-MM-dd HH:mm:ss"、ISO-8601（带 T）及纯日期三种时间入参。
     *
     * Jackson 3 的 JsonMapper 不读取 com.fasterxml.jackson.annotation.JsonFormat，
     * DTO 上的格式注解在运行时被忽略，因此在全局注册柔性反序列化器。
     */
    static class FlexibleLocalDateTimeDeserializer extends StdDeserializer<LocalDateTime>
    {
        private static final DateTimeFormatter SPACE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        FlexibleLocalDateTimeDeserializer()
        {
            super(LocalDateTime.class);
        }

        @Override
        public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt)
        {
            String text = p.getValueAsString();
            if (text == null || text.isBlank())
            {
                return null;
            }
            text = text.trim();
            if (text.indexOf('T') > 0)
            {
                return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            }
            if (text.length() == 10)
            {
                return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay();
            }
            return LocalDateTime.parse(text, SPACE_FORMAT);
        }
    }
}