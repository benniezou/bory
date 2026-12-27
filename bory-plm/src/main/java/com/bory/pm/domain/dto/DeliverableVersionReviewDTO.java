package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 交付物版本评审请求（pm-spec §8.2 /version/{versionId}/review：ACCEPTED/REJECTED
 * 落评审四要素——评审人/时间/结论/意见，SATISFIED 条件6）
 *
 * @author bory
 * @date 2026-12-27
 */
public class DeliverableVersionReviewDTO
{
    /** ACCEPT/REJECT */
    @NotBlank(message = "评审结论不能为空")
    @Pattern(regexp = "ACCEPT|REJECT", message = "评审结论仅支持 ACCEPT/REJECT")
    private String result;
    /** 评审意见（验收证据可追溯要求，必填） */
    @NotBlank(message = "评审意见不能为空")
    private String opinion;

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }
}
