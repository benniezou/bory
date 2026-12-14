package com.bory.hrm.person.domain;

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
 * HRM 员工扩展信息，对应 hr_employee_extension（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 与 hr_employee 一对一（uk_employee_extension(employee_id)），承载学历/住址/紧急联系人/
 * 银行账户等非主档信息。bank_account_encrypted 列名沿用加密升级点（V1 原样存储）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_extension")
public class HrEmployeeExtension extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 员工ID（唯一键，关联 hr_employee.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 学历（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String educationLevel;

    /** 毕业院校（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String graduateSchool;

    /** 专业（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String major;

    /** 住址（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String address;

    /** 紧急联系人（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String emergencyContact;

    /** 紧急联系电话（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String emergencyPhone;

    /** 银行账号（列名沿用加密升级点，V1 原样存储；可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankAccountEncrypted;

    /** 开户行（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankName;

    /**
     * 备注：重写父类 BaseEntity 的同名字段（MyBatis-Plus 按字段名排除父类重载属性），
     * 以便单独声明 updateStrategy=ALWAYS 支持清空；读写得走下方重写的 getter/setter。
     */
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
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

    public Long getEmployeeId()
    {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId)
    {
        this.employeeId = employeeId;
    }

    public String getEducationLevel()
    {
        return educationLevel;
    }

    public void setEducationLevel(String educationLevel)
    {
        this.educationLevel = educationLevel;
    }

    public String getGraduateSchool()
    {
        return graduateSchool;
    }

    public void setGraduateSchool(String graduateSchool)
    {
        this.graduateSchool = graduateSchool;
    }

    public String getMajor()
    {
        return major;
    }

    public void setMajor(String major)
    {
        this.major = major;
    }

    public String getAddress()
    {
        return address;
    }

    public void setAddress(String address)
    {
        this.address = address;
    }

    public String getEmergencyContact()
    {
        return emergencyContact;
    }

    public void setEmergencyContact(String emergencyContact)
    {
        this.emergencyContact = emergencyContact;
    }

    public String getEmergencyPhone()
    {
        return emergencyPhone;
    }

    public void setEmergencyPhone(String emergencyPhone)
    {
        this.emergencyPhone = emergencyPhone;
    }

    public String getBankAccountEncrypted()
    {
        return bankAccountEncrypted;
    }

    public void setBankAccountEncrypted(String bankAccountEncrypted)
    {
        this.bankAccountEncrypted = bankAccountEncrypted;
    }

    public String getBankName()
    {
        return bankName;
    }

    public void setBankName(String bankName)
    {
        this.bankName = bankName;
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
