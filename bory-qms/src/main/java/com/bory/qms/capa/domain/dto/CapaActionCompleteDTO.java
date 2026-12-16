package com.bory.qms.capa.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** CAPA措施完成 */
public class CapaActionCompleteDTO
{
    @NotNull(message = "措施ID必填")
    private Long capaActionId;

    @NotBlank(message = "措施完成必须填写完成证据")
    private String completionEvidence;

    public Long getCapaActionId() { return capaActionId; }
    public void setCapaActionId(Long v) { this.capaActionId = v; }
    public String getCompletionEvidence() { return completionEvidence; }
    public void setCompletionEvidence(String v) { this.completionEvidence = v; }
}
