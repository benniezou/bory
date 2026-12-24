package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import com.bory.common.core.domain.AjaxResult;
import com.bory.qms.outbox.domain.OutboxBacklogMetrics;
import com.bory.qms.outbox.service.QualityOutboxMetricsCollector;

/**
 * N-183：发件箱积压指标必须有只读出口（与 PoolMetricsController 同范式，复用 monitor:server:list）。
 */
class OutboxMetricsControllerTest
{
    /** BE-24 §8 七个指标在返回体里的字段名 */
    private static final List<String> SECTION_EIGHT_METRICS = List.of(
            "pending", "oldestUnconsumedSeconds", "failed", "retryTotal", "dead",
            "successRatePercent", "idempotentConflictCount");

    @Test
    @DisplayName("积压指标端点返回采集快照")
    void metricsReturnsCollectorSnapshot()
    {
        OutboxBacklogMetrics snapshot = new OutboxBacklogMetrics();
        snapshot.setPending(7L);
        snapshot.setDead(3L);
        snapshot.setLevel(QualityOutboxMetricsCollector.WARN);
        QualityOutboxMetricsCollector collector = mock(QualityOutboxMetricsCollector.class);
        when(collector.collect()).thenReturn(snapshot);
        OutboxMetricsController controller = new OutboxMetricsController();
        ReflectionTestUtils.setField(controller, "outboxMetricsCollector", collector);

        AjaxResult result = controller.metrics();

        assertTrue(result.isSuccess());
        assertEquals(snapshot, result.get(AjaxResult.DATA_TAG));
        verify(collector).collect();
    }

    @Test
    @DisplayName("只读 GET /monitor/outbox/metrics，复用 monitor:server:list 权限点")
    void metricsReusesServerMonitorPermission() throws Exception
    {
        RequestMapping classMapping = OutboxMetricsController.class.getAnnotation(RequestMapping.class);
        assertNotNull(classMapping);
        assertArrayEquals(new String[] { "/monitor/outbox" }, classMapping.value());

        Method method = OutboxMetricsController.class.getMethod("metrics");
        GetMapping getMapping = method.getAnnotation(GetMapping.class);
        assertNotNull(getMapping);
        assertArrayEquals(new String[] { "/metrics" }, getMapping.value());

        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("@ss.hasPermi('monitor:server:list')", preAuthorize.value());
    }

    /**
     * 出口契约：§8 七个指标一个都不能少，且指标出口不得回传报文体与错误正文——
     * payload_json 里可能含业务数据，last_error 可能含 SQL 片段。
     */
    @Test
    void metricsCarryAllSevenIndicatorsAndLeakNoPayload()
    {
        Set<String> fields = Arrays.stream(OutboxBacklogMetrics.class.getDeclaredFields())
                .filter(f -> !f.isSynthetic())
                .map(f -> f.getName())
                .collect(Collectors.toSet());

        assertTrue(fields.containsAll(SECTION_EIGHT_METRICS),
                "§8 指标缺项，运维面板无法逐项对账。缺少：" + diff(SECTION_EIGHT_METRICS, fields));
        for (String forbidden : List.of("payloadJson", "lastError", "eventKey", "aggregateId"))
        {
            assertTrue(!fields.contains(forbidden), "指标出口回传了 " + forbidden + "，详情字段应留在详情出口");
        }
    }

    private static List<String> diff(List<String> expected, Set<String> actual)
    {
        return expected.stream().filter(name -> !actual.contains(name)).toList();
    }
}
