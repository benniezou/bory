package com.bory.web.controller.monitor.ops;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.utils.StringUtils;
import com.bory.framework.metrics.RedisMetricsCollector;
import com.bory.system.domain.Cache;

/**
 * 缓存监控
 * 
 * @author bory
 */
@RestController
@RequestMapping("/monitor/cache")
public class CacheController
{
    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private RedisMetricsCollector redisMetricsCollector;

    private final static List<Cache> caches = new ArrayList<Cache>();
    {
        caches.add(new Cache(CacheConstants.LOGIN_TOKEN_KEY, "用户信息"));
        caches.add(new Cache(CacheConstants.SYS_CONFIG_KEY, "配置信息"));
        caches.add(new Cache(CacheConstants.SYS_DICT_KEY, "数据字典"));
        caches.add(new Cache(CacheConstants.CAPTCHA_CODE_KEY, "验证码"));
        caches.add(new Cache(CacheConstants.REPEAT_SUBMIT_KEY, "防重提交"));
        caches.add(new Cache(CacheConstants.RATE_LIMIT_KEY, "限流处理"));
        caches.add(new Cache(CacheConstants.PWD_ERR_CNT_KEY, "密码错误次数"));
        caches.add(new Cache(CacheConstants.SYS_CONFIG_NIL_KEY, "配置空值标记"));
        caches.add(new Cache(CacheConstants.SYS_DICT_NIL_KEY, "字典空值标记"));
    }

    @SuppressWarnings("deprecation")
    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @GetMapping()
    public AjaxResult getInfo() throws Exception
    {
        Properties info = (Properties) redisTemplate.execute((RedisCallback<Object>) connection -> connection.info());
        Properties commandStats = (Properties) redisTemplate.execute((RedisCallback<Object>) connection -> connection.info("commandstats"));
        Object dbSize = redisTemplate.execute((RedisCallback<Object>) connection -> connection.dbSize());

        Map<String, Object> result = new HashMap<>(3);
        result.put("info", info);
        result.put("dbSize", dbSize);

        List<Map<String, String>> pieList = new ArrayList<>();
        commandStats.stringPropertyNames().forEach(key -> {
            Map<String, String> data = new HashMap<>(2);
            String property = commandStats.getProperty(key);
            data.put("name", StringUtils.removeStart(key, "cmdstat_"));
            data.put("value", StringUtils.substringBetween(property, "calls=", ",usec"));
            pieList.add(data);
        });
        result.put("commandStats", pieList);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @GetMapping("/metrics")
    public AjaxResult metrics()
    {
        return AjaxResult.success(redisMetricsCollector.collect());
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @GetMapping("/getNames")
    public AjaxResult cache()
    {
        return AjaxResult.success(caches);
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @GetMapping("/getKeys/{cacheName}")
    public AjaxResult getCacheKeys(@PathVariable String cacheName)
    {
        if (!isManagedCacheName(cacheName))
        {
            return AjaxResult.error("不支持的缓存名称：" + cacheName);
        }
        Set<String> cacheKeys = new TreeSet<>(redisCache.scanKeys(cacheName + "*"));
        return AjaxResult.success(cacheKeys);
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @GetMapping("/getValue/{cacheName}/{cacheKey}")
    public AjaxResult getCacheValue(@PathVariable String cacheName, @PathVariable String cacheKey)
    {
        if (!isManagedCacheName(cacheName) || !cacheKey.startsWith(cacheName))
        {
            return AjaxResult.error("缓存键不在允许的命名空间内");
        }
        Object cacheObject = redisCache.getCacheObject(cacheKey);
        String cacheValue = cacheObject == null ? null : String.valueOf(cacheObject);
        Cache sysCache = new Cache(cacheName, cacheKey, cacheValue);
        return AjaxResult.success(sysCache);
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @DeleteMapping("/clearCacheName/{cacheName}")
    public AjaxResult clearCacheName(@PathVariable String cacheName)
    {
        if (!isManagedCacheName(cacheName))
        {
            return AjaxResult.error("不支持的缓存名称：" + cacheName);
        }
        Collection<String> cacheKeys = redisCache.scanKeys(cacheName + "*");
        redisCache.deleteObject(cacheKeys);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @DeleteMapping("/clearCacheKey/{cacheKey}")
    public AjaxResult clearCacheKey(@PathVariable String cacheKey)
    {
        if (!isManagedCacheKey(cacheKey))
        {
            return AjaxResult.error("缓存键不在允许的命名空间内");
        }
        redisCache.deleteObject(cacheKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('monitor:cache:list')")
    @DeleteMapping("/clearCacheAll")
    public AjaxResult clearCacheAll(@RequestParam(value = "confirm", defaultValue = "false") boolean confirm)
    {
        if (!confirm)
        {
            return AjaxResult.error("清空全部缓存需二次确认：请在请求中携带 confirm=true");
        }
        Collection<String> cacheKeys = redisCache.scanKeys("*");
        redisCache.deleteObject(cacheKeys);
        return AjaxResult.success();
    }

    private static boolean isManagedCacheName(String cacheName)
    {
        if (StringUtils.isEmpty(cacheName))
        {
            return false;
        }
        for (Cache cache : caches)
        {
            if (cache.getCacheName().equals(cacheName))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean isManagedCacheKey(String cacheKey)
    {
        if (StringUtils.isEmpty(cacheKey))
        {
            return false;
        }
        for (Cache cache : caches)
        {
            if (cacheKey.startsWith(cache.getCacheName()))
            {
                return true;
            }
        }
        return false;
    }
}
