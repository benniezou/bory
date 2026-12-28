package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.bory.common.core.domain.AjaxResult;
import com.bory.framework.metrics.RedisMetrics;
import com.bory.framework.metrics.RedisMetricsCollector;

/**
 * N-189：缓存指标只读端点返回命中率/驱逐/命令耗时快照，复用 monitor:cache:list 权限点。
 */
class CacheMetricsEndpointTest
{
    @Test
    @DisplayName("缓存指标端点返回采集快照")
    void metricsReturnsCollectorSnapshot()
    {
        RedisMetrics snapshot = new RedisMetrics(90L, 10L, 90.0, 2L, 1L, 20L, 400L, 20.0);
        RedisMetricsCollector collector = mock(RedisMetricsCollector.class);
        when(collector.collect()).thenReturn(snapshot);
        CacheController controller = new CacheController();
        ReflectionTestUtils.setField(controller, "redisMetricsCollector", collector);

        AjaxResult result = controller.metrics();

        assertTrue(result.isSuccess());
        assertEquals(snapshot, result.get(AjaxResult.DATA_TAG));
        verify(collector).collect();
    }

    @Test
    @DisplayName("缓存指标端点复用 monitor:cache:list（只读 GET /monitor/cache/metrics）")
    void metricsReusesCacheMonitorPermission() throws Exception
    {
        RequestMapping classMapping = CacheController.class.getAnnotation(RequestMapping.class);
        assertNotNull(classMapping);
        assertArrayEquals(new String[] { "/monitor/cache" }, classMapping.value());

        Method method = CacheController.class.getMethod("metrics");
        GetMapping getMapping = method.getAnnotation(GetMapping.class);
        assertNotNull(getMapping);
        assertArrayEquals(new String[] { "/metrics" }, getMapping.value());

        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("@ss.hasPermi('monitor:cache:list')", preAuthorize.value());
    }
}
