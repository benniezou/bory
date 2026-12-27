package com.bory.mes.production.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 生产工单项目关联变更请求（PUT /production/order/{id}/project）。
 * <p>
 * changeReason 必填（准入矩阵 ③④）；approvalNo 仅 ON_HOLD 项目补关联场景需要。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class ProjectLinkChangeRequest
{
    /** 目标项目ID（pm_project.id） */
    @NotNull(message = "目标项目不能为空")
    private Long projectId;

    /** 变更原因（必填，≤500 字符） */
    @NotBlank(message = "变更原因不能为空")
    private String changeReason;

    /** 例外授权审批单号（ON_HOLD 补关联必填） */
    private String approvalNo;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getApprovalNo() { return approvalNo; }
    public void setApprovalNo(String approvalNo) { this.approvalNo = approvalNo; }
}
