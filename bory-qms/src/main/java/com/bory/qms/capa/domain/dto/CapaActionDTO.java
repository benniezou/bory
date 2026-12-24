package com.bory.qms.capa.domain.dto;

import java.util.Date;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** CAPA措施 */
public class CapaActionDTO
{
    @NotNull(message = "CAPA ID必填")
    private Long capaId;

    @NotBlank(message = "措施类型非法")
    @Pattern(regexp = "CONTAINMENT|CORRECTIVE|PREVENTIVE", message = "措施类型非法")
    private String actionType;

    @NotBlank(message = "措施内容必填")
    private String actionDescription;
    private Long ownerId;
    private Date plannedDate;

    public Long getCapaId() { return capaId; }
    public void setCapaId(Long v) { this.capaId = v; }
    public String getActionType() { return actionType; }
    public void setActionType(String v) { this.actionType = v; }
    public String getActionDescription() { return actionDescription; }
    public void setActionDescription(String v) { this.actionDescription = v; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long v) { this.ownerId = v; }
    public Date getPlannedDate() { return plannedDate; }
    public void setPlannedDate(Date v) { this.plannedDate = v; }
}
