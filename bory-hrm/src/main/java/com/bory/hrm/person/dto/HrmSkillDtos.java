package com.bory.hrm.person.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 员工技能出入参 DTO（静态内嵌类，与 HrmPersonDtos 惯例一致）。
 * <p>
 * 核验结果不可手改：DTO <b>不携带</b> verificationStatus/verifiedBy/verifiedTime，
 * 核验只走 verify 动作（POST /{id}/verify，Mapper.markVerified 三参盖章）；
 * create 时 employeeId/skillCode 必填，核验状态强制 PENDING、技能状态默认 ACTIVE；
 * update 冻结 employeeId/skillCode 与全部核验列。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmSkillDtos
{
    private HrmSkillDtos()
    {
    }

    /** 技能新增入参 */
    public static class SkillSaveDTO
    {
        /** 员工ID（须存在且本公司） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 技能编码（列宽 VARCHAR(32)，创建后冻结） */
        @NotBlank(message = "技能编码不能为空")
        @Size(max = 32, message = "技能编码长度不能超过32个字符")
        private String skillCode;

        /** 技能名称（列宽 VARCHAR(100)） */
        @NotBlank(message = "技能名称不能为空")
        @Size(max = 100, message = "技能名称长度不能超过100个字符")
        private String skillName;

        /** 技能等级（列宽 VARCHAR(20)） */
        @Size(max = 20, message = "技能等级长度不能超过20个字符")
        private String skillLevel;

        /** 证书编号（列宽 VARCHAR(100)） */
        @Size(max = 100, message = "证书编号长度不能超过100个字符")
        private String certificateNo;

        /** 发证日期 */
        private LocalDate issueDate;

        /** 证书到期日期 */
        private LocalDate expiryDate;

        /** 技能状态：默认 ACTIVE（null 走默认） */
        @Size(max = 20, message = "技能状态长度不能超过20个字符")
        private String skillStatus;

        public Long getEmployeeId()
        {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId)
        {
            this.employeeId = employeeId;
        }

        public String getSkillCode()
        {
            return skillCode;
        }

        public void setSkillCode(String skillCode)
        {
            this.skillCode = skillCode;
        }

        public String getSkillName()
        {
            return skillName;
        }

        public void setSkillName(String skillName)
        {
            this.skillName = skillName;
        }

        public String getSkillLevel()
        {
            return skillLevel;
        }

        public void setSkillLevel(String skillLevel)
        {
            this.skillLevel = skillLevel;
        }

        public String getCertificateNo()
        {
            return certificateNo;
        }

        public void setCertificateNo(String certificateNo)
        {
            this.certificateNo = certificateNo;
        }

        public LocalDate getIssueDate()
        {
            return issueDate;
        }

        public void setIssueDate(LocalDate issueDate)
        {
            this.issueDate = issueDate;
        }

        public LocalDate getExpiryDate()
        {
            return expiryDate;
        }

        public void setExpiryDate(LocalDate expiryDate)
        {
            this.expiryDate = expiryDate;
        }

        public String getSkillStatus()
        {
            return skillStatus;
        }

        public void setSkillStatus(String skillStatus)
        {
            this.skillStatus = skillStatus;
        }
    }

    /** 技能修改入参：employeeId/skillCode 与核验列冻结，禁改 */
    public static class SkillUpdateDTO
    {
        /** 技能ID */
        @NotNull(message = "技能ID不能为空")
        private Long id;

        /** 技能名称（null = 不修改） */
        @Size(max = 100, message = "技能名称长度不能超过100个字符")
        private String skillName;

        /** 技能等级（null = 不修改） */
        @Size(max = 20, message = "技能等级长度不能超过20个字符")
        private String skillLevel;

        /** 证书编号（null = 不修改） */
        @Size(max = 100, message = "证书编号长度不能超过100个字符")
        private String certificateNo;

        /** 发证日期（null = 不修改） */
        private LocalDate issueDate;

        /** 证书到期日期（null = 不修改） */
        private LocalDate expiryDate;

        /** 技能状态（null = 不修改） */
        @Size(max = 20, message = "技能状态长度不能超过20个字符")
        private String skillStatus;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getSkillName()
        {
            return skillName;
        }

        public void setSkillName(String skillName)
        {
            this.skillName = skillName;
        }

        public String getSkillLevel()
        {
            return skillLevel;
        }

        public void setSkillLevel(String skillLevel)
        {
            this.skillLevel = skillLevel;
        }

        public String getCertificateNo()
        {
            return certificateNo;
        }

        public void setCertificateNo(String certificateNo)
        {
            this.certificateNo = certificateNo;
        }

        public LocalDate getIssueDate()
        {
            return issueDate;
        }

        public void setIssueDate(LocalDate issueDate)
        {
            this.issueDate = issueDate;
        }

        public LocalDate getExpiryDate()
        {
            return expiryDate;
        }

        public void setExpiryDate(LocalDate expiryDate)
        {
            this.expiryDate = expiryDate;
        }

        public String getSkillStatus()
        {
            return skillStatus;
        }

        public void setSkillStatus(String skillStatus)
        {
            this.skillStatus = skillStatus;
        }
    }
}
