package com.bory.common.core.redis;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.BoundSetOperations;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import com.bory.common.json.BoryJson;
import com.bory.common.exception.ServiceException;

/**
 * spring redis 工具类
 *
 * @author bory
 **/
@Component
public class RedisCache
{
    @Autowired
    public RedisTemplate<String, Object> redisTemplate;

    /**
     * 缓存基本的对象，Integer、String、实体类等
     *
     * @param key 缓存的键值
     * @param value 缓存的值
     */
    public <T> void setCacheObject(final String key, final T value)
    {
        redisTemplate.opsForValue().set(key, value);
    }

    /**
     * 缓存基本的对象，Integer、String、实体类等
     *
     * @param key 缓存的键值
     * @param value 缓存的值
     * @param timeout 时间
     * @param timeUnit 时间颗粒度
     */
    public <T> void setCacheObject(final String key, final T value, final Integer timeout, final TimeUnit timeUnit)
    {
        redisTemplate.opsForValue().set(key, value, Duration.of(timeout, timeUnit.toChronoUnit()));
    }

    /**
     * 设置有效时间
     *
     * @param key Redis键
     * @param timeout 超时时间
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout)
    {
        return expire(key, timeout, TimeUnit.SECONDS);
    }

    /**
     * 设置有效时间
     *
     * @param key Redis键
     * @param timeout 超时时间
     * @param unit 时间单位
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout, final TimeUnit unit)
    {
        return redisTemplate.expire(key, Duration.of(timeout, unit.toChronoUnit()));
    }

    /**
     * 获取有效时间
     *
     * @param key Redis键
     * @return 有效时间
     */
    public long getExpire(final String key)
    {
        return redisTemplate.getExpire(key);
    }

    /**
     * 判断 key是否存在
     *
     * @param key 键
     * @return true 存在 false不存在
     */
    public Boolean hasKey(String key)
    {
        return redisTemplate.hasKey(key);
    }

    /**
     * 获得缓存的基本对象。
     *
     * @param key 缓存键值
     * @return 缓存键值对应的数据
     */
    @SuppressWarnings("unchecked")
    public <T> T getCacheObject(final String key)
    {
        ValueOperations<String, Object> operation = redisTemplate.opsForValue();
        return (T) operation.get(key);
    }

    /**
     * 原子读取并删除缓存对象（一次性凭据如 OAuth2 待授权槽位），避免并发重复消费。
     *
     * @param key 缓存键值
     * @param <T> 值类型
     * @return 删除前的值，键不存在时返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> T getAndDeleteCacheObject(final String key)
    {
        ValueOperations<String, Object> operation = redisTemplate.opsForValue();
        return (T) operation.getAndDelete(key);
    }

    /**
     * 删除单个对象
     *
     * @param key
     */
    public boolean deleteObject(final String key)
    {
        return redisTemplate.delete(key);
    }

    /**
     * 删除集合对象
     *
     * @param collection 多个对象
     * @return
     */
    public boolean deleteObject(final Collection<String> collection)
    {
        return redisTemplate.delete(collection) > 0;
    }

    /**
     * 缓存List数据
     *
     * @param key 缓存的键值
     * @param dataList 待缓存的List数据
     * @return 缓存的对象
     */
    public <T> long setCacheList(final String key, final List<T> dataList)
    {
        Long count = redisTemplate.opsForList().rightPushAll(key, new ArrayList<Object>(dataList));
        return count == null ? 0 : count;
    }

    /**
     * 获得缓存的list对象
     *
     * @param key 缓存的键值
     * @param type 元素类型
     * @return 缓存键值对应的数据
     */
    public <T> List<T> getCacheList(final String key, final Class<T> type)
    {
        ListOperations<String, Object> operations = redisTemplate.opsForList();
        return convertList(operations.range(key, 0, -1), type, key);
    }

    /**
     * 缓存Set
     *
     * @param key 缓存键值
     * @param dataSet 缓存的数据
     * @return 缓存数据的对象
     */
    public BoundSetOperations<String, Object> setCacheSet(final String key, final Set<?> dataSet)
    {
        BoundSetOperations<String, Object> setOperation = redisTemplate.boundSetOps(key);
        for (Object item : dataSet)
        {
            setOperation.add(item);
        }
        return setOperation;
    }

