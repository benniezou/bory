package com.bory.crm.service.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 服务处理记录（crm_service_process），只追加保留历史，记录操作人、时间与内容/原因。
 */
@TableName("crm_service_process")
public class CrmServiceProcess extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("ticket_id")
    private Long ticketId;

    @TableField("process_no")
    private Integer processNo;

    @TableField("process_type")
    private String processType;

    @TableField(value = "process_title", updateStrategy = FieldStrategy.ALWAYS)
    private String processTitle;

    @TableField(value = "process_content", updateStrategy = FieldStrategy.ALWAYS)
    private String processContent;

    @TableField(value = "investigation_result", updateStrategy = FieldStrategy.ALWAYS)
    private String investigationResult;

    @TableField(value = "solution_content", updateStrategy = FieldStrategy.ALWAYS)
    private String solutionContent;

    @TableField(value = "is_customer_visible", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isCustomerVisible;

    @TableField("process_employee_id")
    private Long processEmployeeId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("process_at")
    private LocalDateTime processAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "next_followup_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime nextFollowupAt;

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public Integer getProcessNo() { return processNo; }
    public void setProcessNo(Integer processNo) { this.processNo = processNo; }
    public String getProcessType() { return processType; }
    public void setProcessType(String processType) { this.processType = processType; }
    public String getProcessTitle() { return processTitle; }
    public void setProcessTitle(String processTitle) { this.processTitle = processTitle; }
    public String getProcessContent() { return processContent; }
    public void setProcessContent(String processContent) { this.processContent = processContent; }
    public String getInvestigationResult() { return investigationResult; }
    public void setInvestigationResult(String investigationResult) { this.investigationResult = investigationResult; }
    public String getSolutionContent() { return solutionContent; }
    public void setSolutionContent(String solutionContent) { this.solutionContent = solutionContent; }
    public Integer getIsCustomerVisible() { return isCustomerVisible; }
    public void setIsCustomerVisible(Integer isCustomerVisible) { this.isCustomerVisible = isCustomerVisible; }
    public Long getProcessEmployeeId() { return processEmployeeId; }
    public void setProcessEmployeeId(Long processEmployeeId) { this.processEmployeeId = processEmployeeId; }
    public LocalDateTime getProcessAt() { return processAt; }
    public void setProcessAt(LocalDateTime processAt) { this.processAt = processAt; }
    public LocalDateTime getNextFollowupAt() { return nextFollowupAt; }
    public void setNextFollowupAt(LocalDateTime nextFollowupAt) { this.nextFollowupAt = nextFollowupAt; }
}
