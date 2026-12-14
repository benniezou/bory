package com.bory.hrm.person.domain;

import java.time.LocalDate;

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
 * HRM 组织任职历史，对应 hr_employee_assignment（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * assignment_type ∈ {PRIMARY, PART_TIME, TEMPORARY}（ck_assignment_type）；
 * end_date IS NULL OR end_date &gt;= start_date（ck_assignment_period）。end_date 为<b>含</b>日，
 * 异动执行关闭旧主职时置为「生效日前一天」（closePrimary 四参：id/companyId/endDate/operatorId）。
 * 同一员工同期至多一条 ACTIVE PRIMARY：服务层以 countPrimaryOverlap
 * 做半开区间 [start, end) 重叠校验（selectActivePrimary 仅供异动执行定位旧主职），
 * 本表无 DB 唯一键可表达该约束。
 * 该表<b>有 del_flag</b>（逻辑删除，BORY 口径 0/2）；<b>无 remark 列</b>：
 * 重写父类 remark 并声明 exist=false，避免 MP 生成不存在的列。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_assignment")
public class HrEmployeeAssignment extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 员工ID（逻辑引用 hr_employee；须与用工关系所属员工一致） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 用工关系ID（逻辑引用 hr_employment，须 ACTIVE；创建后冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employmentId;

    /** 组织ID（逻辑引用 hr_org，须 ACTIVE 且本公司） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;

    /** 岗位ID（逻辑引用 hr_position，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long positionId;

    /** 任职类型：PRIMARY/PART_TIME/TEMPORARY */
    private String assignmentType;

    /** 开始日期（含；创建后冻结，update 不作 SET） */
    private LocalDate startDate;

    /** 结束日期（含），NULL = 长期有效；ALWAYS 允许 update/关闭动作写入或清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate endDate;

    /** 任职状态：ACTIVE/CLOSED（关闭走 closePrimary，结束日=生效日前一天） */
    private String assignmentStatus;

    /** 产生该任职的异动单ID（直建任职为 NULL） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long changeId;

    /** 该表无 remark 列：屏蔽父类字段，避免 MP 映射到不存在的列 */
    @TableField(exist = false)
    private String remark;

    /** 删除标志（0正常 2已删除，BORY 逻辑删除值；任职结束走 CLOSED，不删除） */
    @TableLogic(value = "0", delval = "2")
    private String delFlag;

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

    public Long getEmploymentId()
    {
        return employmentId;
    }

    public void setEmploymentId(Long employmentId)
    {
        this.employmentId = employmentId;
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

    public String getAssignmentType()
    {
        return assignmentType;
    }

    public void setAssignmentType(String assignmentType)
    {
        this.assignmentType = assignmentType;
    }

    public LocalDate getStartDate()
    {
        return startDate;
    }

    public void setStartDate(LocalDate startDate)
    {
        this.startDate = startDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public String getAssignmentStatus()
    {
        return assignmentStatus;
    }

    public void setAssignmentStatus(String assignmentStatus)
    {
        this.assignmentStatus = assignmentStatus;
    }

    public Long getChangeId()
    {
        return changeId;
    }

    public void setChangeId(Long changeId)
    {
        this.changeId = changeId;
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

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
