package com.bory.pm.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目阶段新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmPhaseSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 不传则用 PM_PHASE 规则取号 */
    private String phaseCode;
    private String phaseName;
    /** 不传则取项目内最大顺序 + 1 */
    private Integer phaseOrder;
    private LocalDate plannedStartDate;
    private LocalDate plannedEndDate;
    private Long ownerUserId;
    private BigDecimal progressPercent;
    /** 是否需要阶段评审：1 需要 / 0 不需要 */
    private Integer gateRequired;
    /** 字典 erp_pm_gate_result */
    private String gateResult;
    private String gateRemark;
    private String completionCriteria;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getPhaseCode() { return phaseCode; }
    public void setPhaseCode(String phaseCode) { this.phaseCode = phaseCode; }
    public String getPhaseName() { return phaseName; }
    public void setPhaseName(String phaseName) { this.phaseName = phaseName; }
    public Integer getPhaseOrder() { return phaseOrder; }
    public void setPhaseOrder(Integer phaseOrder) { this.phaseOrder = phaseOrder; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(LocalDate plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public LocalDate getPlannedEndDate() { return plannedEndDate; }
    public void setPlannedEndDate(LocalDate plannedEndDate) { this.plannedEndDate = plannedEndDate; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public Integer getGateRequired() { return gateRequired; }
    public void setGateRequired(Integer gateRequired) { this.gateRequired = gateRequired; }
    public String getGateResult() { return gateResult; }
    public void setGateResult(String gateResult) { this.gateResult = gateResult; }
    public String getGateRemark() { return gateRemark; }
    public void setGateRemark(String gateRemark) { this.gateRemark = gateRemark; }
    public String getCompletionCriteria() { return completionCriteria; }
    public void setCompletionCriteria(String completionCriteria) { this.completionCriteria = completionCriteria; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