    /**
     * 获得缓存的set
     *
     * @param key
     * @param type 元素类型
     * @return
     */
    public <T> Set<T> getCacheSet(final String key, final Class<T> type)
    {
        SetOperations<String, Object> operations = redisTemplate.opsForSet();
        Set<Object> members = operations.members(key);
        if (members == null)
        {
            return null;
        }
        Set<T> result = new LinkedHashSet<>(members.size());
        for (Object item : members)
        {
            result.add(convertValue(item, type, key));
        }
        return result;
    }

    /**
     * 缓存Map
     *
     * @param key
     * @param dataMap
     */
    public <T> void setCacheMap(final String key, final Map<String, T> dataMap)
    {
        if (dataMap != null) {
            HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
            opsForHash.putAll(key, dataMap);
        }
    }

    /**
     * 获得缓存的Map
     *
     * @param key
     * @param type 值类型
     * @return
     */
    public <T> Map<String, T> getCacheMap(final String key, final Class<T> type)
    {
        HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
        Map<String, Object> entries = opsForHash.entries(key);
        if (entries == null)
        {
            return null;
        }
        Map<String, T> result = new LinkedHashMap<>(entries.size());
        for (Map.Entry<String, Object> entry : entries.entrySet())
        {
            result.put(entry.getKey(), convertValue(entry.getValue(), type, key + "[" + entry.getKey() + "]"));
        }
        return result;
    }

    /**
     * 往Hash中存入数据
     *
     * @param key Redis键
     * @param hKey Hash键
     * @param value 值
     */
    public <T> void setCacheMapValue(final String key, final String hKey, final T value)
    {
        HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
        opsForHash.put(key, hKey, value);
    }

    /**
     * 获取Hash中的数据
     *
     * @param key Redis键
     * @param hKey Hash键
     * @param type 值类型
     * @return Hash中的对象
     */
    public <T> T getCacheMapValue(final String key, final String hKey, final Class<T> type)
    {
        HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
        return convertValue(opsForHash.get(key, hKey), type, key + "[" + hKey + "]");
    }

    /**
     * 获取多个Hash中的数据
     *
     * @param key Redis键
     * @param hKeys Hash键集合
     * @param type 值类型
     * @return Hash对象集合
     */
    public <T> List<T> getMultiCacheMapValue(final String key, final Collection<String> hKeys, final Class<T> type)
    {
        HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
        return convertList(opsForHash.multiGet(key, hKeys), type, key);
    }

    /**
     * 删除Hash中的某条数据
     *
     * @param key Redis键
     * @param hKey Hash键
     * @return 是否成功
     */
    public boolean deleteCacheMapValue(final String key, final String hKey)
    {
        HashOperations<String, String, Object> opsForHash = redisTemplate.opsForHash();
        return opsForHash.delete(key, hKey) > 0;
    }

    /**
     * 扫描匹配的键，使用 SCAN 增量遍历，避免 KEYS 在大键空间阻塞 Redis
     *
     * @param pattern 匹配模式
     * @return 键列表
     */
    public Collection<String> scanKeys(final String pattern)
    {
        List<String> matched = new ArrayList<>();
        ScanOptions options = ScanOptions.scanOptions().match(pattern).count(1000).build();
        try (Cursor<String> cursor = redisTemplate.scan(options))
        {
            while (cursor.hasNext())
            {
                matched.add(cursor.next());
            }
        }
        return matched;
    }

    private static <T> List<T> convertList(final List<Object> raw, final Class<T> type, final String key)
    {
        if (raw == null)
        {
            return null;
        }
        List<T> result = new ArrayList<>(raw.size());
        for (Object item : raw)
        {
            result.add(convertValue(item, type, key));
        }
        return result;
    }

    private static <T> T convertValue(final Object value, final Class<T> type, final String key)
    {
        if (value == null || type.isInstance(value))
        {
            return type.cast(value);
        }
        // B5：Map 谓词同时覆盖现网缓存对象与 Jackson Map（B3 双读切换后），不再依赖具体类型
        if (value instanceof Map && !CharSequence.class.isAssignableFrom(type)
                && !Collection.class.isAssignableFrom(type) && !Map.class.isAssignableFrom(type))
        {
            try
            {
                T converted = BoryJson.codec().convert(value, type);
                if (converted != null)
                {
                    return converted;
                }
            }
            catch (RuntimeException e)
            {
                throw new ServiceException("缓存值类型转换失败：key=" + key + "，期望类型=" + type.getName() + "，原因=" + e.getMessage());
            }
        }
        throw new ServiceException("缓存值类型不匹配：key=" + key + "，期望类型=" + type.getName() + "，实际类型=" + value.getClass().getName());
    }
}
