package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * 试制品质检验批次关联请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmQaLinkSaveDTO
{
    /** 项目ID，必填 */
    @NotNull(message = "项目ID不能为空")
    private Long projectId;
    /** 试制记录ID，必填 */
    @NotNull(message = "试制记录ID必须为正整数")
    @Positive(message = "试制记录ID必须为正整数")
    private Long prototypeId;
    /** 品质检验批次ID，必填（仅校验正整数，不跨模块校验） */
    @NotNull(message = "品质检验批次ID必须为正整数")
    @Positive(message = "品质检验批次ID必须为正整数")
    private Long inspLotId;
    /** 检验关联类型 erp_pm_qa_link_type：IQC/IPQC/FQC/OQC，空则 IQC */
    @Pattern(regexp = "IQC|IPQC|FQC|OQC", message = "检验关联类型取值非法")
    private String linkType;
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPrototypeId() { return prototypeId; }
    public void setPrototypeId(Long prototypeId) { this.prototypeId = prototypeId; }
    public Long getInspLotId() { return inspLotId; }
    public void setInspLotId(Long inspLotId) { this.inspLotId = inspLotId; }
    public String getLinkType() { return linkType; }
    public void setLinkType(String linkType) { this.linkType = linkType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
