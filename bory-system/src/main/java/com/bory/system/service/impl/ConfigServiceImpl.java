package com.bory.system.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.CacheConstants;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.core.text.Convert;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.TransactionUtils;
import com.bory.system.domain.Config;
import com.bory.system.mapper.ConfigMapper;
import com.bory.system.service.IConfigService;

/**
 * 参数配置 服务层实现
 * 
 * @author bory
 */
@Service
public class ConfigServiceImpl extends ServiceImpl<ConfigMapper, Config> implements IConfigService
{
    private static final Logger log = LoggerFactory.getLogger(ConfigServiceImpl.class);

    @Autowired
    private ConfigMapper configMapper;

    @Autowired
    private RedisCache redisCache;

    /**
     * 项目启动时，初始化参数到缓存
     */
    @PostConstruct
    public void init()
    {
        loadingConfigCache();
    }

    /**
     * 查询参数配置信息
     * 
     * @param configId 参数配置ID
     * @return 参数配置信息
     */
    @Override
    public Config selectConfigById(Long configId)
    {
        Config config = new Config();
        config.setConfigId(configId);
        return configMapper.selectConfig(config);
    }

    /**
     * 根据键名查询参数配置信息
     * 
     * @param configKey 参数key
     * @return 参数键值
     */
    @Override
    public String selectConfigByKey(String configKey)
    {
        String configValue = Convert.toStr(redisCache.getCacheObject(getCacheKey(configKey)));
        if (StringUtils.isNotEmpty(configValue))
        {
            return configValue;
        }
        if (Boolean.TRUE.equals(redisCache.hasKey(getNilCacheKey(configKey))))
        {
            return StringUtils.EMPTY;
        }
        Config config = new Config();
        config.setConfigKey(configKey);
        Config retConfig = configMapper.selectConfig(config);
        if (StringUtils.isNotNull(retConfig))
        {
            cacheConfigValue(configKey, retConfig.getConfigValue());
            return retConfig.getConfigValue();
        }
        cacheUnknownConfigKey(configKey);
        return StringUtils.EMPTY;
    }

    /**
     * 获取验证码开关
     * 
     * @return true开启，false关闭
     */
    @Override
    public boolean selectCaptchaEnabled()
    {
        String captchaEnabled = selectConfigByKey("sys.account.captchaEnabled");
        if (StringUtils.isEmpty(captchaEnabled))
        {
            return true;
        }
        return Convert.toBool(captchaEnabled);
    }

    /**
     * 获取密码复杂度开关（BORY-12-0070）
     * 
     * @return true开启，false关闭；未配置默认开启
     */
    @Override
    public boolean selectPasswordComplexityEnabled()
    {
        String complexityEnabled = selectConfigByKey("sys.account.passwordComplexity");
        if (StringUtils.isEmpty(complexityEnabled))
        {
            return true;
        }
        return Convert.toBool(complexityEnabled, true);
    }

