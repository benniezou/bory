package com.bory.framework.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * redis配置
 * 
 * @author bory
 */
@Configuration
public class RedisConfig
{
    /** 值序列化器选择（fastjson2迁移 B3）：缺省 fastjson2 = 现行为；jackson-dual-read = 窗口态；jackson-only = 收敛态 */
    static final String SERIALIZER_MODE_PROPERTY = "bory.redis.serializer";

    @Bean
    @ConditionalOnProperty(name = SERIALIZER_MODE_PROPERTY, havingValue = "fastjson2", matchIfMissing = true)
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory)
    {
        return buildTemplate(connectionFactory, new FastJson2JsonRedisSerializer<>(Object.class));
    }

    @Bean
    @ConditionalOnProperty(name = SERIALIZER_MODE_PROPERTY, havingValue = "jackson-dual-read")
    public RedisTemplate<String, Object> jacksonDualReadRedisTemplate(RedisConnectionFactory connectionFactory)
    {
        return buildTemplate(connectionFactory, new DualReadRedisSerializer());
    }

    @Bean
    @ConditionalOnProperty(name = SERIALIZER_MODE_PROPERTY, havingValue = "jackson-only")
    public RedisTemplate<String, Object> jacksonOnlyRedisTemplate(RedisConnectionFactory connectionFactory)
    {
        return buildTemplate(connectionFactory, new BoryRedisJsonSerializer());
    }

    private RedisTemplate<String, Object> buildTemplate(RedisConnectionFactory connectionFactory,
            RedisSerializer<?> valueSerializer)
    {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // 使用StringRedisSerializer来序列化和反序列化redis的key值
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(valueSerializer);

        // Hash的key也采用StringRedisSerializer的序列化方式
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(valueSerializer);

        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public DefaultRedisScript<Long> limitScript()
    {
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        redisScript.setScriptText(limitScriptText());
        redisScript.setResultType(Long.class);
        return redisScript;
    }

    /**
     * 限流脚本
     */
    private String limitScriptText()
    {
        return "local key = KEYS[1]\n" +
                "local count = tonumber(ARGV[1])\n" +
                "local time = tonumber(ARGV[2])\n" +
                "local current = redis.call('get', key);\n" +
                "if current and tonumber(current) > count then\n" +
                "    return tonumber(current);\n" +
                "end\n" +
                "current = redis.call('incr', key)\n" +
                "if tonumber(current) == 1 then\n" +
                "    redis.call('expire', key, time)\n" +
                "end\n" +
                "return tonumber(current);";
    }
}
