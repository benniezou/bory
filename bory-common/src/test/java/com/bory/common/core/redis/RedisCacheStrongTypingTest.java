package com.bory.common.core.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.BoundSetOperations;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;

import com.bory.common.exception.ServiceException;

/**
 * N-57：RedisCache 强类型面受控——模板字段类型、告警抑制边界与集合读取显式转换。
 */
class RedisCacheStrongTypingTest
{
    private static final String TYPED_TEMPLATE =
            "org.springframework.data.redis.core.RedisTemplate<java.lang.String, java.lang.Object>";

    @Test
    void templateFieldIsTypedStringObject() throws Exception
    {
        Field field = RedisCache.class.getField("redisTemplate");
        assertEquals(TYPED_TEMPLATE, field.getGenericType().getTypeName());
    }

    @Test
    void rawtypesSuppressionRemovedFromClassLevel() throws IOException
    {
        String source = redisCacheSource();
        assertFalse(source.contains("rawtypes"), "RedisCache 不应保留 rawtypes 告警抑制");
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheObjectReturnsStoredInstance()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        doReturn(valueOps).when(template).opsForValue();
        Widget widget = new Widget(7L, "alpha");
        when(valueOps.get("k")).thenReturn(widget);

        assertSame(widget, cacheWith(template).getCacheObject("k"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getAndDeleteCacheObjectReturnsStoredInstance()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        doReturn(valueOps).when(template).opsForValue();
        Widget widget = new Widget(8L, "beta");
        when(valueOps.getAndDelete("k")).thenReturn(widget);

        assertSame(widget, cacheWith(template).getAndDeleteCacheObject("k"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheListConvertsJsonObjectsAndPreservesTypedInstances()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ListOperations<String, Object> listOps = mock(ListOperations.class);
        doReturn(listOps).when(template).opsForList();
        Map<String, Object> raw = jsonWidget(11L, "converted");
        Widget existing = new Widget(12L, "existing");
        when(listOps.range("list", 0, -1)).thenReturn(new ArrayList<Object>(List.of(raw, existing)));

        List<Widget> result = cacheWith(template).getCacheList("list", Widget.class);

        assertEquals(2, result.size());
        assertEquals(11L, result.get(0).getId());
        assertEquals("converted", result.get(0).getName());
        assertSame(existing, result.get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheListRejectsNonConvertibleElementWithKeyContext()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ListOperations<String, Object> listOps = mock(ListOperations.class);
        doReturn(listOps).when(template).opsForList();
        when(listOps.range("badlist", 0, -1)).thenReturn(new ArrayList<Object>(List.of(new ArrayList<>())));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheList("badlist", Widget.class));

        assertTrue(ex.getMessage().contains("key=badlist"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + ArrayList.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheListReturnsNullWhenAbsent()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ListOperations<String, Object> listOps = mock(ListOperations.class);
        doReturn(listOps).when(template).opsForList();
        when(listOps.range("missing", 0, -1)).thenReturn(null);

        assertNull(cacheWith(template).getCacheList("missing", Widget.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void setCacheListPushesElementsAndReturnsCount()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        ListOperations<String, Object> listOps = mock(ListOperations.class);
        doReturn(listOps).when(template).opsForList();
        Widget widget = new Widget(13L, "pushed");
        List<Widget> data = List.of(widget);
        when(listOps.rightPushAll("list", new ArrayList<Object>(data))).thenReturn(1L);

        long count = cacheWith(template).setCacheList("list", data);

        assertEquals(1L, count);
        verify(listOps).rightPushAll("list", new ArrayList<Object>(data));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheSetConvertsJsonObjects()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        SetOperations<String, Object> setOps = mock(SetOperations.class);
        doReturn(setOps).when(template).opsForSet();
        Map<String, Object> raw = jsonWidget(21L, "set-member");
        when(setOps.members("set")).thenReturn(new LinkedHashSet<Object>(List.of(raw)));

        Set<Widget> result = cacheWith(template).getCacheSet("set", Widget.class);

        assertEquals(1, result.size());
        Widget member = result.iterator().next();
        assertEquals(21L, member.getId());
        assertEquals("set-member", member.getName());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheSetRejectsNonConvertibleElementWithKeyContext()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        SetOperations<String, Object> setOps = mock(SetOperations.class);
        doReturn(setOps).when(template).opsForSet();
        when(setOps.members("badset")).thenReturn(new LinkedHashSet<Object>(List.of(new ArrayList<>())));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheSet("badset", Widget.class));

        assertTrue(ex.getMessage().contains("key=badset"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + ArrayList.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheSetReturnsNullWhenAbsent()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        SetOperations<String, Object> setOps = mock(SetOperations.class);
        doReturn(setOps).when(template).opsForSet();
        when(setOps.members("missing")).thenReturn(null);

        assertNull(cacheWith(template).getCacheSet("missing", Widget.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void setCacheSetAddsEveryElementThroughBoundOperations()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        BoundSetOperations<String, Object> boundOps = mock(BoundSetOperations.class);
        when(template.boundSetOps("set")).thenReturn(boundOps);
        Widget first = new Widget(22L, "first");
        Widget second = new Widget(23L, "second");

        BoundSetOperations<String, Object> returned = cacheWith(template).setCacheSet("set", Set.of(first, second));

        assertSame(boundOps, returned);
        verify(boundOps).add(first);
        verify(boundOps).add(second);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapConvertsJsonObjectValuesAndPreservesTypedInstances()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Map<String, Object> raw = jsonWidget(31L, "map-value");
        Widget existing = new Widget(32L, "typed-value");
        LinkedHashMap<String, Object> entries = new LinkedHashMap<>();
        entries.put("a", raw);
        entries.put("b", existing);
        when(hashOps.entries("map")).thenReturn(entries);

        Map<String, Widget> result = cacheWith(template).getCacheMap("map", Widget.class);

        assertEquals(2, result.size());
        assertEquals(31L, result.get("a").getId());
        assertEquals("map-value", result.get("a").getName());
        assertSame(existing, result.get("b"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapRejectsNonConvertibleValueWithEntryKey()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        LinkedHashMap<String, Object> entries = new LinkedHashMap<>();
        entries.put("bad", "oops");
        when(hashOps.entries("map")).thenReturn(entries);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheMap("map", Widget.class));

        assertTrue(ex.getMessage().contains("key=map[bad]"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + String.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapReturnsNullWhenAbsent()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        when(hashOps.entries("missing")).thenReturn(null);

        assertNull(cacheWith(template).getCacheMap("missing", Widget.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void setCacheMapPutsEntriesAndSkipsNullMap()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Widget widget = new Widget(33L, "cached");
        Map<String, Widget> data = Map.of("k", widget);
        RedisCache cache = cacheWith(template);

        cache.setCacheMap("map", data);
        cache.setCacheMap("ignored", null);

        verify(hashOps).putAll("map", data);
        verifyNoMoreInteractions(hashOps);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapValueConvertsJsonObjectAndPreservesTypedInstance()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Map<String, Object> raw = jsonWidget(41L, "hash-value");
        Widget existing = new Widget(42L, "typed-value");
        when(hashOps.get("map", "converted")).thenReturn(raw);
        when(hashOps.get("map", "typed")).thenReturn(existing);
        RedisCache cache = cacheWith(template);

        Widget converted = cache.getCacheMapValue("map", "converted", Widget.class);
        assertEquals(41L, converted.getId());
        assertEquals("hash-value", converted.getName());
        assertSame(existing, cache.getCacheMapValue("map", "typed", Widget.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapValueRejectsMismatchedValueWithEntryKey()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        when(hashOps.get("map", "bad")).thenReturn("oops");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheMapValue("map", "bad", Widget.class));

        assertTrue(ex.getMessage().contains("key=map[bad]"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + String.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapValueWrapsConversionFailureWithKeyContext()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Map<String, Object> broken = new LinkedHashMap<>();
        broken.put("id", "abc");
        broken.put("name", "x");
        when(hashOps.get("map", "broken")).thenReturn(broken);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheMapValue("map", "broken", Widget.class));

        assertTrue(ex.getMessage().contains("key=map[broken]"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("转换失败"), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getCacheMapValueRejectsMapForStringTarget()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        when(hashOps.get("map", "obj")).thenReturn(jsonWidget(51L, "text-target"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getCacheMapValue("map", "obj", String.class));

        assertTrue(ex.getMessage().contains("key=map[obj]"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + String.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + LinkedHashMap.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void setCacheMapValuePutsValue()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Widget widget = new Widget(43L, "single");

        cacheWith(template).setCacheMapValue("map", "hk", widget);

        verify(hashOps).put("map", "hk", widget);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getMultiCacheMapValueConvertsEachElement()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        Map<String, Object> raw = jsonWidget(61L, "multi");
        Widget existing = new Widget(62L, "existing");
        List<String> hKeys = List.of("h1", "h2", "h3");
        when(hashOps.multiGet("map", hKeys))
                .thenReturn(new ArrayList<Object>(Arrays.asList(raw, existing, null)));

        List<Widget> result = cacheWith(template).getMultiCacheMapValue("map", hKeys, Widget.class);

        assertEquals(3, result.size());
        assertEquals(61L, result.get(0).getId());
        assertEquals("multi", result.get(0).getName());
        assertSame(existing, result.get(1));
        assertNull(result.get(2));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getMultiCacheMapValueRejectsMismatchedElementWithKeyContext()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        List<String> hKeys = List.of("bad");
        when(hashOps.multiGet("badmap", hKeys)).thenReturn(new ArrayList<Object>(List.of("oops")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> cacheWith(template).getMultiCacheMapValue("badmap", hKeys, Widget.class));

        assertTrue(ex.getMessage().contains("key=badmap"), ex.getMessage());
        assertTrue(ex.getMessage().contains("期望类型=" + Widget.class.getName()), ex.getMessage());
        assertTrue(ex.getMessage().contains("实际类型=" + String.class.getName()), ex.getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getMultiCacheMapValueReturnsNullWhenAbsent()
    {
        RedisTemplate<String, Object> template = mockTemplate();
        HashOperations<String, String, Object> hashOps = mock(HashOperations.class);
        doReturn(hashOps).when(template).opsForHash();
        List<String> hKeys = List.of("h1");
        when(hashOps.multiGet("missing", hKeys)).thenReturn(null);

        assertNull(cacheWith(template).getMultiCacheMapValue("missing", hKeys, Widget.class));
    }

    private static Map<String, Object> jsonWidget(long id, String name)
    {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("id", id);
        raw.put("name", name);
        return raw;
    }

    @SuppressWarnings("unchecked")
    private static RedisTemplate<String, Object> mockTemplate()
    {
        return mock(RedisTemplate.class);
    }

    private static RedisCache cacheWith(RedisTemplate<String, Object> template)
    {
        RedisCache cache = new RedisCache();
        cache.redisTemplate = template;
        return cache;
    }

    private static String redisCacheSource() throws IOException
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            Path direct = current.resolve("src/main/java/com/bory/common/core/redis/RedisCache.java");
            if (Files.isRegularFile(direct))
            {
                return Files.readString(direct);
            }
            Path nested = current.resolve("bory-common/src/main/java/com/bory/common/core/redis/RedisCache.java");
            if (Files.isRegularFile(nested))
            {
                return Files.readString(nested);
            }
            current = current.getParent();
        }
        return fail("未找到 RedisCache.java 源码");
    }

    public static class Widget
    {
        private Long id;
        private String name;

        public Widget()
        {
        }

        public Widget(Long id, String name)
        {
            this.id = id;
            this.name = name;
        }

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getName()
        {
            return name;
        }

        public void setName(String name)
        {
            this.name = name;
        }
    }
}
