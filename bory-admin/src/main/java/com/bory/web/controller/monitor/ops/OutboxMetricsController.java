package com.bory.web.controller.monitor.ops;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.domain.AjaxResult;
import com.bory.qms.outbox.service.QualityOutboxMetricsCollector;

/**
 * QMS 集成发件箱积压监控（N-183 / BE-24 §8）。
 *
 * <p>只读出口：返回 §8 的七个指标与三档判定，补齐此前「发件箱没有任何查询出口」的观测盲区——
 * 积压、死信（N-182 的 DEAD 终态）此前只能靠消费者的一行 WARN 日志发现。
 * 复用既有 {@code monitor:server:list} 权限点，与 {@link PoolMetricsController} 同范式，
 * 不新增菜单/权限数据。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/monitor/outbox")
public class OutboxMetricsController
{
    @Autowired
    private QualityOutboxMetricsCollector outboxMetricsCollector;

    @PreAuthorize("@ss.hasPermi('monitor:server:list')")
    @GetMapping("/metrics")
    public AjaxResult metrics()
    {
        return AjaxResult.success(outboxMetricsCollector.collect());
    }
}
