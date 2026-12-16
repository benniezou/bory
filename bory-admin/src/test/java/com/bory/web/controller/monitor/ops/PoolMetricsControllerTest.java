package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import com.bory.common.core.domain.AjaxResult;
import com.bory.framework.metrics.DruidPoolMetrics;
import com.bory.framework.metrics.DruidPoolMetricsCollector;

/**
 * BORY-12-0369 ②：池指标只读端点返回采集快照，且复用 monitor:server:list 权限点。
 */
class PoolMetricsControllerTest
{
    @Test
    @DisplayName("池指标端点返回采集快照")
    void metricsReturnsCollectorSnapshots()
    {
        DruidPoolMetrics snapshot = new DruidPoolMetrics("MASTER", 2, 18, 20, 10, 10.0,
                0, 0L, 0L, 2, 20, 10L, 0L, 20L, 20L, 0L, 0L, 0L);
        DruidPoolMetricsCollector collector = mock(DruidPoolMetricsCollector.class);
        when(collector.collect()).thenReturn(List.of(snapshot));
        PoolMetricsController controller = new PoolMetricsController();
        ReflectionTestUtils.setField(controller, "poolMetricsCollector", collector);

        AjaxResult result = controller.metrics();

        assertTrue(result.isSuccess());
        assertEquals(List.of(snapshot), result.get(AjaxResult.DATA_TAG));
        verify(collector).collect();
    }

    @Test
    @DisplayName("池指标端点复用 monitor:server:list 权限点（只读 GET /monitor/pool/metrics）")
    void metricsReusesServerMonitorPermission() throws Exception
    {
        RequestMapping classMapping = PoolMetricsController.class.getAnnotation(RequestMapping.class);
        assertNotNull(classMapping);
        assertArrayEquals(new String[] { "/monitor/pool" }, classMapping.value());

        Method method = PoolMetricsController.class.getMethod("metrics");
        GetMapping getMapping = method.getAnnotation(GetMapping.class);
        assertNotNull(getMapping);
        assertArrayEquals(new String[] { "/metrics" }, getMapping.value());

        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("@ss.hasPermi('monitor:server:list')", preAuthorize.value());
    }
}
