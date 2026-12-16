package com.bory.qms.inspection.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 复检发起 */
public class ReinspectDTO
{
    @NotNull(message = "任务ID必填")
    private Long taskId;

    @NotBlank(message = "复检原因必填")
    private String reason;

    public Long getTaskId() { return taskId; }
    public void setTaskId(Long v) { this.taskId = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
}
