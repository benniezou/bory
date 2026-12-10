package com.bory.pm.domain.dto;

import java.time.LocalDate;

/**
 * 项目里程碑新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmMilestoneSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    private Long phaseId;
    /** 不传则用 PM_MILESTONE 规则取号 */
    private String milestoneCode;
    private String milestoneName;
    private LocalDate plannedDate;
    private Long ownerUserId;
    private String acceptanceDesc;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getMilestoneCode() { return milestoneCode; }
    public void setMilestoneCode(String milestoneCode) { this.milestoneCode = milestoneCode; }
    public String getMilestoneName() { return milestoneName; }
    public void setMilestoneName(String milestoneName) { this.milestoneName = milestoneName; }
    public LocalDate getPlannedDate() { return plannedDate; }
    public void setPlannedDate(LocalDate plannedDate) { this.plannedDate = plannedDate; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getAcceptanceDesc() { return acceptanceDesc; }
    public void setAcceptanceDesc(String acceptanceDesc) { this.acceptanceDesc = acceptanceDesc; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