    /**
     * 查询参数配置列表
     * 
     * @param config 参数配置信息
     * @return 参数配置集合
     */
    @Override
    public List<Config> selectConfigList(Config config)
    {
        return configMapper.selectConfigList(config);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<Config> selectConfigPage(IPage<Config> page, Config config)
    {
        page.setRecords(configMapper.selectConfigPage(page, config));
        return page;
    }

    /**
     * 新增参数配置
     * 
     * @param config 参数配置信息
     * @return 结果
     */
    @Override
    public int insertConfig(Config config)
    {
        int row = configMapper.insertConfig(config);
        if (row > 0)
        {
            TransactionUtils.afterCommit(() -> cacheConfigValue(config.getConfigKey(), config.getConfigValue()));
        }
        return row;
    }

    /**
     * 修改参数配置
     * 
     * @param config 参数配置信息
     * @return 结果
     */
    @Override
    public int updateConfig(Config config)
    {
        Config temp = configMapper.selectConfigById(config.getConfigId());
        boolean keyChanged = !StringUtils.equals(temp.getConfigKey(), config.getConfigKey());
        if (keyChanged)
        {
            redisCache.deleteObject(getCacheKey(temp.getConfigKey()));
        }

        int row = configMapper.updateConfig(config);
        if (row > 0)
        {
            TransactionUtils.afterCommit(() ->
            {
                if (keyChanged)
                {
                    evictConfigCache(temp.getConfigKey());
                }
                cacheConfigValue(config.getConfigKey(), config.getConfigValue());
            });
        }
        return row;
    }

    /**
     * 批量删除参数信息
     * 
     * @param configIds 需要删除的参数ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfigByIds(Long[] configIds)
    {
        if (configIds == null || configIds.length == 0)
        {
            return;
        }
        List<String> configKeys = new ArrayList<>(configIds.length);
        for (Long configId : configIds)
        {
            Config config = selectConfigById(configId);
            if (config == null)
            {
                throw new ServiceException(String.format("参数配置不存在：%1$s", configId));
            }
            if (StringUtils.equals(UserConstants.YES, config.getConfigType()))
            {
                throw new ServiceException(String.format("内置参数【%1$s】不能删除 ", config.getConfigKey()));
            }
            configKeys.add(config.getConfigKey());
        }
        configMapper.deleteConfigByIds(configIds);
        TransactionUtils.afterCommit(() -> configKeys.forEach(this::evictConfigCache));
    }

    /**
     * 加载参数缓存数据
     */
    @Override
    public void loadingConfigCache()
    {
        List<Config> configsList = configMapper.selectConfigList(new Config());
        try
        {
            for (Config config : configsList)
            {
                redisCache.setCacheObject(getCacheKey(config.getConfigKey()), config.getConfigValue(),
                        CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
            }
        }
        catch (Exception e)
        {
            log.warn("参数缓存预热失败，已跳过剩余条目（Redis 故障不阻断启动，就绪探针 /health/ready 将标记 DOWN）：{}",
                    e.getClass().getSimpleName(), e);
        }
    }

    /**
     * 清空参数缓存数据
     */
    @Override
    public void clearConfigCache()
    {
        Collection<String> keys = redisCache.scanKeys(CacheConstants.SYS_CONFIG_KEY + "*");
        redisCache.deleteObject(keys);
        Collection<String> nilKeys = redisCache.scanKeys(CacheConstants.SYS_CONFIG_NIL_KEY + "*");
        redisCache.deleteObject(nilKeys);
    }

    /**
     * 重置参数缓存数据
     */
    @Override
    public void resetConfigCache()
    {
        clearConfigCache();
        loadingConfigCache();
    }

    /**
     * 校验参数键名是否唯一
     * 
     * @param config 参数配置信息
     * @return 结果
     */
    @Override
    public boolean checkConfigKeyUnique(Config config)
    {
        Long configId = StringUtils.isNull(config.getConfigId()) ? -1L : config.getConfigId();
        Config info = configMapper.checkConfigKeyUnique(config.getConfigKey());
        if (StringUtils.isNotNull(info) && info.getConfigId().longValue() != configId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 设置cache key
     * 
     * @param configKey 参数键
     * @return 缓存键key
     */
    private String getCacheKey(String configKey)
    {
        return CacheConstants.SYS_CONFIG_KEY + configKey;
    }

    private String getNilCacheKey(String configKey)
    {
        return CacheConstants.SYS_CONFIG_NIL_KEY + configKey;
    }

    private void cacheConfigValue(String configKey, String configValue)
    {
        try
        {
            redisCache.deleteObject(getNilCacheKey(configKey));
            redisCache.setCacheObject(getCacheKey(configKey), configValue,
                    CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
        }
        catch (Exception e)
        {
            log.error("参数配置缓存写入失败，已删除旧缓存待读路径回源重建，configKey={}", configKey, e);
            try
            {
                redisCache.deleteObject(getCacheKey(configKey));
            }
            catch (Exception deleteException)
            {
                log.error("参数配置缓存清理失败，configKey={}", configKey, deleteException);
            }
        }
    }

    private void cacheUnknownConfigKey(String configKey)
    {
        try
        {
            redisCache.setCacheObject(getNilCacheKey(configKey), "1",
                    CacheConstants.CACHE_NEGATIVE_TTL_MINUTES, TimeUnit.MINUTES);
        }
        catch (Exception e)
        {
            log.warn("参数配置负缓存写入失败，configKey={}", configKey, e);
        }
    }

    private void evictConfigCache(String configKey)
    {
        try
        {
            redisCache.deleteObject(getCacheKey(configKey));
            redisCache.deleteObject(getNilCacheKey(configKey));
        }
        catch (Exception e)
        {
            log.error("参数配置缓存清理失败，configKey={}", configKey, e);
        }
    }
}
