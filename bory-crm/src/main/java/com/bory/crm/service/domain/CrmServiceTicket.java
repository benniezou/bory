package com.bory.crm.service.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * 客户服务单主表（crm_service_ticket），带乐观锁 version。
 */
@TableName("crm_service_ticket")
public class CrmServiceTicket extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("ticket_no")
    private String ticketNo;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contact_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contactId;

    @TableField(value = "ticket_type", updateStrategy = FieldStrategy.ALWAYS)
    private String ticketType;

    @TableField(value = "problem_category", updateStrategy = FieldStrategy.ALWAYS)
    private String problemCategory;

    @TableField(value = "ticket_title", updateStrategy = FieldStrategy.ALWAYS)
    private String ticketTitle;

    @TableField(value = "problem_description", updateStrategy = FieldStrategy.ALWAYS)
    private String problemDescription;

    @TableField(value = "customer_requirement", updateStrategy = FieldStrategy.ALWAYS)
    private String customerRequirement;

    @TableField(value = "complaint_level", updateStrategy = FieldStrategy.ALWAYS)
    private String complaintLevel;

    @TableField(value = "problem_priority", updateStrategy = FieldStrategy.ALWAYS)
    private String problemPriority;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long productId;

    @TableField(value = "sales_order_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long salesOrderId;

    @TableField(value = "batch_code", updateStrategy = FieldStrategy.ALWAYS)
    private String batchCode;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "customer_feedback_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime customerFeedbackAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "received_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime receivedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "expected_finish_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expectedFinishAt;

    @TableField(value = "responsible_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long responsibleEmployeeId;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "ticket_status", updateStrategy = FieldStrategy.ALWAYS)
    private String ticketStatus;

    @TableField(value = "is_quality_issue", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isQualityIssue;

    @TableField(value = "qms_issue_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long qmsIssueId;

    @TableField(value = "erp_return_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReturnId;

    @TableField(value = "erp_repair_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpRepairId;

    @TableField(value = "customer_confirmed", updateStrategy = FieldStrategy.ALWAYS)
    private Integer customerConfirmed;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "closed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime closedAt;

    @TableField(value = "closed_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long closedBy;

    @TableField(value = "close_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String closeReason;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getTicketNo() { return ticketNo; }
    public void setTicketNo(String ticketNo) { this.ticketNo = ticketNo; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContactId() { return contactId; }
    public void setContactId(Long contactId) { this.contactId = contactId; }
    public String getTicketType() { return ticketType; }
    public void setTicketType(String ticketType) { this.ticketType = ticketType; }
    public String getProblemCategory() { return problemCategory; }
    public void setProblemCategory(String problemCategory) { this.problemCategory = problemCategory; }
    public String getTicketTitle() { return ticketTitle; }
    public void setTicketTitle(String ticketTitle) { this.ticketTitle = ticketTitle; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public String getCustomerRequirement() { return customerRequirement; }
    public void setCustomerRequirement(String customerRequirement) { this.customerRequirement = customerRequirement; }
    public String getComplaintLevel() { return complaintLevel; }
    public void setComplaintLevel(String complaintLevel) { this.complaintLevel = complaintLevel; }
    public String getProblemPriority() { return problemPriority; }
    public void setProblemPriority(String problemPriority) { this.problemPriority = problemPriority; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getSalesOrderId() { return salesOrderId; }
    public void setSalesOrderId(Long salesOrderId) { this.salesOrderId = salesOrderId; }
    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String batchCode) { this.batchCode = batchCode; }
    public LocalDateTime getCustomerFeedbackAt() { return customerFeedbackAt; }
    public void setCustomerFeedbackAt(LocalDateTime customerFeedbackAt) { this.customerFeedbackAt = customerFeedbackAt; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
    public LocalDateTime getExpectedFinishAt() { return expectedFinishAt; }
    public void setExpectedFinishAt(LocalDateTime expectedFinishAt) { this.expectedFinishAt = expectedFinishAt; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getTicketStatus() { return ticketStatus; }
    public void setTicketStatus(String ticketStatus) { this.ticketStatus = ticketStatus; }
    public Integer getIsQualityIssue() { return isQualityIssue; }
    public void setIsQualityIssue(Integer isQualityIssue) { this.isQualityIssue = isQualityIssue; }
    public Long getQmsIssueId() { return qmsIssueId; }
    public void setQmsIssueId(Long qmsIssueId) { this.qmsIssueId = qmsIssueId; }
    public String getErpReturnId() { return erpReturnId; }
    public void setErpReturnId(String erpReturnId) { this.erpReturnId = erpReturnId; }
    public String getErpRepairId() { return erpRepairId; }
    public void setErpRepairId(String erpRepairId) { this.erpRepairId = erpRepairId; }
    public Integer getCustomerConfirmed() { return customerConfirmed; }
    public void setCustomerConfirmed(Integer customerConfirmed) { this.customerConfirmed = customerConfirmed; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
