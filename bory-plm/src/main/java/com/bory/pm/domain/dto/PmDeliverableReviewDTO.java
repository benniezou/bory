package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 项目交付物审核请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmDeliverableReviewDTO
{
    /** 必填（乐观锁） */
    @NotNull(message = "请求缺少交付物的版本号，请刷新页面后重试")
    private Integer version;
    /** erp_pm_deliverable_review_status：PENDING/APPROVED/REJECTED */
    @NotBlank(message = "审核状态不能为空")
    private String reviewStatus;
    /** 审核意见，写入交付物备注 */
    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
