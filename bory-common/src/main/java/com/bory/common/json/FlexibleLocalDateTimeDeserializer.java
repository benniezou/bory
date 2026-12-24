package com.bory.common.json;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;

/**
 * 兼容 "yyyy-MM-dd HH:mm:ss"、ISO-8601（带 T）及纯日期三种时间入参。
 *
 * <p>柔性反序列化器用于未注解字段与 ISO 变体的兼容兜底。
 * 原实现位于 bory-framework 的 JacksonConfig，因 bory-common 的编解码层需要复用而迁至此处，行为未变。</p>
 *
 * @author bory
 */
public class FlexibleLocalDateTimeDeserializer extends StdDeserializer<LocalDateTime>
{
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter SPACE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public FlexibleLocalDateTimeDeserializer()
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
