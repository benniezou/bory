package com.bory.hrm.person.domain;

import java.time.LocalDate;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 员工技能，对应 hr_employee_skill（20261214_q310_hrm_org_person.sql 冻结 DDL，17 列）。
 * <p>
 * 该表<b>有审计列、无 del_flag、无 remark 列</b>：继承 BaseEntity 并重写 remark 屏蔽
 * （exist=false），<b>不加 @TableLogic</b>——remove 为物理删除。
 * 核验结果不可手改：verified_by/verified_time/verification_status 仅能经 verify 动作
 * （Mapper.markVerified 三参：id/companyId/operatorId，条件 verification_status='PENDING'）
 * 由服务端盖章，update 一律冻结；create 时 verification_status 强制 PENDING，
 * skill_status 默认 ACTIVE。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_skill")
public class HrEmployeeSkill extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 员工ID（逻辑引用 hr_employee；创建后冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 技能编码（VARCHAR(32)；创建后冻结） */
    private String skillCode;

    /** 技能名称（VARCHAR(100)，update 可改） */
    private String skillName;

    /** 技能等级（VARCHAR(20)） */
    private String skillLevel;

    /** 证书编号（VARCHAR(100)） */
    private String certificateNo;

    /** 发证日期 */
    private LocalDate issueDate;

    /** 证书到期日期 */
    private LocalDate expiryDate;

    /** 核验状态：PENDING/VERIFIED（仅 verify 动作可置 VERIFIED，update 冻结） */
    private String verificationStatus;

    /** 核验人（verify 动作盖章，update 冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long verifiedBy;

    /** 核验时间（verify 动作盖章，update 冻结） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date verifiedTime;

    /** 技能状态：默认 ACTIVE（VARCHAR(20)） */
    private String skillStatus;

    /** 该表无 remark 列：屏蔽父类字段，避免 MP 映射到不存在的列 */
    @TableField(exist = false)
    private String remark;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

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

    public String getVerificationStatus()
    {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus)
    {
        this.verificationStatus = verificationStatus;
    }

    public Long getVerifiedBy()
    {
        return verifiedBy;
    }

    public void setVerifiedBy(Long verifiedBy)
    {
        this.verifiedBy = verifiedBy;
    }

    public Date getVerifiedTime()
    {
        return verifiedTime;
    }

    public void setVerifiedTime(Date verifiedTime)
    {
        this.verifiedTime = verifiedTime;
    }

    public String getSkillStatus()
    {
        return skillStatus;
    }

    public void setSkillStatus(String skillStatus)
    {
        this.skillStatus = skillStatus;
    }

    @Override
    public String getRemark()
    {
        return remark;
    }

    @Override
    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
