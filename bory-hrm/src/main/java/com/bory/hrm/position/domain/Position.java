package com.bory.hrm.position.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 岗位，对应 hr_position。
 * <p>
 * position_code 公司内唯一且创建后不可变更（服务 update 路径强制沿用库中原值）；
 * job_category_id / job_id / job_level_id / job_grade_id 为逻辑引用主数据（不建外键），
 * 可空列声明 ALWAYS 以支持编辑清空（BORY 全表单 PUT 惯例）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_position")
public class Position extends BaseEntity
{
    private static final long serialVersionUID = 1L;
    @TableId(type = IdType.ASSIGN_ID) @JsonSerialize(using = ToStringSerializer.class) private Long id;
    @JsonSerialize(using = ToStringSerializer.class) private Long companyId;
    private String positionCode;
    private String positionName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String positionFullName;
    private Integer sortOrder;
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long jobCategoryId;
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long jobId;
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long jobLevelId;
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long jobGradeId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String description;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String qualificationRequired;
    private String status;
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS) private String remark;
    @TableLogic(value = "0", delval = "2") private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPositionCode() { return positionCode; }
    public void setPositionCode(String positionCode) { this.positionCode = positionCode; }
    public String getPositionName() { return positionName; }
    public void setPositionName(String positionName) { this.positionName = positionName; }
    public String getPositionFullName() { return positionFullName; }
    public void setPositionFullName(String positionFullName) { this.positionFullName = positionFullName; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public Long getJobCategoryId() { return jobCategoryId; }
    public void setJobCategoryId(Long jobCategoryId) { this.jobCategoryId = jobCategoryId; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public Long getJobLevelId() { return jobLevelId; }
    public void setJobLevelId(Long jobLevelId) { this.jobLevelId = jobLevelId; }
    public Long getJobGradeId() { return jobGradeId; }
    public void setJobGradeId(Long jobGradeId) { this.jobGradeId = jobGradeId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getQualificationRequired() { return qualificationRequired; }
    public void setQualificationRequired(String qualificationRequired) { this.qualificationRequired = qualificationRequired; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    @Override public String getRemark() { return remark; }
    @Override public void setRemark(String remark) { this.remark = remark; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
