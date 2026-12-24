package com.bory.crm.service.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * CRM-07 客户服务请求与查询对象。
 */
public final class CrmServiceDtos
{
    private CrmServiceDtos()
    {
    }

    public static class Query extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String ticketNo;
        private String ticketTitle;
        private Long customerId;
        private Long contactId;
        private String ticketType;
        private String problemCategory;
        private String ticketStatus;
        private String problemPriority;
        private Long responsibleEmployeeId;
        private Long deptId;
        private Integer overdue;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime receivedFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime receivedTo;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime customerFeedbackFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime customerFeedbackTo;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime expectedFinishFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime expectedFinishTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getTicketNo() { return ticketNo; }
        public void setTicketNo(String ticketNo) { this.ticketNo = ticketNo; }
        public String getTicketTitle() { return ticketTitle; }
        public void setTicketTitle(String ticketTitle) { this.ticketTitle = ticketTitle; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public String getTicketType() { return ticketType; }
        public void setTicketType(String ticketType) { this.ticketType = ticketType; }
        public String getProblemCategory() { return problemCategory; }
        public void setProblemCategory(String problemCategory) { this.problemCategory = problemCategory; }
        public String getTicketStatus() { return ticketStatus; }
        public void setTicketStatus(String ticketStatus) { this.ticketStatus = ticketStatus; }
        public String getProblemPriority() { return problemPriority; }
        public void setProblemPriority(String problemPriority) { this.problemPriority = problemPriority; }
        public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
        public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
        public Integer getOverdue() { return overdue; }
        public void setOverdue(Integer overdue) { this.overdue = overdue; }
        public LocalDateTime getReceivedFrom() { return receivedFrom; }
        public void setReceivedFrom(LocalDateTime receivedFrom) { this.receivedFrom = receivedFrom; }
        public LocalDateTime getReceivedTo() { return receivedTo; }
        public void setReceivedTo(LocalDateTime receivedTo) { this.receivedTo = receivedTo; }
        public LocalDateTime getCustomerFeedbackFrom() { return customerFeedbackFrom; }
        public void setCustomerFeedbackFrom(LocalDateTime customerFeedbackFrom) { this.customerFeedbackFrom = customerFeedbackFrom; }
        public LocalDateTime getCustomerFeedbackTo() { return customerFeedbackTo; }
        public void setCustomerFeedbackTo(LocalDateTime customerFeedbackTo) { this.customerFeedbackTo = customerFeedbackTo; }
        public LocalDateTime getExpectedFinishFrom() { return expectedFinishFrom; }
        public void setExpectedFinishFrom(LocalDateTime expectedFinishFrom) { this.expectedFinishFrom = expectedFinishFrom; }
        public LocalDateTime getExpectedFinishTo() { return expectedFinishTo; }
        public void setExpectedFinishTo(LocalDateTime expectedFinishTo) { this.expectedFinishTo = expectedFinishTo; }
    }

    public record SaveRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            Long contactId,
            @NotBlank(message = "服务类型不能为空") @Size(max = 32, message = "服务类型不能超过32个字符") String ticketType,
            @Size(max = 64, message = "问题分类不能超过64个字符") String problemCategory,
            @NotBlank(message = "问题标题不能为空") @Size(max = 200, message = "问题标题不能超过200个字符") String ticketTitle,
            String problemDescription,
            String customerRequirement,
            @Size(max = 24, message = "投诉等级不能超过24个字符") String complaintLevel,
            @Size(max = 24, message = "优先级不能超过24个字符") String problemPriority,
            Long contractId,
            Long productId,
            Long salesOrderId,
            @Size(max = 100, message = "批次编号不能超过100个字符") String batchCode,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime customerFeedbackAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expectedFinishAt,
            @NotNull(message = "服务单负责人不能为空") Long responsibleEmployeeId,
            Long deptId,
            Integer isQualityIssue,
            Long qmsIssueId,
            @Size(max = 128, message = "关联ERP退货单ID不能超过128个字符") String erpReturnId,
            @Size(max = 128, message = "关联ERP维修单ID不能超过128个字符") String erpRepairId,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks,
            @NotEmpty(message = "问题明细不能为空") @Valid List<ItemInput> items,
            Integer version)
    {
    }

    public record ItemInput(
            @Size(max = 64, message = "问题分类不能超过64个字符") String problemCategory,
            Long productId,
            @Size(max = 64, message = "产品编码不能超过64个字符") String productCode,
            @Size(max = 200, message = "产品名称不能超过200个字符") String productName,
            @Size(max = 500, message = "规格不能超过500个字符") String specification,
            @Size(max = 100, message = "批次编号不能超过100个字符") String batchCode,
            @DecimalMin(value = "0", message = "影响数量不能为负数") BigDecimal affectedQuantity,
            @Size(max = 32, message = "数量单位不能超过32个字符") String affectedUnit,
            @NotBlank(message = "问题描述不能为空") String problemDescription,
            String customerRequirement)
    {
    }

    public record AcceptRequest(
            Long responsibleEmployeeId,
            Long deptId,
            @Size(max = 1000, message = "受理说明不能超过1000个字符") String reason)
    {
    }

    public record AssignRequest(
            @NotNull(message = "被分派员工不能为空") Long toEmployeeId,
            Long toDeptId,
            @Size(max = 1000, message = "分派原因不能超过1000个字符") String assignmentReason)
    {
    }

    public record ProcessRequest(
            @Size(max = 32, message = "处理类型不能超过32个字符") String processType,
            @Size(max = 200, message = "处理标题不能超过200个字符") String processTitle,
            @NotBlank(message = "处理内容不能为空") String processContent,
            String investigationResult,
            String solutionContent,
            Integer isCustomerVisible,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
            Long processEmployeeId)
    {
    }

    public record ResolveRequest(
            @NotBlank(message = "解决说明不能为空") String resolveContent,
            String investigationResult,
            Integer isCustomerVisible,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt)
    {
    }

    public record CloseRequest(
            @NotBlank(message = "关闭原因不能为空") @Size(max = 1000, message = "关闭原因不能超过1000个字符") String closeReason)
    {
    }

    public record ReopenRequest(
            @NotBlank(message = "重新打开原因不能为空") @Size(max = 1000, message = "重新打开原因不能超过1000个字符") String reopenReason)
    {
    }

    public record FeedbackRequest(
            Integer customerConfirmed,
            @Min(value = 0, message = "满意度评分不能小于0")
            @Max(value = 10, message = "满意度评分不能大于10") Integer satisfactionScore,
            @Size(max = 24, message = "满意度等级不能超过24个字符") String satisfactionLevel,
            String feedbackContent,
            Long feedbackContactId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime feedbackAt,
            Integer needFollowup,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime followupAt)
    {
    }
}
