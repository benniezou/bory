package com.bory.framework.config;

import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

import com.bory.common.constant.Constants;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.DatabindContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

/**
 * Redis 值序列化（Jackson 侧，fastjson2迁移 B3）。
 *
 * <p>与 {@link FastJson2JsonRedisSerializer} 对齐的三点契约：UTF-8 字节、bean 类型信息写为
 * {@code @type} 属性、反序列化按显式类白名单收敛（START-06-03，禁止按包前缀放行）。
 * 白名单由 {@link Constants#JSON_WHITELIST_STR} 程序化生成，不复制清单。</p>
 *
 * <p>类型校验比 fastjson2 更严一层：除白名单类外，只放行「运行时类型与声明类型相同」的回读
 * （缓存往返本身不需要多态）与固定的 java.util 容器实现/Date；其余一律 DENIED。
 * 顶层 List 实测形状（As.PROPERTY 下容器类型 id 被省略、@type 落元素内，与 fastjson2 同位），
 * 但存量字节仍有字段级格式差（fastjson2 特有字面量 Jackson 直读报错，B3-pre 用例
 * {@code readsLegacy*} 逐类实测命中回退），所以切换必须经 {@link DualReadRedisSerializer}，
 * 不能原子换。</p>
 *
 * <p>序列化规则独立于 WEB 主链路：不套 Long→String 全局模块（{@code User.userId} 的
 * 字符串落缓存由字段级 {@code @JsonSerialize(ToStringSerializer)} 保证，与现网一致），
 * 也不套 NON_NULL（缓存回读要求字段形状完整）。</p>
 *
 * @author bory
 */
public class BoryRedisJsonSerializer implements RedisSerializer<Object>
{
    public static final Charset DEFAULT_CHARSET = Charset.forName("UTF-8");

    /** 缓存值允许出现的容器实现与 Date（声明类型回读之外的固定豁免，精确类名而非包前缀） */
    private static final Set<String> ALLOWED_IMPLS = Set.of(
            "java.util.ArrayList", "java.util.LinkedList",
            "java.util.HashMap", "java.util.LinkedHashMap", "java.util.TreeMap",
            "java.util.HashSet", "java.util.LinkedHashSet",
            "java.util.concurrent.ConcurrentHashMap",
            "java.util.Date");

    private final JsonMapper mapper;

    public BoryRedisJsonSerializer()
    {
        this(newMapper());
    }

    public BoryRedisJsonSerializer(JsonMapper mapper)
    {
        this.mapper = mapper;
    }

    static JsonMapper newMapper()
    {
        return JsonMapper.builder()
                .activateDefaultTypingAsProperty(CacheTypeValidator.INSTANCE,
                        DefaultTyping.NON_FINAL, "@type")
                .build();
    }

    @Override
    public byte[] serialize(Object value) throws SerializationException
    {
        if (value == null)
        {
            return new byte[0];
        }
        try
        {
            return mapper.writeValueAsBytes(value);
        }
        catch (JacksonException e)
        {
            throw new SerializationException("Redis 序列化失败: " + e.getOriginalMessage(), e);
        }
    }

    @Override
    public Object deserialize(byte[] bytes) throws SerializationException
    {
        if (bytes == null || bytes.length <= 0)
        {
            return null;
        }
        try
        {
            return mapper.readValue(bytes, Object.class);
        }
        catch (JacksonException e)
        {
            throw new SerializationException("Redis 反序列化失败: " + e.getOriginalMessage(), e);
        }
    }

    /**
     * 显式类白名单 + 声明类型精确回读；未知类一律 DENIED（不落到 Jackson 默认解析）。
     */
    static final class CacheTypeValidator extends PolymorphicTypeValidator
    {
        private static final long serialVersionUID = 1L;

        static final CacheTypeValidator INSTANCE = new CacheTypeValidator();

        private static final Set<String> WHITELIST = Set.copyOf(Arrays.asList(Constants.JSON_WHITELIST_STR));

        @Override
        public Validity validateBaseType(DatabindContext context, JavaType baseType)
        {
            return Validity.INDETERMINATE;
        }

        @Override
        public Validity validateSubClassName(DatabindContext context, JavaType baseType, String subClassName)
        {
            if (WHITELIST.contains(subClassName) || ALLOWED_IMPLS.contains(subClassName))
            {
                return Validity.ALLOWED;
            }
            if (baseType.getRawClass().getName().equals(subClassName))
            {
                return Validity.ALLOWED;
            }
            return Validity.DENIED;
        }

        @Override
        public Validity validateSubType(DatabindContext context, JavaType baseType, JavaType subType)
        {
            return WHITELIST.contains(subType.getRawClass().getName())
                    || ALLOWED_IMPLS.contains(subType.getRawClass().getName())
                    || baseType.hasRawClass(subType.getRawClass()) ? Validity.ALLOWED : Validity.DENIED;
        }
    }
}
