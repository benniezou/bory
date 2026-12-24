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
 * HRM 员工统一身份主档，对应 hr_employee。
 * <p>
 * 正式工、劳务工、合约工、宝妈统一使用本表，person_category
 * （EMPLOYEE/LABOR/CONTRACT/MOM）决定全局工号取号序列；
 * 主档不绑定公司，员工所属公司通过 hr_employment / hr_employee_assignment 等业务关系确定。
 * 证件、地址、健康等个人资料由 hr_employee_extension 独立存储；本表不含任何账号列。
 * 读路径一律经 EmployeeVo 脱敏出参。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee")
public class Employee extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工工号（全局唯一，服务端按 person_category 取号，创建后不可变更） */
    private String code;

    /** 自然编号（旧系统迁移对账键，全局唯一） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String naturalNo;

    /** 人员类别：EMPLOYEE/LABOR/CONTRACT/MOM（创建后不可变更） */
    private String personCategory;

    /** 姓名 */
    private String employeeName;

    /** 英文姓名（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nameEn;

    /** 性别（可清空） */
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

    /** 员工照片附件ID（sys_file.id，可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long photoAttachmentId;

    /** 档案所有者用户ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 员工状态：默认 ACTIVE（过渡兼容列，后续由 hr_employment 派生） */
    private String employeeStatus;

    /**
     * 备注：重写父类 BaseEntity 的同名字段，单独声明 updateStrategy=ALWAYS 支持清空。
     */
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /** 删除标志（0正常 2已删除，BORY 逻辑删除值） */
    @TableLogic(value = "0", delval = "2")
    private String delFlag;

    /** 查询条件：组织ID（非持久化列，按 ACTIVE 任职过滤） */
    @TableField(exist = false)
    private Long orgId;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getCode()
    {
        return code;
    }

    public void setCode(String code)
    {
        this.code = code;
    }

    public String getNaturalNo()
    {
        return naturalNo;
    }

    public void setNaturalNo(String naturalNo)
    {
        this.naturalNo = naturalNo;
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

    public String getNameEn()
    {
        return nameEn;
    }

    public void setNameEn(String nameEn)
    {
        this.nameEn = nameEn;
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

    public Long getPhotoAttachmentId()
    {
        return photoAttachmentId;
    }

    public void setPhotoAttachmentId(Long photoAttachmentId)
    {
        this.photoAttachmentId = photoAttachmentId;
    }

    public Long getOwnerId()
    {
        return ownerId;
    }

    public void setOwnerId(Long ownerId)
    {
        this.ownerId = ownerId;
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

    public Long getOrgId()
    {
        return orgId;
    }

    public void setOrgId(Long orgId)
    {
        this.orgId = orgId;
    }
}
