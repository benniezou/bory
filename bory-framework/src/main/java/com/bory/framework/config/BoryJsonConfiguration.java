package com.bory.framework.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.common.json.BoryJsonCodec;
import com.bory.common.json.BoryJsonMappers;
import com.bory.common.json.JacksonBoryJsonCodec;
import tools.jackson.databind.json.JsonMapper;

/**
 * BORY 统一 JSON 编解码入口的 Spring 装配。
 *
 * <p>不重新定义全局 JsonMapper，也不覆盖 Spring MVC 的 JSON 转换器：
 * 读取与转换直接复用 Spring Boot 管理的 JsonMapper。</p>
 *
 * @author bory
 */
@Configuration(proxyBeanMethods = false)
public class BoryJsonConfiguration
{
    @Bean
    public BoryJsonCodec boryJsonCodec(JsonMapper jsonMapper)
    {
        return new JacksonBoryJsonCodec(jsonMapper, BoryJsonMappers.newCompactMapper());
    }
}
