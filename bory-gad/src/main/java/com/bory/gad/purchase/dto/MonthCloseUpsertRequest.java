package com.bory.gad.purchase.dto;

/**
 * 月度结账写动作入参（GAD-02.1.8 §10）。
 *
 * <p>一个 DTO 覆盖结账的全部写动作，但动作各走各的端点、各校验各的必填项：
 * run 用 periodKey/batchType，submit 用 id/version，review 用 id/version/approved/opinion，
 * reopen 与 cancel 必须给 reason（无原因的反结账等于偷偷改历史）。
 */
public class MonthCloseUpsertRequest {

    private Long companyId;

    /** 批次主键；run 时留空。 */
    private Long id;

    /** yyyyMM。 */
    private String periodKey;

    /** PROVISIONAL（预结）/ FINAL（终结）：重跑不删旧批次，旧批次置 SUPERSEDED。 */
    private String batchType;

    /** 审核结论，仅 review 使用。 */
    private Boolean approved;

    /** 审核意见：驳回必填。 */
    private String opinion;

    /** 反结账 / 取消原因。 */
    private String reason;

    private String remark;

    /** 乐观锁版本。 */
    private Integer version;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getBatchType() { return batchType; }
    public void setBatchType(String batchType) { this.batchType = batchType; }
    public Boolean getApproved() { return approved; }
    public void setApproved(Boolean approved) { this.approved = approved; }
    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
