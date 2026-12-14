package com.bory.hrm.person.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 班组派工，对应 hr_employee_team_assignment（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 该表<b>有审计列与 remark 列、无 del_flag</b>：继承 BaseEntity（remark 为真实列，不做屏蔽），
 * <b>不加 @TableLogic</b>——remove 为物理删除。
 * production_team_id 仅逻辑引用生产模块班组主数据：<b>不建 FK、不依赖 bory-mes</b>
 * （跨模块通过 hr_integration_outbox 协作）；assignment_type/source_type 默认 PRIMARY/HRM；
 * 同员工同班组 ACTIVE 记录期间不得重叠（countOverlap 半开区间，支持 excludeId 排除自身）。
 * end_date 为 ALWAYS 更新策略：update 传 null 即清空为长期有效。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_team_assignment")
public class HrEmployeeTeamAssignment extends BaseEntity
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

    /** 用工关系ID（逻辑引用 hr_employment，须 ACTIVE 且员工匹配；创建后冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employmentId;

    /** 生产班组ID（仅逻辑引用，不建 FK、不依赖 bory-mes） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionTeamId;

    /** 派工类型：PRIMARY/PART_TIME/TEMPORARY（默认 PRIMARY；与 ck_assignment_type 同口径） */
    private String assignmentType;

    /** 开始日期（含） */
    private LocalDate startDate;

    /** 结束日期（含），NULL = 长期有效；ALWAYS 允许 update 写入或清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate endDate;

    /** 派工状态：ACTIVE/CLOSED（默认 ACTIVE） */
    private String assignmentStatus;

    /** 来源类型：默认 HRM（VARCHAR(20)） */
    private String sourceType;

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

    public Long getProductionTeamId()
    {
        return productionTeamId;
    }

    public void setProductionTeamId(Long productionTeamId)
    {
        this.productionTeamId = productionTeamId;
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

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }
}
