package com.bory.gad.asset.domain.vo;

import java.time.LocalDateTime;

/**
 * 资产时间轴/删除守卫的业务记录只读投影。
 * <p>
 * 点检/维修业务已迁入 bory-eam 模块，资产域不反向依赖 eam，仅以原生 SQL 读取共享旧表。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class AssetBusinessRecordView
{
    /** 业务单号 */
    private String businessNo;

    /** 摘要（如点检结果/故障描述） */
    private String summary;

    /** 发生时间 */
    private LocalDateTime occurredAt;

    public String getBusinessNo() { return businessNo; }
    public void setBusinessNo(String businessNo) { this.businessNo = businessNo; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
}
