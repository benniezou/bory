package com.bory.eam.mold.domain.vo;

/**
 * 寿命预警刷新结果（design §9）：供定时任务日志与单测断言。
 *
 * @param scanned      扫描的模具数
 * @param levelUpdated 预警等级发生变化的模具数
 * @param locked       兜底锁定的模具数
 * @author bory
 * @date 2026-12-05
 */
public record WarningRefreshResult(int scanned, int levelUpdated, int locked)
{
}
