package com.bory.dataproc.config;

import com.bory.common.utils.spring.SpringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

/**
 * 数据集成(DI)运行参数：从 sys_config 读取，带 60 秒本地缓存。
 *
 * <p>bory-quartz 只依赖 bory-common（不含 bory-system），因此不走 IConfigService，
 * 而是与 {@code DispatchSqlExecutorService} 解析 dat_source 相同的方式直连主库读取配置项。
 * 读取失败一律回落到安全默认值，绝不让同步因为配置读不到而中断。</p>
 *
 * <p>相关配置项（系统管理-参数设置里可直接改，改后最长 60 秒生效）：</p>
 * <ul>
 *   <li>di.cache.enabled  数据源/表结构元数据缓存开关，默认 false（关=每次实读，最保守）</li>
 *   <li>di.cache.ttl      元数据缓存秒数，默认 300</li>
 *   <li>di.sync.threads   手动异步同步并发线程数，默认 4</li>
 *   <li>di.sync.batch_size 单次同步默认批大小(流式游标每攒够这么多行提交一次)，默认 2000</li>
 *   <li>di.runlog.keep_days 批次日志保留天数，0=不清理，默认 90</li>
 *   <li>di.sync.fill_snowflake_id 引擎是否为目标表 bigint 主键生成雪花ID，默认 true</li>
 * </ul>
 *
 * @author bory
 */
@Component
public class DispatchSyncSettings
{
    private static final Logger log = LoggerFactory.getLogger(DispatchSyncSettings.class);

    /** 主库 DataSource Bean 名（sys_config 所在库） */
    private static final String MASTER_DS_BEAN = "masterDataSource";

    /** 配置项本地缓存有效期：60 秒 */
    private static final long CONFIG_CACHE_MS = 60_000L;

    public static final String KEY_CACHE_ENABLED = "di.cache.enabled";
    public static final String KEY_CACHE_TTL = "di.cache.ttl";
    public static final String KEY_SYNC_THREADS = "di.sync.threads";
    public static final String KEY_SYNC_BATCH_SIZE = "di.sync.batch_size";
    public static final String KEY_RUNLOG_KEEP_DAYS = "di.runlog.keep_days";
    public static final String KEY_SYNC_FILL_ID = "di.sync.fill_snowflake_id";

    private volatile Map<String, String> cache = new HashMap<>();
    private volatile long cacheAt = 0L;

    /** 元数据缓存开关 */
    public boolean cacheEnabled()
    {
        return "true".equalsIgnoreCase(get(KEY_CACHE_ENABLED, "false"));
    }

    /** 元数据缓存秒数(转毫秒) */
    public long cacheTtlMs()
    {
        return Math.max(10, getInt(KEY_CACHE_TTL, 300)) * 1000L;
    }

    /** 异步同步并发线程数(1~32) */
    public int syncThreads()
    {
        return Math.min(32, Math.max(1, getInt(KEY_SYNC_THREADS, 4)));
    }

    /** 默认批大小(100~50000) */
    public int defaultBatchSize()
    {
        return Math.min(50000, Math.max(100, getInt(KEY_SYNC_BATCH_SIZE, 2000)));
    }

    /** 目标表 bigint 主键未被映射覆盖时，是否由引擎生成雪花ID(与业务实体 ASSIGN_ID 同一套ID) */
    public boolean fillSnowflakeId()
    {
        return !"false".equalsIgnoreCase(get(KEY_SYNC_FILL_ID, "true"));
    }

    /** 运行日志保留天数(0=不清理) */
    public int runlogKeepDays()
    {
        return Math.max(0, getInt(KEY_RUNLOG_KEEP_DAYS, 90));
    }

    /** 主动失效(便于后续接入配置变更后即时刷新) */
    public void refresh()
    {
        cacheAt = 0L;
    }

    private int getInt(String key, int def)
    {
        String v = get(key, String.valueOf(def));
        try
        {
            return Integer.parseInt(v.trim());
        }
        catch (Exception e)
        {
            log.warn("DI 参数整数值解析失败，使用默认值: key={}, default={}", key, def, e);
            return def;
        }
    }

    private String get(String key, String def)
    {
        Map<String, String> m = current();
        String v = m.get(key);
        return v == null || v.isEmpty() ? def : v;
    }

    private Map<String, String> current()
    {
        long now = System.currentTimeMillis();
        if (now - cacheAt < CONFIG_CACHE_MS)
        {
            return cache;
        }
        synchronized (this)
        {
            if (System.currentTimeMillis() - cacheAt < CONFIG_CACHE_MS)
            {
                return cache;
            }
            Map<String, String> loaded = load();
            cache = loaded;
            cacheAt = System.currentTimeMillis();
            return loaded;
        }
    }

    /** 一次查询取回全部 di.* 配置；失败返回空表(各 getter 走默认值) */
    private Map<String, String> load()
    {
        Map<String, String> map = new HashMap<>();
        DataSource master;
        try
        {
            master = SpringUtils.getBean(MASTER_DS_BEAN);
        }
        catch (Exception e)
        {
            log.warn("主数据源不可用，DI 参数取默认值: bean={}", MASTER_DS_BEAN, e);
            return map;
        }
        String sql = "SELECT code, config_value FROM sys_config WHERE code LIKE 'di.%' AND is_deleted = '0'";
        try (Connection c = master.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery())
        {
            while (rs.next())
            {
                map.put(rs.getString(1), rs.getString(2));
            }
        }
        catch (Exception e)
        {
            log.warn("读取 DI 参数失败，使用默认值", e);
        }
        return map;
    }
}
