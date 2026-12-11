package com.bory.pm.domain.dto;

import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 样品试制新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmPrototypeSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 唯一BOM主档ID，新增可不传（取项目生效BOM关联） */
    private Long bomId;
    /** 试制使用BOM版本ID，新增可不传（取项目生效BOM关联） */
    private Long bomVersionId;
    /** 计划样品数量，新增必填 */
    @DecimalMin(value = "0", inclusive = false, message = "计划样品数量必须大于 0")
    private BigDecimal plannedQty;
    private BigDecimal actualQty;
    private LocalDate plannedDate;
    private LocalDate actualDate;
    /** 客户反馈状态 erp_pm_customer_feedback_status，空则 PENDING */
    private String customerFeedbackStatus;
    private String resultSummary;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getBomVersionId() { return bomVersionId; }
    public void setBomVersionId(Long bomVersionId) { this.bomVersionId = bomVersionId; }
    public BigDecimal getPlannedQty() { return plannedQty; }
    public void setPlannedQty(BigDecimal plannedQty) { this.plannedQty = plannedQty; }
    public BigDecimal getActualQty() { return actualQty; }
    public void setActualQty(BigDecimal actualQty) { this.actualQty = actualQty; }
    public LocalDate getPlannedDate() { return plannedDate; }
    public void setPlannedDate(LocalDate plannedDate) { this.plannedDate = plannedDate; }
    public LocalDate getActualDate() { return actualDate; }
    public void setActualDate(LocalDate actualDate) { this.actualDate = actualDate; }
    public String getCustomerFeedbackStatus() { return customerFeedbackStatus; }
    public void setCustomerFeedbackStatus(String customerFeedbackStatus) { this.customerFeedbackStatus = customerFeedbackStatus; }
    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
