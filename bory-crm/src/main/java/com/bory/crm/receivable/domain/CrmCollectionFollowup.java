package com.bory.crm.receivable.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_collection_followup")
public class CrmCollectionFollowup extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("followup_no")
    private String followupNo;

    @TableField(value = "customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "receivable_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivablePlanId;

    @TableField(value = "erp_receivable_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField(value = "followup_type", updateStrategy = FieldStrategy.ALWAYS)
    private String followupType;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "followup_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime followupAt;

    @TableField(value = "contact_person", updateStrategy = FieldStrategy.ALWAYS)
    private String contactPerson;

    @TableField(value = "followup_result", updateStrategy = FieldStrategy.ALWAYS)
    private String followupResult;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "next_followup_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime nextFollowupAt;

    @TableField(value = "followup_status", updateStrategy = FieldStrategy.ALWAYS)
    private String followupStatus;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getFollowupNo() { return followupNo; }
    public void setFollowupNo(String followupNo) { this.followupNo = followupNo; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getReceivablePlanId() { return receivablePlanId; }
    public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
    public String getErpReceivableId() { return erpReceivableId; }
    public void setErpReceivableId(String erpReceivableId) { this.erpReceivableId = erpReceivableId; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public String getFollowupType() { return followupType; }
    public void setFollowupType(String followupType) { this.followupType = followupType; }
    public LocalDateTime getFollowupAt() { return followupAt; }
    public void setFollowupAt(LocalDateTime followupAt) { this.followupAt = followupAt; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getFollowupResult() { return followupResult; }
    public void setFollowupResult(String followupResult) { this.followupResult = followupResult; }
    public LocalDateTime getNextFollowupAt() { return nextFollowupAt; }
    public void setNextFollowupAt(LocalDateTime nextFollowupAt) { this.nextFollowupAt = nextFollowupAt; }
    public String getFollowupStatus() { return followupStatus; }
    public void setFollowupStatus(String followupStatus) { this.followupStatus = followupStatus; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
