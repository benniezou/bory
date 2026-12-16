package com.bory.qms.capa.domain.dto;

import java.util.Date;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** CAPA验证 */
public class CapaVerifyDTO
{
    private Long capaId;

    @NotBlank(message = "验证方法与验证标准必填")
    private String verificationMethod;

    @NotBlank(message = "验证方法与验证标准必填")
    private String verificationCriteria;

    @NotBlank(message = "验证结果必须为 PASS 或 FAIL")
    @Pattern(regexp = "PASS|FAIL", message = "验证结果必须为 PASS 或 FAIL")
    private String verificationResult;
    private String verificationComment;
    private Date nextReviewDate;

    public Long getCapaId() { return capaId; }
    public void setCapaId(Long v) { this.capaId = v; }
    public String getVerificationMethod() { return verificationMethod; }
    public void setVerificationMethod(String v) { this.verificationMethod = v; }
    public String getVerificationCriteria() { return verificationCriteria; }
    public void setVerificationCriteria(String v) { this.verificationCriteria = v; }
    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String v) { this.verificationResult = v; }
    public String getVerificationComment() { return verificationComment; }
    public void setVerificationComment(String v) { this.verificationComment = v; }
    public Date getNextReviewDate() { return nextReviewDate; }
    public void setNextReviewDate(Date v) { this.nextReviewDate = v; }
}
