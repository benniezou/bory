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
 * HRM 人员身份主档，对应 hr_employee（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 员工与劳务共用本表，person_category（EMPLOYEE/LABOR）决定取号序列。
 * 表内<b>无任何账号列</b>；id_no_encrypted 为证件号列（V1 原样存储），
 * id_no_hmac 为 HMAC-SHA256 摘要，支撑 (company_id, id_no_hmac) 唯一防重。
 * 两个证件列绝不经 HTTP 出参暴露：对外一律走 EmployeeVo 的 idNoMasked（Ruling S）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee")
public class HrEmployee extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 人员编号（服务端按 person_category 取号，创建后不可变更） */
    private String employeeNo;

    /** 人员类别：EMPLOYEE/LABOR（创建后不可变更） */
    private String personCategory;

    /** 姓名 */
    private String employeeName;

    /** 性别（可清空：ALWAYS 允许 update 置 NULL） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String gender;

    /** 生日（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate birthday;

    /** 手机号（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String mobile;

    /** 邮箱（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String email;

    /** 证件类型（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String idType;

    /** 证件号（V1 沿用列名原样存储；绝不入出参 VO，出参只回显掩码） */
    private String idNoEncrypted;

    /** 证件号 HMAC-SHA256 十六进制，防重复建档；绝不入出参 VO */
    private String idNoHmac;

    /** 国籍（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nationality;

    /** 员工状态：默认 ACTIVE */
    private String employeeStatus;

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

    public String getEmployeeNo()
    {
        return employeeNo;
    }

    public void setEmployeeNo(String employeeNo)
    {
        this.employeeNo = employeeNo;
    }

    public String getPersonCategory()
    {
        return personCategory;
    }

    public void setPersonCategory(String personCategory)
    {
        this.personCategory = personCategory;
    }

    public String getEmployeeName()
    {
        return employeeName;
    }

    public void setEmployeeName(String employeeName)
    {
        this.employeeName = employeeName;
    }

    public String getGender()
    {
        return gender;
    }

    public void setGender(String gender)
    {
        this.gender = gender;
    }

    public LocalDate getBirthday()
    {
        return birthday;
    }

    public void setBirthday(LocalDate birthday)
    {
        this.birthday = birthday;
    }

    public String getMobile()
    {
        return mobile;
    }

    public void setMobile(String mobile)
    {
        this.mobile = mobile;
    }

    public String getEmail()
    {
        return email;
    }

    public void setEmail(String email)
    {
        this.email = email;
    }

    public String getIdType()
    {
        return idType;
    }

    public void setIdType(String idType)
    {
        this.idType = idType;
    }

    public String getIdNoEncrypted()
    {
        return idNoEncrypted;
    }

    public void setIdNoEncrypted(String idNoEncrypted)
    {
        this.idNoEncrypted = idNoEncrypted;
    }

    public String getIdNoHmac()
    {
        return idNoHmac;
    }

    public void setIdNoHmac(String idNoHmac)
    {
        this.idNoHmac = idNoHmac;
    }

    public String getNationality()
    {
        return nationality;
    }

    public void setNationality(String nationality)
    {
        this.nationality = nationality;
    }

    public String getEmployeeStatus()
    {
        return employeeStatus;
    }

    public void setEmployeeStatus(String employeeStatus)
    {
        this.employeeStatus = employeeStatus;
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
