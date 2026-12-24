package com.bory.framework.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.common.json.BoryJsonMappers;

/**
 * Jackson 序列化配置
 *
 * @author bory
 */
@Configuration
public class JacksonConfig
{
    /**
     * 应用 BORY 统一 JSON 数据规则（定义见 BoryJsonModule，行为与迁移前一致）：
     *
     * 1. 包装类型 Long 统一序列化为 JSON 字符串。雪花ID为19位，超出 JS Number.MAX_SAFE_INTEGER（2^53-1），
     *    以 JSON number 下发会在浏览器 JSON.parse 时被舍入，导致按ID查询、回传、重跑等操作对不上。
     *    仅注册包装类型 Long；原始类型 long（分页 total、进度 totalRows、expireAt 等数值语义字段）
     *    保持 JSON number，避免影响分页组件与前端数值计算。
     * 2. LocalDateTime 入参兼容 "yyyy-MM-dd HH:mm:ss"、ISO-8601（带 T）及纯日期三种格式。
     */
    @Bean
    public JsonMapperBuilderCustomizer boryJsonCustomizer()
    {
        return BoryJsonMappers::apply;
    }
}
