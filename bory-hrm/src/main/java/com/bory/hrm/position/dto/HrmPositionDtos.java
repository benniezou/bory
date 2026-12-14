package com.bory.hrm.position.dto;

import java.time.LocalDate;

import com.bory.hrm.position.domain.HrJobLevel;
import com.bory.hrm.position.domain.HrOrgPosition;
import com.bory.hrm.position.domain.HrPosition;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 岗位域（职级/岗位/组织编制）出入参 DTO（静态内嵌类，与 HrmOrgDtos/HrmPersonDtos 惯例一致）。
 * <p>
 * 三个 DTO 均不携带 companyId / delFlag / 审计字段：公司归属来自 HrmCompanyContext，
 * 审计列由服务端写（Ruling L）。levelCode/positionCode 在 update 时由服务端强制沿用库中
 * 原值（前端传入被忽略）；OrgPositionSaveDTO 的 orgId/positionId/effectiveStart 组成唯一键
 * uk_org_position，update 时同样冻结（服务端沿用库中原值）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmPositionDtos
{
    private HrmPositionDtos()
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

        public HrJobLevel toEntity()
        {
            HrJobLevel level = new HrJobLevel();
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
        /** 岗位ID（修改时必填，新增时忽略） */
        private Long id;

        /** 岗位编码（列宽 VARCHAR(32)；修改时服务端沿用库中原值，禁改） */
        @NotBlank(message = "岗位编码不能为空")
        @Size(max = 32, message = "岗位编码长度不能超过32个字符")
        private String positionCode;

        /** 岗位名称（列宽 VARCHAR(100)） */
        @NotBlank(message = "岗位名称不能为空")
        @Size(max = 100, message = "岗位名称长度不能超过100个字符")
        private String positionName;

        /** 岗位类别（列宽 VARCHAR(30)） */
        @Size(max = 30, message = "岗位类别长度不能超过30个字符")
        private String positionCategory;

        /** 默认职级ID（非空时须存在且 ACTIVE） */
        private Long jobLevelId;

        /** 上级岗位ID（非空时须存在且不得为自身） */
        private Long parentPositionId;

        /** 岗位描述（列宽 VARCHAR(1000)） */
        @Size(max = 1000, message = "岗位描述长度不能超过1000个字符")
        private String description;

        /** 是否需要资质（0否 1是，新增默认 0） */
        private Integer qualificationRequired;

        /** 状态：ACTIVE/INACTIVE（新增默认 ACTIVE） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "岗位状态只能为 ACTIVE 或 INACTIVE")
        private String status;

        /** 备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public HrPosition toEntity()
        {
            HrPosition position = new HrPosition();
            position.setId(id);
            position.setPositionCode(positionCode);
            position.setPositionName(positionName);
            position.setPositionCategory(positionCategory);
            position.setJobLevelId(jobLevelId);
            position.setParentPositionId(parentPositionId);
            position.setDescription(description);
            position.setQualificationRequired(qualificationRequired);
            position.setStatus(status);
            position.setRemark(remark);
            return position;
        }

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getPositionCode()
        {
            return positionCode;
        }

        public void setPositionCode(String positionCode)
        {
            this.positionCode = positionCode;
        }

        public String getPositionName()
        {
            return positionName;
        }

        public void setPositionName(String positionName)
        {
            this.positionName = positionName;
        }

        public String getPositionCategory()
        {
            return positionCategory;
        }

        public void setPositionCategory(String positionCategory)
        {
            this.positionCategory = positionCategory;
        }

        public Long getJobLevelId()
        {
            return jobLevelId;
        }

        public void setJobLevelId(Long jobLevelId)
        {
            this.jobLevelId = jobLevelId;
        }

        public Long getParentPositionId()
        {
            return parentPositionId;
        }

        public void setParentPositionId(Long parentPositionId)
        {
            this.parentPositionId = parentPositionId;
        }

        public String getDescription()
        {
            return description;
        }

        public void setDescription(String description)
        {
            this.description = description;
        }

        public Integer getQualificationRequired()
        {
            return qualificationRequired;
        }

        public void setQualificationRequired(Integer qualificationRequired)
        {
            this.qualificationRequired = qualificationRequired;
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

        public HrOrgPosition toEntity()
        {
            HrOrgPosition orgPosition = new HrOrgPosition();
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
}
