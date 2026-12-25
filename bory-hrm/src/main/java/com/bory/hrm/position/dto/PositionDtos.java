package com.bory.hrm.position.dto;

import java.time.LocalDate;

import com.bory.hrm.position.domain.Job;
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.domain.JobGrade;
import com.bory.hrm.position.domain.JobLevel;
import com.bory.hrm.position.domain.OrgPosition;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.domain.PositionRelation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 岗位域（职级/岗位/组织编制）出入参 DTO（静态内嵌类，与 OrgDtos/PersonDtos 惯例一致）。
 * <p>
 * 三个 DTO 均不携带 companyId / delFlag / 审计字段：公司归属来自 CompanyContext，
 * 审计列由服务端写（Ruling L）。levelCode/positionCode 在 update 时由服务端强制沿用库中
 * 原值（前端传入被忽略）；OrgPositionSaveDTO 的 orgId/positionId/effectiveStart 组成唯一键
 * uk_org_position，update 时同样冻结（服务端沿用库中原值）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class PositionDtos
{
    private PositionDtos()
    {
    }

    /** 职级新增/修改入参 */
    public static class JobLevelSaveDTO
    {
        /** 职级ID（修改时必填，新增时忽略） */
        private Long id;

        /** 职级编码（列宽 VARCHAR(32)；修改时服务端沿用库中原值，禁改） */
        @NotBlank(message = "职级编码不能为空")
        @Size(max = 32, message = "职级编码长度不能超过32个字符")
        private String levelCode;

        /** 职级名称（列宽 VARCHAR(100)） */
        @NotBlank(message = "职级名称不能为空")
        @Size(max = 100, message = "职级名称长度不能超过100个字符")
        private String levelName;

        /** 职级排序值（越大越高，新增默认 0） */
        private Integer levelRank;

        /** 状态：ACTIVE/INACTIVE（新增默认 ACTIVE） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "职级状态只能为 ACTIVE 或 INACTIVE")
        private String status;

        /** 备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public JobLevel toEntity()
        {
            JobLevel level = new JobLevel();
            level.setId(id);
            level.setLevelCode(levelCode);
            level.setLevelName(levelName);
            level.setLevelRank(levelRank);
            level.setStatus(status);
            level.setRemark(remark);
            return level;
        }

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getLevelCode()
        {
            return levelCode;
        }

        public void setLevelCode(String levelCode)
        {
            this.levelCode = levelCode;
        }

        public String getLevelName()
        {
            return levelName;
        }

        public void setLevelName(String levelName)
        {
            this.levelName = levelName;
        }

        public Integer getLevelRank()
        {
            return levelRank;
        }

        public void setLevelRank(Integer levelRank)
        {
            this.levelRank = levelRank;
        }

        public String getStatus()
        {
            return status;
        }

        public void setStatus(String status)
        {
            this.status = status;
        }

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }
    }

    /** 岗位新增/修改入参 */
    public static class PositionSaveDTO
    {
        private Long id;
        @NotBlank(message = "岗位编码不能为空")
        @Size(max = 32, message = "岗位编码长度不能超过32个字符")
        private String positionCode;
        @NotBlank(message = "岗位名称不能为空")
        @Size(max = 100, message = "岗位名称长度不能超过100个字符")
        private String positionName;
        @Size(max = 200, message = "岗位全称长度不能超过200个字符")
        private String positionFullName;
        private Integer sortOrder;
        private Long jobCategoryId;
        private Long jobId;
        private Long jobLevelId;
        private Long jobGradeId;
        @Size(max = 1000, message = "岗位职责长度不能超过1000个字符")
        private String description;
        @Size(max = 1000, message = "任职资格长度不能超过1000个字符")
        private String qualificationRequired;
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "岗位状态只能为 ACTIVE 或 INACTIVE")
        private String status;
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public Position toEntity()
        {
            Position position = new Position();
            position.setId(id);
            position.setPositionCode(positionCode);
            position.setPositionName(positionName);
            position.setPositionFullName(positionFullName);
            position.setSortOrder(sortOrder);
            position.setJobCategoryId(jobCategoryId);
            position.setJobId(jobId);
            position.setJobLevelId(jobLevelId);
            position.setJobGradeId(jobGradeId);
            position.setDescription(description);
            position.setQualificationRequired(qualificationRequired);
            position.setStatus(status);
            position.setRemark(remark);
            return position;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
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
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }

    /** 组织岗位编制新增/修改入参 */
    public static class OrgPositionSaveDTO
    {
        /** 编制ID（修改时必填，新增时忽略） */
        private Long id;

        /** 组织ID（必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "组织ID不能为空")
        private Long orgId;

        /** 岗位ID（必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "岗位ID不能为空")
        private Long positionId;

        /** 批准编制人数（不允许为负，null 视为 0） */
        @Min(value = 0, message = "批准编制人数不能为负")
        private Integer approvedHeadcount;

        /** 警戒编制人数 */
        private Integer warningHeadcount;

        /** 生效日期（含；必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "生效日期不能为空")
        private LocalDate effectiveStart;

        /** 失效日期（不含，NULL = 长期有效） */
        private LocalDate effectiveEnd;

        /** 状态：ACTIVE/INACTIVE（新增默认 ACTIVE） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "编制状态只能为 ACTIVE 或 INACTIVE")
        private String status;

        public OrgPosition toEntity()
        {
            OrgPosition orgPosition = new OrgPosition();
            orgPosition.setId(id);
            orgPosition.setOrgId(orgId);
            orgPosition.setPositionId(positionId);
            orgPosition.setApprovedHeadcount(approvedHeadcount);
            orgPosition.setWarningHeadcount(warningHeadcount);
            orgPosition.setEffectiveStart(effectiveStart);
            orgPosition.setEffectiveEnd(effectiveEnd);
            orgPosition.setStatus(status);
            return orgPosition;
        }

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public Long getOrgId()
        {
            return orgId;
        }

        public void setOrgId(Long orgId)
        {
            this.orgId = orgId;
        }

        public Long getPositionId()
        {
            return positionId;
        }

        public void setPositionId(Long positionId)
        {
            this.positionId = positionId;
        }

        public Integer getApprovedHeadcount()
        {
            return approvedHeadcount;
        }

        public void setApprovedHeadcount(Integer approvedHeadcount)
        {
            this.approvedHeadcount = approvedHeadcount;
        }

        public Integer getWarningHeadcount()
        {
            return warningHeadcount;
        }

        public void setWarningHeadcount(Integer warningHeadcount)
        {
            this.warningHeadcount = warningHeadcount;
        }

        public LocalDate getEffectiveStart()
        {
            return effectiveStart;
        }

        public void setEffectiveStart(LocalDate effectiveStart)
        {
            this.effectiveStart = effectiveStart;
        }

        public LocalDate getEffectiveEnd()
        {
            return effectiveEnd;
        }

        public void setEffectiveEnd(LocalDate effectiveEnd)
        {
            this.effectiveEnd = effectiveEnd;
        }

        public String getStatus()
        {
            return status;
        }

        public void setStatus(String status)
        {
            this.status = status;
        }
    }

    public static class JobCategorySaveDTO
    {
        private Long id;
        @jakarta.validation.constraints.NotBlank(message = "职务类别编码不能为空")
        @jakarta.validation.constraints.Size(max = 32, message = "职务类别编码长度不能超过32")
        private String categoryCode;
        @jakarta.validation.constraints.NotBlank(message = "职务类别名称不能为空")
        @jakarta.validation.constraints.Size(max = 100, message = "职务类别名称长度不能超过100")
        private String categoryName;
        private Integer sortOrder;
        @jakarta.validation.constraints.Pattern(regexp = "ACTIVE|INACTIVE", message = "状态只能是ACTIVE或INACTIVE")
        private String status;
        @jakarta.validation.constraints.Size(max = 500, message = "备注长度不能超过500")
        private String remark;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getCategoryCode() { return categoryCode; }
        public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }

        public JobCategory toEntity()
        {
            JobCategory c = new JobCategory();
            c.setId(id);
            c.setCategoryCode(categoryCode);
            c.setCategoryName(categoryName);
            c.setSortOrder(sortOrder);
            c.setStatus(status);
            c.setRemark(remark);
            return c;
        }
    }

    public static class JobSaveDTO
    {
        private Long id;
        @jakarta.validation.constraints.NotBlank(message = "职务编码不能为空")
        @jakarta.validation.constraints.Size(max = 32, message = "职务编码长度不能超过32")
        private String jobCode;
        @jakarta.validation.constraints.NotBlank(message = "职务名称不能为空")
        @jakarta.validation.constraints.Size(max = 100, message = "职务名称长度不能超过100")
        private String jobName;
        @jakarta.validation.constraints.NotNull(message = "职务类别不能为空")
        private Long jobCategoryId;
        private Integer sortOrder;
        @jakarta.validation.constraints.Pattern(regexp = "ACTIVE|INACTIVE", message = "状态只能是ACTIVE或INACTIVE")
        private String status;
        @jakarta.validation.constraints.Size(max = 500, message = "备注长度不能超过500")
        private String remark;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getJobCode() { return jobCode; }
        public void setJobCode(String jobCode) { this.jobCode = jobCode; }
        public String getJobName() { return jobName; }
        public void setJobName(String jobName) { this.jobName = jobName; }
        public Long getJobCategoryId() { return jobCategoryId; }
        public void setJobCategoryId(Long jobCategoryId) { this.jobCategoryId = jobCategoryId; }
        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }

        public Job toEntity()
        {
            Job j = new Job();
            j.setId(id);
            j.setJobCode(jobCode);
            j.setJobName(jobName);
            j.setJobCategoryId(jobCategoryId);
            j.setSortOrder(sortOrder);
            j.setStatus(status);
            j.setRemark(remark);
            return j;
        }
    }

    public static class JobGradeSaveDTO
    {
        private Long id;
        @jakarta.validation.constraints.NotBlank(message = "职等编码不能为空")
        @jakarta.validation.constraints.Size(max = 32, message = "职等编码长度不能超过32")
        private String gradeCode;
        @jakarta.validation.constraints.NotBlank(message = "职等名称不能为空")
        @jakarta.validation.constraints.Size(max = 100, message = "职等名称长度不能超过100")
        private String gradeName;
        private Integer gradeRank;
        @jakarta.validation.constraints.Pattern(regexp = "ACTIVE|INACTIVE", message = "状态只能是ACTIVE或INACTIVE")
        private String status;
        @jakarta.validation.constraints.Size(max = 500, message = "备注长度不能超过500")
        private String remark;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getGradeCode() { return gradeCode; }
        public void setGradeCode(String gradeCode) { this.gradeCode = gradeCode; }
        public String getGradeName() { return gradeName; }
        public void setGradeName(String gradeName) { this.gradeName = gradeName; }
        public Integer getGradeRank() { return gradeRank; }
        public void setGradeRank(Integer gradeRank) { this.gradeRank = gradeRank; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }

        public JobGrade toEntity()
        {
            JobGrade g = new JobGrade();
            g.setId(id);
            g.setGradeCode(gradeCode);
            g.setGradeName(gradeName);
            g.setGradeRank(gradeRank);
            g.setStatus(status);
            g.setRemark(remark);
            return g;
        }
    }

    /** 岗位上下级关系新增/修改入参 */
    public static class PositionRelationSaveDTO
    {
        /** 关系ID（修改时必填，新增时忽略） */
        private Long id;

        /** 上级岗位ID（必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "上级岗位不能为空")
        private Long parentPositionId;

        /** 下级岗位ID（必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "下级岗位不能为空")
        private Long childPositionId;

        /** 关系类型（列宽 VARCHAR(30)；新增默认 REPORT_TO；update 时禁改） */
        @Size(max = 30, message = "关系类型长度不能超过30个字符")
        private String relationType;

        /** 生效日期（含；必填；update 时服务端沿用库中原值，禁改） */
        @NotNull(message = "生效日期不能为空")
        private LocalDate effectiveStartDate;

        /** 失效日期（不含，NULL = 长期有效） */
        private LocalDate effectiveEndDate;

        /** 状态：ACTIVE/INACTIVE（新增默认 ACTIVE） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "状态只能是ACTIVE或INACTIVE")
        private String status;

        /** 备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public PositionRelation toEntity()
        {
            PositionRelation relation = new PositionRelation();
            relation.setId(id);
            relation.setParentPositionId(parentPositionId);
            relation.setChildPositionId(childPositionId);
            relation.setRelationType(relationType);
            relation.setEffectiveStartDate(effectiveStartDate);
            relation.setEffectiveEndDate(effectiveEndDate);
            relation.setStatus(status);
            relation.setRemark(remark);
            return relation;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getParentPositionId() { return parentPositionId; }
        public void setParentPositionId(Long parentPositionId) { this.parentPositionId = parentPositionId; }
        public Long getChildPositionId() { return childPositionId; }
        public void setChildPositionId(Long childPositionId) { this.childPositionId = childPositionId; }
        public String getRelationType() { return relationType; }
        public void setRelationType(String relationType) { this.relationType = relationType; }
        public LocalDate getEffectiveStartDate() { return effectiveStartDate; }
        public void setEffectiveStartDate(LocalDate effectiveStartDate) { this.effectiveStartDate = effectiveStartDate; }
        public LocalDate getEffectiveEndDate() { return effectiveEndDate; }
        public void setEffectiveEndDate(LocalDate effectiveEndDate) { this.effectiveEndDate = effectiveEndDate; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }
}
