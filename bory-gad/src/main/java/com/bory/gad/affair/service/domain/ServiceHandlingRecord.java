package com.bory.gad.affair.service.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政服务处理记录（表 gad_service_handling_record，GAD-09.4）。
 *
 * <p>handling_type：ACCEPT/ASSIGN/TRANSFER/PROCESS/WAIT/COMPLETE/REOPEN；同公司下 handling_no 唯一。
 */
@TableName("gad_service_handling_record")
public class ServiceHandlingRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("request_id")
    private Long requestId;

    @TableField("handling_no")
    private String handlingNo;

    @TableField("handling_type")
    private String handlingType;

    @TableField("handler_id")
    private Long handlerId;

    @TableField("handler_name")
    private String handlerName;

    @TableField("handling_department_id")
    private Long handlingDepartmentId;

    @TableField("previous_handler_id")
    private Long previousHandlerId;

    @TableField("next_handler_id")
    private Long nextHandlerId;

    @TableField("handling_result")
    private String handlingResult;

    @TableField("handling_remark")
    private String handlingRemark;

    @TableField("handled_at")
    private LocalDateTime handledAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getHandlingNo() { return handlingNo; }
    public void setHandlingNo(String handlingNo) { this.handlingNo = handlingNo; }
    public String getHandlingType() { return handlingType; }
    public void setHandlingType(String handlingType) { this.handlingType = handlingType; }
    public Long getHandlerId() { return handlerId; }
    public void setHandlerId(Long handlerId) { this.handlerId = handlerId; }
    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }
    public Long getHandlingDepartmentId() { return handlingDepartmentId; }
    public void setHandlingDepartmentId(Long handlingDepartmentId) { this.handlingDepartmentId = handlingDepartmentId; }
    public Long getPreviousHandlerId() { return previousHandlerId; }
    public void setPreviousHandlerId(Long previousHandlerId) { this.previousHandlerId = previousHandlerId; }
    public Long getNextHandlerId() { return nextHandlerId; }
    public void setNextHandlerId(Long nextHandlerId) { this.nextHandlerId = nextHandlerId; }
    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public String getHandlingRemark() { return handlingRemark; }
    public void setHandlingRemark(String handlingRemark) { this.handlingRemark = handlingRemark; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
