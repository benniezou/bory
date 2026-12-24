package com.bory.qms.capa.domain.dto;

import java.util.Date;

/** CAPA创建/修改 */
public class CapaCreateDTO
{
    private String capaType;
    private String sourceType;
    private Long sourceId;
    private Long ncrId;
    private String title;
    private String problemDescription;
    private Long responsibleDeptId;
    private Long ownerId;
    private String priority;
    private Date targetDate;

    public String getCapaType() { return capaType; }
    public void setCapaType(String v) { this.capaType = v; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String v) { this.sourceType = v; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long v) { this.sourceId = v; }
    public Long getNcrId() { return ncrId; }
    public void setNcrId(Long v) { this.ncrId = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String v) { this.problemDescription = v; }
    public Long getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(Long v) { this.responsibleDeptId = v; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long v) { this.ownerId = v; }
    public String getPriority() { return priority; }
    public void setPriority(String v) { this.priority = v; }
    public Date getTargetDate() { return targetDate; }
    public void setTargetDate(Date v) { this.targetDate = v; }
}
