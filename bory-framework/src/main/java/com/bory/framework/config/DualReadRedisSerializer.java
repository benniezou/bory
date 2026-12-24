package com.bory.framework.config;

import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

/**
 * 双读序列化器：写走 {@link BoryRedisJsonSerializer}（Jackson），读先 Jackson、失败回退
 * {@link FastJson2JsonRedisSerializer}（存量格式）——fastjson2迁移 B3 窗口期的过渡装配。
 *
 * <p>键名不动、TTL 自然换代：回退命中计数 {@link #getFallbackCount()} 连续收敛到 0 即可切
 * 纯 Jackson（去掉本类）。回退计数只记录字节流里出现的 {@code @type} 类名（白名单类名属安全
 * 信息），绝不记录值内容——缓存值可能携带业务文本。</p>
 *
 * @author bory
 */
public class DualReadRedisSerializer implements RedisSerializer<Object>
{
    private static final Logger log = LoggerFactory.getLogger(DualReadRedisSerializer.class);

    private static final Pattern TYPE_ID = Pattern.compile("\"@type\"\\s*:\\s*\"([^\"]+)\"");

    private final BoryRedisJsonSerializer jacksonSerializer;

    private final FastJson2JsonRedisSerializer<Object> legacySerializer;

    private final AtomicLong fallbackCount = new AtomicLong();

    public DualReadRedisSerializer()
    {
        this(new BoryRedisJsonSerializer(), new FastJson2JsonRedisSerializer<>(Object.class));
    }

    public DualReadRedisSerializer(BoryRedisJsonSerializer jacksonSerializer,
            FastJson2JsonRedisSerializer<Object> legacySerializer)
    {
        this.jacksonSerializer = jacksonSerializer;
        this.legacySerializer = legacySerializer;
    }

    @Override
    public byte[] serialize(Object value) throws SerializationException
    {
        return jacksonSerializer.serialize(value);
    }

    @Override
    public Object deserialize(byte[] bytes) throws SerializationException
    {
        try
        {
            return jacksonSerializer.deserialize(bytes);
        }
        catch (SerializationException jacksonFailure)
        {
            Object legacy = legacySerializer.deserialize(bytes);
            recordFallback(bytes, jacksonFailure);
            return legacy;
        }
    }

    /** 窗口观测点：回退命中次数（按 @type 类名分类打一次 WARN，计数始终累加） */
    public long getFallbackCount()
    {
        return fallbackCount.get();
    }

    private void recordFallback(byte[] bytes, SerializationException jacksonFailure)
    {
        fallbackCount.incrementAndGet();
        String typeId = firstTypeId(bytes);
        if (fallbackCount.get() == 1L)
        {
            log.warn("Redis 存量格式回退读取命中（@type={}），Jackson 侧原因: {}",
                    typeId, jacksonFailure.getMessage());
        }
    }

    private static String firstTypeId(byte[] bytes)
    {
        Matcher m = TYPE_ID.matcher(new String(bytes, BoryRedisJsonSerializer.DEFAULT_CHARSET));
        return m.find() ? m.group(1) : "<none>";
    }
}
