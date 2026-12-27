package com.bory.qms.inspection.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 检验任务显式继承上游生产工单项目关联请求（POST /qms/task/{id}/project/inherit）。
 * <p>
 * 继承源固定为 productionOrderId 上游（PM-G67），不接受指定项目ID；原因必填以便留痕。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class TaskProjectInheritRequest
{
    /** 继承原因（必填，≤500 字符） */
    @NotBlank(message = "变更原因不能为空")
    private String changeReason;

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
