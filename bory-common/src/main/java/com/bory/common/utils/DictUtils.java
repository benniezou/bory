package com.bory.common.utils;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.core.service.DictDataReadThrough;
import com.bory.common.json.BoryJson;
import com.bory.common.utils.spring.SpringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.type.TypeReference;

/**
 * 字典工具类
 * 
 * @author bory
 */
public class DictUtils
{
    private static final Logger log = LoggerFactory.getLogger(DictUtils.class);

    /**
     * 分隔符
     */
    public static final String SEPARATOR = ",";

    /**
     * 设置字典缓存
     * 
     * @param key 参数键
     * @param dictDatas 字典数据列表
     */
    public static void setDictCache(String key, List<DictData> dictDatas)
    {
        RedisCache redisCache = SpringUtils.getBean(RedisCache.class);
        if (StringUtils.isEmpty(dictDatas))
        {
            evictDictCache(key);
            try
            {
                redisCache.setCacheObject(getNilCacheKey(key), "1",
                        CacheConstants.CACHE_NEGATIVE_TTL_MINUTES, TimeUnit.MINUTES);
            }
            catch (Exception e)
            {
                log.warn("字典负缓存写入失败，dictType={}", key, e);
            }
            return;
        }
        try
        {
            redisCache.setCacheObject(getCacheKey(key), dictDatas,
                    CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
        }
        catch (Exception e)
        {
            log.error("字典缓存写入失败，已删除旧缓存待读路径回源重建，dictType={}", key, e);
            evictDictCache(key);
            return;
        }
        try
        {
            redisCache.deleteObject(getNilCacheKey(key));
        }
        catch (Exception e)
        {
            log.warn("字典负缓存标记清理失败，dictType={}", key, e);
        }
    }

    /**
     * 是否命中字典负缓存（空结果短 TTL 标记，防未知类型穿透）
     * 
     * @param key 参数键
     * @return true=负缓存命中
     */
    public static boolean isDictNegativeCached(String key)
    {
        return Boolean.TRUE.equals(SpringUtils.getBean(RedisCache.class).hasKey(getNilCacheKey(key)));
    }

    /**
     * 获取字典缓存
     * 
     * @param key 参数键
     * @return dictDatas 字典数据列表
     */
    public static List<DictData> getDictCache(String key)
    {
        // B5：双读切换后缓存值可能是 typed 元素或 Map 元素的任意 List 形状，统一走 codec.convert；
        // 非 List 形状按未命中处理（旧实现是直接强转缓存数组类型抛 CCE）
        Object arrayCache = SpringUtils.getBean(RedisCache.class).getCacheObject(getCacheKey(key));
        if (arrayCache instanceof List<?> raw)
        {
            return BoryJson.codec().convert(raw, new TypeReference<List<DictData>>() {});
        }
        return null;
    }

    /**
     * 获取字典缓存，未命中时经读穿透入口回源并重填缓存（TTL 过期窗口内不回源会静默得到空值）
     * 
     * @param key 参数键
     * @return dictDatas 字典数据列表
     */
    public static List<DictData> getDictCacheWithReload(String key)
    {
        List<DictData> dictDatas = getDictCache(key);
        if (StringUtils.isNotEmpty(dictDatas))
        {
            return dictDatas;
        }
        if (isDictNegativeCached(key))
        {
            return null;
        }
        return SpringUtils.getBean(DictDataReadThrough.class).selectDictDataByType(key);
    }

    /**
     * 根据字典类型和字典值获取字典标签
     * 
     * @param dictType 字典类型
     * @param dictValue 字典值
     * @return 字典标签
     */
    public static String getDictLabel(String dictType, String dictValue)
    {
        if (StringUtils.isEmpty(dictValue))
        {
            return StringUtils.EMPTY;
        }
        return getDictLabel(dictType, dictValue, SEPARATOR);
    }

    /**
     * 根据字典类型和字典标签获取字典值
     * 
     * @param dictType 字典类型
     * @param dictLabel 字典标签
     * @return 字典值
     */
    public static String getDictValue(String dictType, String dictLabel)
    {
        if (StringUtils.isEmpty(dictLabel))
        {
            return StringUtils.EMPTY;
        }
        return getDictValue(dictType, dictLabel, SEPARATOR);
    }

    /**
     * 根据字典类型和字典值获取字典标签
     * 
     * @param dictType 字典类型
     * @param dictValue 字典值
     * @param separator 分隔符
     * @return 字典标签
     */
    public static String getDictLabel(String dictType, String dictValue, String separator)
    {
        return getDictLabel(dictType, dictValue, separator, false);
    }

    /**
     * 根据字典类型和字典值获取字典标签
     * 
     * @param dictType 字典类型
     * @param dictValue 字典值
     * @param separator 分隔符
     * @param reload 缓存未命中时是否回源
     * @return 字典标签
     */
    public static String getDictLabel(String dictType, String dictValue, String separator, boolean reload)
    {
        List<DictData> datas = reload ? getDictCacheWithReload(dictType) : getDictCache(dictType);
        if (StringUtils.isNull(datas) || StringUtils.isEmpty(dictValue))
        {
            return StringUtils.EMPTY;
        }
        Map<String, String> dictMap = datas.stream().collect(HashMap::new, (map, dict) -> map.put(dict.getDictValue(), dict.getDictLabel()), Map::putAll);
        if (!StringUtils.contains(dictValue, separator))
        {
            return dictMap.getOrDefault(dictValue, StringUtils.EMPTY);
        }
        StringBuilder labelBuilder = new StringBuilder();
        for (String seperatedValue : dictValue.split(separator))
        {
            if (dictMap.containsKey(seperatedValue))
            {
                labelBuilder.append(dictMap.get(seperatedValue)).append(separator);
            }
        }
        return StringUtils.removeEnd(labelBuilder.toString(), separator);
    }

    /**
     * 根据字典类型和字典标签获取字典值
     * 
     * @param dictType 字典类型
     * @param dictLabel 字典标签
     * @param separator 分隔符
     * @return 字典值
     */
    public static String getDictValue(String dictType, String dictLabel, String separator)
    {
        return getDictValue(dictType, dictLabel, separator, false);
    }

    /**
     * 根据字典类型和字典标签获取字典值
     * 
     * @param dictType 字典类型
     * @param dictLabel 字典标签
     * @param separator 分隔符
     * @param reload 缓存未命中时是否回源
     * @return 字典值
     */
    public static String getDictValue(String dictType, String dictLabel, String separator, boolean reload)
    {
        List<DictData> datas = reload ? getDictCacheWithReload(dictType) : getDictCache(dictType);
        if (StringUtils.isNull(datas) || StringUtils.isEmpty(dictLabel))
        {
            return StringUtils.EMPTY;
        }
        Map<String, String> dictMap = datas.stream().collect(HashMap::new, (map, dict) -> map.put(dict.getDictLabel(), dict.getDictValue()), Map::putAll);
        if (!StringUtils.contains(dictLabel, separator))
        {
            return dictMap.getOrDefault(dictLabel, StringUtils.EMPTY);
        }
        StringBuilder valueBuilder = new StringBuilder();
        for (String seperatedValue : dictLabel.split(separator))
        {
            if (dictMap.containsKey(seperatedValue))
            {
                valueBuilder.append(dictMap.get(seperatedValue)).append(separator);
            }
        }
        return StringUtils.removeEnd(valueBuilder.toString(), separator);
    }

    /**
     * 根据字典类型获取字典所有值
     *
     * @param dictType 字典类型
     * @return 字典值
     */
    public static String getDictValues(String dictType)
    {
        StringBuilder propertyString = new StringBuilder();
        List<DictData> datas = getDictCache(dictType);
        if (StringUtils.isNull(datas))
        {
            return StringUtils.EMPTY;
        }
        for (DictData dict : datas)
        {
            propertyString.append(dict.getDictValue()).append(SEPARATOR);
        }
        return StringUtils.stripEnd(propertyString.toString(), SEPARATOR);
    }

    /**
     * 根据字典类型获取字典所有标签
     *
     * @param dictType 字典类型
     * @return 字典值
     */
    public static String getDictLabels(String dictType)
    {
        return getDictLabels(dictType, false);
    }

    /**
     * 根据字典类型获取字典所有标签
     *
     * @param dictType 字典类型
     * @param reload 缓存未命中时是否回源
     * @return 字典值
     */
    public static String getDictLabels(String dictType, boolean reload)
    {
        StringBuilder propertyString = new StringBuilder();
        List<DictData> datas = reload ? getDictCacheWithReload(dictType) : getDictCache(dictType);
        if (StringUtils.isNull(datas))
        {
            return StringUtils.EMPTY;
        }
        for (DictData dict : datas)
        {
            propertyString.append(dict.getDictLabel()).append(SEPARATOR);
        }
        return StringUtils.stripEnd(propertyString.toString(), SEPARATOR);
    }

    /**
     * 删除指定字典缓存
     * 
     * @param key 字典键
     */
    public static void removeDictCache(String key)
    {
        SpringUtils.getBean(RedisCache.class).deleteObject(getCacheKey(key));
    }

    /**
     * 清空字典缓存
     */
    public static void clearDictCache()
    {
        RedisCache redisCache = SpringUtils.getBean(RedisCache.class);
        Collection<String> keys = redisCache.scanKeys(CacheConstants.SYS_DICT_KEY + "*");
        redisCache.deleteObject(keys);
        Collection<String> nilKeys = redisCache.scanKeys(CacheConstants.SYS_DICT_NIL_KEY + "*");
        redisCache.deleteObject(nilKeys);
    }

    private static void evictDictCache(String key)
    {
        try
        {
            SpringUtils.getBean(RedisCache.class).deleteObject(getCacheKey(key));
        }
        catch (Exception e)
        {
            log.error("字典缓存清理失败，dictType={}", key, e);
        }
    }

    private static String getNilCacheKey(String key)
    {
        return CacheConstants.SYS_DICT_NIL_KEY + key;
    }

    /**
     * 设置cache key
     * 
     * @param configKey 参数键
     * @return 缓存键key
     */
    public static String getCacheKey(String configKey)
    {
        return CacheConstants.SYS_DICT_KEY + configKey;
    }
}
