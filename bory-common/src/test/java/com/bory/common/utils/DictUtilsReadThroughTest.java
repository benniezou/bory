package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.core.service.DictDataReadThrough;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryTypeReference;
import com.bory.common.utils.spring.SpringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * 字典读穿透语义：reload 变体在缓存未命中时回源一次并返回回源结果，
 * 缓存命中不触发回源；不带 reload 的原方法保持仅读缓存（TTL 过期窗口内不改变既有行为）。
 */
class DictUtilsReadThroughTest
{
    private static final String DICT_TYPE = "qms_defect_level";

    private RedisCache redisCache;
    private DictDataReadThrough readThrough;

    @BeforeEach
    void setUp() throws Exception
    {
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        redisCache = mock(RedisCache.class);
        readThrough = mock(DictDataReadThrough.class);
        when(beanFactory.getBean(RedisCache.class)).thenReturn(redisCache);
        when(beanFactory.getBean(DictDataReadThrough.class)).thenReturn(readThrough);
        setBeanFactory(beanFactory);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        setBeanFactory(null);
    }

    @Test
    void reloadVariantUsesCacheAndSkipsReadThroughWhenHit()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(cacheArray());

        assertEquals("轻缺陷,重缺陷", DictUtils.getDictLabels(DICT_TYPE, true));
        assertEquals("轻缺陷", DictUtils.getDictLabel(DICT_TYPE, "1", DictUtils.SEPARATOR, true));
        verifyNoInteractions(readThrough);
    }

    @Test
    void reloadVariantFallsBackToReadThroughWhenCacheMisses()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(null);
        when(readThrough.selectDictDataByType(DICT_TYPE)).thenReturn(dictDatas());

        assertEquals("轻缺陷,重缺陷", DictUtils.getDictLabels(DICT_TYPE, true));
        verify(readThrough).selectDictDataByType(DICT_TYPE);
    }

    @Test
    void reloadVariantConvertsLabelToValueOnCacheMiss()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(null);
        when(readThrough.selectDictDataByType(DICT_TYPE)).thenReturn(dictDatas());

        assertEquals("2", DictUtils.getDictValue(DICT_TYPE, "重缺陷", DictUtils.SEPARATOR, true));
        verify(readThrough).selectDictDataByType(DICT_TYPE);
    }

    @Test
    void reloadVariantSupportsMultiValueConversion()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(null);
        when(readThrough.selectDictDataByType(DICT_TYPE)).thenReturn(dictDatas());

        assertEquals("轻缺陷,重缺陷", DictUtils.getDictLabel(DICT_TYPE, "1,2", DictUtils.SEPARATOR, true));
    }

    @Test
    void reloadVariantReturnsEmptyWhenReadThroughFindsNothing()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(null);
        when(readThrough.selectDictDataByType(DICT_TYPE)).thenReturn(null);

        assertEquals("", DictUtils.getDictLabels(DICT_TYPE, true));
        assertEquals("", DictUtils.getDictLabel(DICT_TYPE, "1", DictUtils.SEPARATOR, true));
        assertEquals("", DictUtils.getDictValue(DICT_TYPE, "轻缺陷", DictUtils.SEPARATOR, true));
    }

    @Test
    void legacyMethodsStayCacheOnlyOnMiss()
    {
        when(redisCache.getCacheObject(anyString())).thenReturn(null);

        assertEquals("", DictUtils.getDictLabels(DICT_TYPE));
        assertEquals("", DictUtils.getDictLabel(DICT_TYPE, "1"));
        assertEquals("", DictUtils.getDictValue(DICT_TYPE, "轻缺陷"));
        verify(readThrough, never()).selectDictDataByType(anyString());
    }

    private static List<Map<String, Object>> cacheArray()
    {
        return BoryJson.wire().fromJson(
                "[{\"dictLabel\":\"轻缺陷\",\"dictValue\":\"1\"},{\"dictLabel\":\"重缺陷\",\"dictValue\":\"2\"}]",
                new BoryTypeReference<List<Map<String, Object>>>() {});
    }

    private static List<DictData> dictDatas()
    {
        DictData mild = new DictData();
        mild.setDictLabel("轻缺陷");
        mild.setDictValue("1");
        DictData severe = new DictData();
        severe.setDictLabel("重缺陷");
        severe.setDictValue("2");
        return List.of(mild, severe);
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }
}
