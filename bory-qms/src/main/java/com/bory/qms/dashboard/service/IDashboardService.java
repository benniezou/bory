package com.bory.qms.dashboard.service;

import java.util.Map;

/**
 * 质量工作台聚合服务（只读统计）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IDashboardService
{
    Map<String, Object> overview();
}
