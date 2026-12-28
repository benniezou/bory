package com.bory.common.core.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;

/**
 * N-52：RedisCache 只暴露 SCAN 遍历，不再暴露裸 KEYS。
 */
class RedisCacheScanKeysTest
{
    @Test
    @SuppressWarnings("unchecked")
    void scanKeysWalksCursorAndNeverIssuesKeysCommand()
    {
        RedisTemplate<String, Object> template = mock(RedisTemplate.class);
        Cursor<String> cursor = mock(Cursor.class);
        when(cursor.hasNext()).thenReturn(true, true, false);
        when(cursor.next()).thenReturn("sys_dict:a", "sys_dict:b");
        when(template.scan(any(ScanOptions.class))).thenReturn(cursor);
        RedisCache cache = new RedisCache();
        cache.redisTemplate = template;

        assertEquals(List.of("sys_dict:a", "sys_dict:b"), cache.scanKeys("sys_dict:*"));

        ArgumentCaptor<ScanOptions> options = ArgumentCaptor.forClass(ScanOptions.class);
        verify(template).scan(options.capture());
        assertEquals("sys_dict:*", options.getValue().getPattern());
        assertEquals(1000L, options.getValue().getCount().longValue());
        verify(cursor).close();
        verify(template, never()).keys(anyString());
    }

    @Test
    void redisCacheNoLongerExposesKeysMethod()
    {
        assertThrows(NoSuchMethodException.class, () -> RedisCache.class.getMethod("keys", String.class));
    }
}
