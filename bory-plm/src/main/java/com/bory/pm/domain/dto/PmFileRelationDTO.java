package com.bory.pm.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 文件业务关联请求（文件挂到项目/任务/交付物等业务对象）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFileRelationDTO
{
    /** 项目ID，空时取文件所属项目 */
    private Long projectId;
    /** 业务对象类型：PROJECT/TASK/DELIVERABLE/REQUIREMENT/PROTOTYPE/ISSUE/CHANGE/OTHER */
    @NotBlank(message = "不支持的业务对象类型")
    @Pattern(regexp = "PROJECT|TASK|DELIVERABLE|REQUIREMENT|PROTOTYPE|ISSUE|CHANGE|OTHER",
            message = "不支持的业务对象类型")
    private String objectType;
    /** 业务对象ID */
    @NotNull(message = "业务对象ID不能为空")
    private Long objectId;
    /** 文件关系类型：ATTACHMENT/REFERENCE/DELIVERABLE */
    @NotBlank(message = "不支持的文件关系类型")
    @Pattern(regexp = "ATTACHMENT|REFERENCE|DELIVERABLE", message = "不支持的文件关系类型")
    private String relationType;
    /** 是否主文件(0否 1是)，空默认 0 */
    @Min(value = 0, message = "是否主文件只能为 0 或 1")
    @Max(value = 1, message = "是否主文件只能为 0 或 1")
    private Integer isPrimary;
    /** 备注 */
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
