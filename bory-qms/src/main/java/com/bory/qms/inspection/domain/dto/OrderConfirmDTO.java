package com.bory.qms.inspection.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 质量判定（确认） */
public class OrderConfirmDTO
{
    @NotBlank(message = "确认判定结果必填")
    @Pattern(regexp = "PASS|FAIL|CONCESSION", message = "确认判定结果非法")
    private String result;

    private String conclusion;

    public String getResult() { return result; }
    public void setResult(String v) { this.result = v; }
    public String getConclusion() { return conclusion; }
    public void setConclusion(String v) { this.conclusion = v; }
}
