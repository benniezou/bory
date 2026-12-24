package com.bory.gad.dorm.daily.dto;

import java.time.LocalDate;

/**
 * 宿舍统计快照生成请求。
 * snapshotDate 缺省为当天；buildingId 为空表示汇总快照，非空表示指定楼栋快照。
 */
public class DormStatisticsSnapshotGenerateRequest {

    private LocalDate snapshotDate;
    private Long buildingId;
    private String reason;

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
