package com.bory.pm.domain.dto;

/**
 * 项目BOM关联/替换请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBomLinkDTO
{
    /** 项目ID，必填 */
    private Long projectId;
    /** 唯一BOM主档ID，必填 */
    private Long bomId;
    /** 使用BOM版本ID，必填 */
    private Long bomVersionId;
    /** 关联项目变更单号，可空 */
    private String changeNo;
    /** 版本变更原因：替换已有生效关联时必填，并写入BOM履历 */
    private String changeReason;
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getBomVersionId() { return bomVersionId; }
    public void setBomVersionId(Long bomVersionId) { this.bomVersionId = bomVersionId; }
    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
