package com.bory.gad.meeting.core.dto;

import java.time.LocalDateTime;

/** 正式会议状态动作请求（就绪/延期/改期/取消）。 */
public class MeetingInfoActionRequest {

    /** 动作原因（延期/取消/改期说明；延期与取消必填） */
    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    /** 改期后的计划开始时间（reschedule 必填） */
    private LocalDateTime plannedStartAt;

    /** 改期后的计划结束时间（reschedule 必填） */
    private LocalDateTime plannedEndAt;

    /** 业务版本（必填，必须等于当前记录 data_version） */
    private Integer dataVersion;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public Integer getDataVersion() { return dataVersion; }
    public void setDataVersion(Integer dataVersion) { this.dataVersion = dataVersion; }
}
