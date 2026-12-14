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
 * HRM 劳动合同，对应 hr_employee_contract（20261214_q310_hrm_org_person.sql 冻结 DDL，21 列）。
 * <p>
 * 该表<b>有 del_flag</b>（逻辑删除，BORY 口径 0/2）与完整审计列，<b>无 remark 列</b>：
 * 重写父类 remark 并声明 exist=false，避免 MP 生成不存在的列。
 * contract_no 由服务端取号（"HT" + 雪花ID，uk_contract_no(company_id, contract_no) 兜底）；
 * contract_status 本表 DDL <b>无 CHECK 约束</b>（已核对迁移脚本，段 2 中仅
 * hr_employee/hr_employment/hr_employee_assignment/hr_employee_change 带 CHECK），
 * 服务层按 {DRAFT, SIGNED, ACTIVE, EXPIRED, TERMINATED} 白名单收口，默认 DRAFT。
 * end_date 为 ALWAYS 更新策略：update 传 null 即清空为无固定期限；renewal_remind_days 仅存储，
 * 到期提醒查询 V1 不做定时推送。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_contract")
public class HrEmployeeContract extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 合同编号（服务端取号 "HT"+雪花ID；uk(company_id, contract_no) 兜底） */
    private String contractNo;

    /** 员工ID（逻辑引用 hr_employee；创建后冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 用工关系ID（逻辑引用 hr_employment；创建后冻结） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employmentId;

    /** 合同类型（VARCHAR(30)，创建后冻结） */
    private String contractType;

    /** 签署方类型（VARCHAR(20)，如 COMPANY/PERSON） */
    private String signingPartyType;

    /** 签署方ID（可空，逻辑引用） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long signingPartyId;

    /** 开始日期（含） */
    private LocalDate startDate;

    /** 结束日期（含），NULL = 无固定期限；ALWAYS 允许 update 写入或清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate endDate;

    /** 签订日期 */
    private LocalDate signedDate;

    /** 合同状态：DRAFT/SIGNED/ACTIVE/EXPIRED/TERMINATED（DDL 无 CHECK，服务层白名单，默认 DRAFT） */
    private String contractStatus;

    /** 到期提醒天数（默认 30，仅存储；提醒推送 V1 不做） */
    private Integer renewalRemindDays;

    /** 合同附件ID（逻辑引用 hr_employee_attachment） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long attachmentId;

    /** 终止日期 */
    private LocalDate terminationDate;

    /** 终止原因（VARCHAR(500)） */
    private String terminationReason;

    /** 该表无 remark 列：屏蔽父类字段，避免 MP 映射到不存在的列 */
    @TableField(exist = false)
    private String remark;

    /** 删除标志（0正常 2已删除，BORY 逻辑删除值） */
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

    public String getContractNo()
    {
        return contractNo;
    }

    public void setContractNo(String contractNo)
    {
        this.contractNo = contractNo;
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

    public String getContractType()
    {
        return contractType;
    }

    public void setContractType(String contractType)
    {
        this.contractType = contractType;
    }

    public String getSigningPartyType()
    {
        return signingPartyType;
    }

    public void setSigningPartyType(String signingPartyType)
    {
        this.signingPartyType = signingPartyType;
    }

    public Long getSigningPartyId()
    {
        return signingPartyId;
    }

    public void setSigningPartyId(Long signingPartyId)
    {
        this.signingPartyId = signingPartyId;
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

    public LocalDate getSignedDate()
    {
        return signedDate;
    }

    public void setSignedDate(LocalDate signedDate)
    {
        this.signedDate = signedDate;
    }

    public String getContractStatus()
    {
        return contractStatus;
    }

    public void setContractStatus(String contractStatus)
    {
        this.contractStatus = contractStatus;
    }

    public Integer getRenewalRemindDays()
    {
        return renewalRemindDays;
    }

    public void setRenewalRemindDays(Integer renewalRemindDays)
    {
        this.renewalRemindDays = renewalRemindDays;
    }

    public Long getAttachmentId()
    {
        return attachmentId;
    }

    public void setAttachmentId(Long attachmentId)
    {
        this.attachmentId = attachmentId;
    }

    public LocalDate getTerminationDate()
    {
        return terminationDate;
    }

    public void setTerminationDate(LocalDate terminationDate)
    {
        this.terminationDate = terminationDate;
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
