package com.bory.pm.domain.dto;

/**
 * 项目交付物审核请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmDeliverableReviewDTO
{
    /** 必填（乐观锁） */
    private Integer version;
    /** erp_pm_deliverable_review_status：PENDING/APPROVED/REJECTED */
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
