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
 * HRM 用工关系历史，对应 hr_employment（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * E1~E4 冻结口径：employment_type ∈ {LABOR_CONTRACT, SERVICE_AGREEMENT, DISPATCH, OTHER}；
 * source_type ∈ {DIRECT, AGENCY}；settlement_party_type ∈ {PERSON, SUPPLIER} 且
 * settlement_party_id NOT NULL；uk_employment_no(company_id, employment_no)。
 * 与 DDL 对齐的数据库 CHECK：AGENCY ⇒ provider_id 非空且 = settlement_party_id（ck_employment_agency）、
 * end_date IS NULL OR end_date &gt;= start_date（ck_employment_period）。
 * 生命周期：ACTIVE →（endEmployment）→ ENDED，状态只经结束动作流转，不做物理删除。
 * 该表<b>无 remark 列</b>：重写父类 remark 字段并声明 exist=false，避免 MP 生成不存在的列
 * （MyBatis-Plus 按字段名排除父类重载属性）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employment")
public class HrEmployment extends BaseEntity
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

    /** 用工编号（服务端按 EMPLOYMENT 序列取号，uk(company_id, employment_no)） */
    private String employmentNo;

    /** 用工类型：LABOR_CONTRACT/SERVICE_AGREEMENT/DISPATCH/OTHER（E2，创建后冻结） */
    private String employmentType;

    /** 用工来源：DIRECT/AGENCY（AGENCY 即劳务公司派遣，创建后冻结） */
    private String sourceType;

    /** 劳务供应商ID（逻辑引用 BORY supplier_id；AGENCY 时必填且 = settlementPartyId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long providerId;

    /** 开始日期（含；允许更新，改期须重跑期间重叠校验） */
    private LocalDate startDate;

    /** 结束日期（不含），NULL = 长期有效；ALWAYS 允许 update/结束动作写入或清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate endDate;

    /** 结算对象类型：PERSON/SUPPLIER（E1，AGENCY 作废） */
    private String settlementPartyType;

    /** 结算对象ID（E3 NOT NULL）：PERSON 时即员工本人，SUPPLIER 时为 BORY supplier_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long settlementPartyId;

    /** 用工状态：ACTIVE/ENDED（只经 endEmployment 流转，禁止改回） */
    private String employmentStatus;

    /** 结束原因（endEmployment 写入，VARCHAR(500)） */
    private String terminationReason;

    /** 该表无 remark 列：屏蔽父类字段，避免 MP 映射到不存在的列 */
    @TableField(exist = false)
    private String remark;

    /** 删除标志（0正常 2已删除，BORY 逻辑删除值；用工关系结束走 ENDED，不删除） */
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

    public String getEmploymentNo()
    {
        return employmentNo;
    }

    public void setEmploymentNo(String employmentNo)
    {
        this.employmentNo = employmentNo;
    }

    public String getEmploymentType()
    {
        return employmentType;
    }

    public void setEmploymentType(String employmentType)
    {
        this.employmentType = employmentType;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getProviderId()
    {
        return providerId;
    }

    public void setProviderId(Long providerId)
    {
        this.providerId = providerId;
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

    public String getSettlementPartyType()
    {
        return settlementPartyType;
    }

    public void setSettlementPartyType(String settlementPartyType)
    {
        this.settlementPartyType = settlementPartyType;
    }

    public Long getSettlementPartyId()
    {
        return settlementPartyId;
    }

    public void setSettlementPartyId(Long settlementPartyId)
    {
        this.settlementPartyId = settlementPartyId;
    }

    public String getEmploymentStatus()
    {
        return employmentStatus;
    }

    public void setEmploymentStatus(String employmentStatus)
    {
        this.employmentStatus = employmentStatus;
    }

    public String getTerminationReason()
    {
        return terminationReason;
    }

    public void setTerminationReason(String terminationReason)
    {
        this.terminationReason = terminationReason;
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
