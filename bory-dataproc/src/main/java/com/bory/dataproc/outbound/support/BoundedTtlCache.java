package com.bory.dataproc.outbound.support;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * 有界 + 过期的最小内存表。
 *
 * <p>为什么不用 Caffeine：本仓 dataproc 没有直接依赖它（只有传递依赖），外呼网关的
 * 三张表（DNS 解析结果、租户配额、per-host 舱壁）都是「命中即取、可丢」的小结构，
 * 自己实现 60 行比给模块加一个编译期依赖更稳。
 *
 * <p>硬要求是<b>必须有界</b>：host 与 tenantId 都由调用方决定，
 * {@code ConcurrentHashMap} 不清理会随域名数量无限增长 —— 这是内存泄漏的经典形态。
 *
 * @author bory
 */
public final class BoundedTtlCache<K, V>
{
    private static final class Entry<V>
    {
        final V value;
        final long expireAtNanos;

        Entry(V value, long expireAtNanos)
        {
            this.value = value;
            this.expireAtNanos = expireAtNanos;
        }
    }

    private final int maxSize;
    private final long ttlNanos;
    /** accessOrder=true：命中也算「最近使用」，淘汰的是真正冷的那条 */
    private final LinkedHashMap<K, Entry<V>> map;

    public BoundedTtlCache(int maxSize, Duration ttl)
    {
        this.maxSize = Math.max(1, maxSize);
        this.ttlNanos = ttl == null ? Long.MAX_VALUE : Math.max(1L, ttl.toNanos());
        this.map = new LinkedHashMap<>(16, 0.75F, true)
        {
            @Override
            // 必须写全 BoundedTtlCache.Entry：这里的匿名类继承了 Map，裸 Entry 会解析成 Map.Entry
            protected boolean removeEldestEntry(Map.Entry<K, BoundedTtlCache.Entry<V>> eldest)
            {
                return size() > BoundedTtlCache.this.maxSize;
            }
        };
    }

    public V get(K key, Function<K, V> loader)
    {
        synchronized (this)
        {
            Entry<V> hit = map.get(key);
            if (hit != null && hit.expireAtNanos > System.nanoTime())
            {
                return hit.value;
            }
            V v = loader.apply(key);
            map.put(key, new Entry<>(v, System.nanoTime() + ttlNanos));
            return v;
        }
    }

    /** 原子条件写入：仅当 key 不存在或已过期时写入，返回 true 表示本次成功占位。 */
    public boolean putIfAbsent(K key, V value)
    {
        synchronized (this)
        {
            Entry<V> hit = map.get(key);
            if (hit != null && hit.expireAtNanos > System.nanoTime())
            {
                return false;
            }
            map.put(key, new Entry<>(value, System.nanoTime() + ttlNanos));
            return true;
        }
    }

    public V getIfPresent(K key)
    {
        synchronized (this)
        {
            Entry<V> hit = map.get(key);
            if (hit == null)
            {
                return null;
            }
            if (hit.expireAtNanos <= System.nanoTime())
            {
                map.remove(key);
                return null;
            }
            return hit.value;
        }
    }

    public int size()
    {
        synchronized (this)
        {
            return map.size();
        }
    }

    public int maxSize()
    {
        return maxSize;
    }

    public void clear()
    {
        synchronized (this)
        {
            map.clear();
        }
    }
}
