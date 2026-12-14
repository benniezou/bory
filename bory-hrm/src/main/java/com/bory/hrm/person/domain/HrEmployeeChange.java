package com.bory.hrm.person.domain;

import java.time.LocalDate;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 人事异动及审计单，对应 hr_employee_change（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * change_type ∈ {TRANSFER, PROMOTION, DEMOTION, TERMINATION, OTHER}；
 * approval_status ∈ {DRAFT, PENDING, APPROVED, REJECTED}（ck_change_approval）；
 * execute_status ∈ {PENDING, EXECUTED, FAILED}（ck_change_execute）；uk_change_no(company_id, change_no)。
 * 审批/执行双轨：create 落 DRAFT + PENDING；approve 条件迁移至 APPROVED；
 * execute 消费 after_snapshot 落库并回写 before_snapshot，失败置 FAILED + execute_remark（≤500）。
 * 该表<b>无 del_flag</b>（审计单不删除，故不声明 @TableLogic）；<b>无 remark 列</b>：
 * 重写父类 remark 并声明 exist=false，避免 MP 生成不存在的列。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_change")
public class HrEmployeeChange extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 异动编号（服务端生成 "CH" + 雪花ID，uk(company_id, change_no)） */
    private String changeNo;

    /** 异动员工ID（逻辑引用 hr_employee） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 关联用工关系ID（TRANSFER/PROMOTION/DEMOTION/TERMINATION 必填，执行时校验 ACTIVE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employmentId;

    /** 异动类型：TRANSFER/PROMOTION/DEMOTION/TERMINATION/OTHER */
    private String changeType;

    /** 生效日期（NOT NULL；任职异动以「生效日前一天」关闭旧主职） */
    private LocalDate effectiveDate;

    /** 异动原因（VARCHAR(1000)） */
    private String reason;

    /** 执行前快照（执行时回写，JSON 文本；旧任职 JSON 或 NULL） */
    private String beforeSnapshot;

    /** 目标快照（执行依据，JSON 文本；任职异动须含 assignment 节点） */
    private String afterSnapshot;

    /** 审批状态：DRAFT/PENDING/APPROVED/REJECTED */
    private String approvalStatus;

    /** 审批人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approvedBy;

    /** 审批时间 */
    private Date approvedTime;

    /** 执行状态：PENDING/EXECUTED/FAILED */
    private String executeStatus;

    /** 执行备注（失败原因，VARCHAR(500)，服务层截断） */
    private String executeRemark;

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

    public String getChangeNo()
    {
        return changeNo;
    }

    public void setChangeNo(String changeNo)
    {
        this.changeNo = changeNo;
    }

    public Long getEmployeeId()
    {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId)
    {
        this.employeeId = employeeId;
    }

    public Long getEmploymentId()
    {
        return employmentId;
    }

    public void setEmploymentId(Long employmentId)
    {
        this.employmentId = employmentId;
    }

    public String getChangeType()
    {
        return changeType;
    }

    public void setChangeType(String changeType)
    {
        this.changeType = changeType;
    }

    public LocalDate getEffectiveDate()
    {
        return effectiveDate;
    }

    public void setEffectiveDate(LocalDate effectiveDate)
    {
        this.effectiveDate = effectiveDate;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }

    public String getBeforeSnapshot()
    {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot)
    {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getAfterSnapshot()
    {
        return afterSnapshot;
    }

    public void setAfterSnapshot(String afterSnapshot)
    {
        this.afterSnapshot = afterSnapshot;
    }

    public String getApprovalStatus()
    {
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus)
    {
        this.approvalStatus = approvalStatus;
    }

    public Long getApprovedBy()
    {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy)
    {
        this.approvedBy = approvedBy;
    }

    public Date getApprovedTime()
    {
        return approvedTime;
    }

    public void setApprovedTime(Date approvedTime)
    {
        this.approvedTime = approvedTime;
    }

    public String getExecuteStatus()
    {
        return executeStatus;
    }

    public void setExecuteStatus(String executeStatus)
    {
        this.executeStatus = executeStatus;
    }

    public String getExecuteRemark()
    {
        return executeRemark;
    }

    public void setExecuteRemark(String executeRemark)
    {
        this.executeRemark = executeRemark;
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
