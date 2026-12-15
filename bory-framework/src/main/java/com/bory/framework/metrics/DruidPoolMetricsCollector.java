package com.bory.framework.metrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import com.alibaba.druid.pool.DruidDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.stereotype.Component;

/**
 * Druid 连接池指标采集（BORY-12-0369 ② / Q314）。
 *
 * <p>从动态数据源解析出的全部目标池采集；对非 Druid 数据源直接忽略。
 * 仅调用 Druid 只读 getter，不建连、不执行 SQL、不触发池初始化。</p>
 *
 * @author bory
 */
@Component
public class DruidPoolMetricsCollector
{
    private final DataSource dataSource;

    public DruidPoolMetricsCollector(@Qualifier("dynamicDataSource") DataSource dataSource)
    {
        this.dataSource = dataSource;
    }

    /**
     * 采集当前全部 Druid 连接池指标快照。
     */
    public List<DruidPoolMetrics> collect()
    {
        List<DruidPoolMetrics> result = new ArrayList<>();
        if (dataSource instanceof AbstractRoutingDataSource routing)
        {
            Set<DataSource> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            Map<Object, DataSource> resolved = routing.getResolvedDataSources();
            if (resolved != null)
            {
                resolved.forEach((key, target) ->
                {
                    if (target != null && seen.add(target))
                    {
                        append(result, String.valueOf(key), target);
                    }
                });
            }
            DataSource defaultTarget = routing.getResolvedDefaultDataSource();
            if (defaultTarget != null && seen.add(defaultTarget))
            {
                append(result, "DEFAULT", defaultTarget);
            }
            return result;
        }
        append(result, "default", dataSource);
        return result;
    }

    private static void append(List<DruidPoolMetrics> result, String name, DataSource target)
    {
        if (target instanceof DruidDataSource pool)
        {
            result.add(snapshot(name, pool));
        }
    }

    static DruidPoolMetrics snapshot(String name, DruidDataSource pool)
    {
        int active = pool.getActiveCount();
        int maxActive = pool.getMaxActive();
        double usagePercent = maxActive > 0 ? Math.round(active * 1000.0 / maxActive) / 10.0 : 0.0;
        return new DruidPoolMetrics(
                name,
                active,
                pool.getPoolingCount(),
                maxActive,
                pool.getMinIdle(),
                usagePercent,
                pool.getWaitThreadCount(),
                pool.getNotEmptyWaitCount(),
                pool.getNotEmptyWaitMillis(),
                pool.getActivePeak(),
                pool.getPoolingPeak(),
                pool.getCreateCount(),
                pool.getDestroyCount(),
                pool.getConnectCount(),
                pool.getCloseCount(),
                pool.getErrorCount(),
                pool.getRemoveAbandonedCount(),
                pool.getRecycleCount());
    }
}
