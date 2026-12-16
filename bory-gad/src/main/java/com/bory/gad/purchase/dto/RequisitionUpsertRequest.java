package com.bory.gad.purchase.dto;

import java.util.List;

/**
 * 请购单草稿保存 / 变更请求。
 *
 * <p>不接受前端传值的字段：requestNo（编码引擎发号）、applicantId（登录人）、
 * estimatedAmount（服务端按明细重算）、数量链回写字段（以库内为准）——RQ-E12。
 * 日期入参一律字符串（yyyy-MM-dd），出参同样字符串化。
 */
public class RequisitionUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本（修改/变更必填，取详情返回值） */
    private Integer version;

    /** 申请日期 yyyy-MM-dd，空则取当天 */
    private String requestDate;

    /** 期望到货日期（主单默认值，D05） */
    private String requiredDate;

    private String requestReason;

    private Long deliveryLocationId;

    private String deliveryAddressSnapshot;

    private String receiverName;

    private String receiverPhone;

    /** 附件引用：JSON 数组字符串（fileId 列表），追加不覆盖（G9） */
    private String attachmentRefs;

    /** NOT_CHECKED/CHECKED_PASS/CHECKED_FAIL/BUDGET_MISSING */
    private String budgetState;

    private String budgetRef;

    /** 预算缺失说明（G8/D03：budgetState=BUDGET_MISSING 时提交必填，≤500 字） */
    private String budgetAbsentReason;

    private Long costCenterId;

    private String projectRef;

    /** LOW/NORMAL/HIGH/URGENT */
    private String priority;

    /** BASIC/DEMAND/COST（缺省 DEMAND） */
    private String demandType;

    private String currencyCode;

    private String remark;

    /** 仅变更端点使用：BASIC（轻审）/DEMAND/COST（需重审），02.1.3 §6 */
    private String changeType;

    /** 仅变更端点使用：变更原因（必填） */
    private String changeReason;

    private List<RequisitionLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getRequestDate() { return requestDate; }
    public void setRequestDate(String requestDate) { this.requestDate = requestDate; }
    public String getRequiredDate() { return requiredDate; }
    public void setRequiredDate(String requiredDate) { this.requiredDate = requiredDate; }
    public String getRequestReason() { return requestReason; }
    public void setRequestReason(String requestReason) { this.requestReason = requestReason; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getBudgetState() { return budgetState; }
    public void setBudgetState(String budgetState) { this.budgetState = budgetState; }
    public String getBudgetRef() { return budgetRef; }
    public void setBudgetRef(String budgetRef) { this.budgetRef = budgetRef; }
    public String getBudgetAbsentReason() { return budgetAbsentReason; }
    public void setBudgetAbsentReason(String budgetAbsentReason) { this.budgetAbsentReason = budgetAbsentReason; }
    public Long getCostCenterId() { return costCenterId; }
    public void setCostCenterId(Long costCenterId) { this.costCenterId = costCenterId; }
    public String getProjectRef() { return projectRef; }
    public void setProjectRef(String projectRef) { this.projectRef = projectRef; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getDemandType() { return demandType; }
    public void setDemandType(String demandType) { this.demandType = demandType; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public List<RequisitionLineInput> getLines() { return lines; }
    public void setLines(List<RequisitionLineInput> lines) { this.lines = lines; }
}
