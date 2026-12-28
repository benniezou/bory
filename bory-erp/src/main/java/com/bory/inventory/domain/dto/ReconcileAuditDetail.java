package com.bory.inventory.domain.dto;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 对账审计详情：日跑批审计记录 + 反序列化后的差异报告快照。
 *
 * @param id 审计记录主键
 * @param reconcileDate 对账日期（Asia/Shanghai）
 * @param windowType 窗口类型（如 DAILY）
 * @param windowStart 对账窗口起点（含）
 * @param windowEnd 对账窗口终点（不含）
 * @param status RUNNING / SUCCESS / PARTIAL_FAILED / FAILED
 * @param batchId 批次号
 * @param diffCount 差异总数
 * @param matched 是否账实相符
 * @param errorMessage 失败摘要
 * @param startedAt 开始时间
 * @param finishedAt 结束时间
 * @param report 报告快照；尚未生成或内容损坏时为 null
 */
public record ReconcileAuditDetail(
        Long id,
        LocalDate reconcileDate,
        String windowType,
        Instant windowStart,
        Instant windowEnd,
        String status,
        String batchId,
        Integer diffCount,
        Boolean matched,
        String errorMessage,
        Instant startedAt,
        Instant finishedAt,
        ReconcileReport report)
{
}
