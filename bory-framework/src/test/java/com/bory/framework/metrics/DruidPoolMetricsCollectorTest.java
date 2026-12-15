package com.bory.framework.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import com.alibaba.druid.pool.DruidDataSource;
import com.bory.framework.datasource.DynamicDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * BORY-12-0369 ②：Druid 池指标采集只读、覆盖多路由目标且对非 Druid 数据源安全跳过。
 */
class DruidPoolMetricsCollectorTest
{
    static class StubDruidDataSource extends DruidDataSource
    {
        int activeCount;
        int poolingCount;
        int maxActive;
        int minIdle;
        int waitThreadCount;
        long waitCount;
        long waitMillis;
        int activePeak;
        int poolingPeak;
        long createCount;
        long destroyCount;
        long connectCount;
        long closeCount;
        long errorCount;
        long removeAbandonedCount;
        long recycleCount;

        @Override
        public int getActiveCount()
        {
            return activeCount;
        }

        @Override
        public int getPoolingCount()
        {
            return poolingCount;
        }

        @Override
        public int getMaxActive()
        {
            return maxActive;
        }

        @Override
        public int getMinIdle()
        {
            return minIdle;
        }

        @Override
        public int getWaitThreadCount()
        {
            return waitThreadCount;
        }

        @Override
        public long getNotEmptyWaitCount()
        {
            return waitCount;
        }

        @Override
        public long getNotEmptyWaitMillis()
        {
            return waitMillis;
        }

        @Override
        public int getActivePeak()
        {
            return activePeak;
        }

        @Override
        public int getPoolingPeak()
        {
            return poolingPeak;
        }

        @Override
        public long getCreateCount()
        {
            return createCount;
        }

        @Override
        public long getDestroyCount()
        {
            return destroyCount;
        }

        @Override
        public long getConnectCount()
        {
            return connectCount;
        }

        @Override
        public long getCloseCount()
        {
            return closeCount;
        }

        @Override
        public long getErrorCount()
        {
            return errorCount;
        }

        @Override
        public long getRemoveAbandonedCount()
        {
            return removeAbandonedCount;
        }

        @Override
        public long getRecycleCount()
        {
            return recycleCount;
        }
    }

    private static StubDruidDataSource stub(int active, int pooling, int maxActive, int minIdle)
    {
        StubDruidDataSource ds = new StubDruidDataSource();
        ds.activeCount = active;
        ds.poolingCount = pooling;
        ds.maxActive = maxActive;
        ds.minIdle = minIdle;
        ds.waitThreadCount = 0;
        ds.waitCount = 7L;
        ds.waitMillis = 35L;
        ds.activePeak = active + 1;
        ds.poolingPeak = pooling + 2;
        ds.createCount = 12L;
        ds.destroyCount = 1L;
        ds.connectCount = 40L;
        ds.closeCount = 38L;
        ds.errorCount = 2L;
        ds.removeAbandonedCount = 3L;
        ds.recycleCount = 4L;
        return ds;
    }

    @Test
    @DisplayName("快照逐项映射 Druid getter 并保留 1 位小数使用率")
    void snapshotMapsAllGetters()
    {
        DruidPoolMetrics m = DruidPoolMetricsCollector.snapshot("MASTER", stub(16, 4, 20, 10));

        assertEquals("MASTER", m.name());
        assertEquals(16, m.activeCount());
        assertEquals(4, m.poolingCount());
        assertEquals(20, m.maxActive());
        assertEquals(10, m.minIdle());
        assertEquals(80.0, m.usagePercent());
        assertEquals(0, m.waitThreadCount());
        assertEquals(7L, m.waitCount());
        assertEquals(35L, m.waitMillis());
        assertEquals(17, m.activePeak());
        assertEquals(6, m.poolingPeak());
        assertEquals(12L, m.createCount());
        assertEquals(1L, m.destroyCount());
        assertEquals(40L, m.connectCount());
        assertEquals(38L, m.closeCount());
        assertEquals(2L, m.errorCount());
        assertEquals(3L, m.removeAbandonedCount());
        assertEquals(4L, m.recycleCount());
    }

    @Test
    @DisplayName("使用率四舍五入到 1 位小数且 maxActive 未就绪时防除零")
    void usagePercentRoundingAndZeroMaxActive()
    {
        assertEquals(33.3, DruidPoolMetricsCollector.snapshot("MASTER", stub(1, 0, 3, 10)).usagePercent());
        assertEquals(0.0, DruidPoolMetricsCollector.snapshot("MASTER", stub(0, 0, 0, 10)).usagePercent());
        assertEquals(0.0, DruidPoolMetricsCollector.snapshot("MASTER", stub(5, 0, 0, 10)).usagePercent());
    }

    @Test
    @DisplayName("动态数据源按路由键采集全部目标池且默认池不重复")
    void collectEnumeratesRoutingTargetsWithoutDefaultDuplicate()
    {
        StubDruidDataSource master = stub(2, 8, 20, 10);
        StubDruidDataSource slave = stub(1, 4, 10, 5);
        Map<Object, Object> targets = new LinkedHashMap<>();
        targets.put("MASTER", master);
        targets.put("SLAVE", slave);
        DynamicDataSource routing = new DynamicDataSource(master, targets);

        List<DruidPoolMetrics> list = new DruidPoolMetricsCollector(routing).collect();

        assertEquals(2, list.size());
        DruidPoolMetrics m = list.stream().filter(x -> "MASTER".equals(x.name())).findFirst().orElseThrow();
        DruidPoolMetrics s = list.stream().filter(x -> "SLAVE".equals(x.name())).findFirst().orElseThrow();
        assertEquals(2, m.activeCount());
        assertEquals(20, m.maxActive());
        assertEquals(10.0, m.usagePercent());
        assertEquals(1, s.activeCount());
        assertEquals(10, s.maxActive());
        assertEquals(10.0, s.usagePercent());
    }

    @Test
    @DisplayName("非 Druid 数据源被安全跳过且不触碰连接")
    void nonDruidDataSourceIsSkipped()
    {
        StubDruidDataSource master = stub(2, 8, 20, 10);
        DataSource wrapper = new DelegatingDataSource(master);
        DynamicDataSource routing = new DynamicDataSource(wrapper, Map.of("MASTER", wrapper));

        List<DruidPoolMetrics> list = new DruidPoolMetricsCollector(routing).collect();

        assertTrue(list.isEmpty());
    }

    @Test
    @DisplayName("非路由单一 Druid 数据源按 default 名称采集")
    void plainDruidDataSourceCollectedAsDefault()
    {
        StubDruidDataSource only = stub(3, 5, 20, 10);

        List<DruidPoolMetrics> list = new DruidPoolMetricsCollector(only).collect();

        assertEquals(1, list.size());
        assertEquals("default", list.get(0).name());
        assertEquals(3, list.get(0).activeCount());
        assertEquals(15.0, list.get(0).usagePercent());
    }
}
