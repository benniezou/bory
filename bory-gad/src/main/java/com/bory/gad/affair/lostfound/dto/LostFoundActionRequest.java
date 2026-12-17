package com.bory.gad.affair.lostfound.dto;

import java.time.LocalDate;

/** 失物招领记录/认领申请动作请求（入库、移交、销毁、关闭、核验、审核、交付、取消共用）。 */
public class LostFoundActionRequest {

    private String reason;

    private String comment;

    private String remark;

    private Long storageLocationId;

    private Long custodianId;

    private LocalDate retentionUntil;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getStorageLocationId() { return storageLocationId; }
    public void setStorageLocationId(Long storageLocationId) { this.storageLocationId = storageLocationId; }
    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }
    public LocalDate getRetentionUntil() { return retentionUntil; }
    public void setRetentionUntil(LocalDate retentionUntil) { this.retentionUntil = retentionUntil; }
}
