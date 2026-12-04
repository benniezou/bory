package com.bory.framework.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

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
            SimpleModule module = new SimpleModule("LongToStringModule");
            module.addSerializer(Long.class, ToStringSerializer.instance);
            builder.addModule(module);
        };
    }
}