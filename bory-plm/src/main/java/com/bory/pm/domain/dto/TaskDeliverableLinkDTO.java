package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 任务-交付物关系建立请求（pm-spec §1.4 / A03 §8.1 四关系）
 *
 * @author bory
 * @date 2026-12-27
 */
public class TaskDeliverableLinkDTO
{
    /** 交付物主档ID */
    @NotNull(message = "交付物ID不能为空")
    private Long deliverableId;
    /** 关系类型：PRODUCES/CONTRIBUTES/USES/VERIFIES */
    @NotBlank(message = "关系类型不能为空")
    @Pattern(regexp = "PRODUCES|CONTRIBUTES|USES|VERIFIES",
            message = "关系类型仅支持 PRODUCES/CONTRIBUTES/USES/VERIFIES")
    private String relationType;
    /** 进度归属主关系（1 时要求关系类型为 PRODUCES，且该交付物不得已有其他任务的主关系） */
    private Integer primaryFlag;
    private String remark;

    public Long getDeliverableId() { return deliverableId; }
    public void setDeliverableId(Long deliverableId) { this.deliverableId = deliverableId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public Integer getPrimaryFlag() { return primaryFlag; }
    public void setPrimaryFlag(Integer primaryFlag) { this.primaryFlag = primaryFlag; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
