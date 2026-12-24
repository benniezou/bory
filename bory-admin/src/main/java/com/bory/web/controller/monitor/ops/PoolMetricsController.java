package com.bory.web.controller.monitor.ops;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.framework.metrics.DruidPoolMetricsCollector;

/**
 * 连接池监控（BORY-12-0369 ② / Q314）。
 *
 * <p>只读出口：返回各 Druid 连接池的使用率与等待/回收计数，用于补齐 prod 关闭
 * Druid StatViewServlet 后的池指标观测。复用既有 {@code monitor:server:list}
 * 权限点，不新增菜单/权限数据，不改回 statViewServlet。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/monitor/pool")
public class PoolMetricsController
{
    @Autowired
    private DruidPoolMetricsCollector poolMetricsCollector;

    @PreAuthorize("@ss.hasPermi('monitor:server:list')")
    @GetMapping("/metrics")
    public AjaxResult metrics()
    {
        return AjaxResult.success(poolMetricsCollector.collect());
    }
}
