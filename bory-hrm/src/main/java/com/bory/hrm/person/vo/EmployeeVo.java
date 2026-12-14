package com.bory.hrm.person.vo;

import java.time.LocalDate;
import java.util.Date;

import com.bory.hrm.person.domain.HrEmployee;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 员工出参 VO（spec §5.3，Ruling S）。
 * <p>
 * 读路径（分页/详情/回写）一律返回本 VO，HTTP 响应绝不出现 HrEmployee 实体：
 * 无任何账号字段、无 idNoHmac、无 idNoEncrypted 原文，证件号只回显服务端掩码后的
 * idNoMasked（掩码由 EmployeeServiceImpl.mask 生成后注入，Ruling Q）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public class EmployeeVo
{
    /** 员工ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 人员编号 */
    private String employeeNo;

    /** 姓名 */
    private String employeeName;

    /** 人员类别：EMPLOYEE/LABOR */
    private String personCategory;

    /** 性别 */
    private String gender;

    /** 生日 */
    private LocalDate birthday;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 证件类型 */
    private String idType;

    /** 证件号掩码（如 3301**********12），由服务端生成，绝不含原文 */
    private String idNoMasked;

    /** 国籍 */
    private String nationality;

    /** 员工状态 */
    private String employeeStatus;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private Date createTime;

    /**
     * 实体转 VO（不含证件掩码：掩码规则由 EmployeeServiceImpl.mask 持有，
     * 服务层组装时通过 {@link #setIdNoMasked(String)} 注入——Ruling Q/S）。
     */
    public static EmployeeVo from(HrEmployee employee)
    {
        if (employee == null)
        {
            return null;
        }
        EmployeeVo vo = new EmployeeVo();
        vo.setId(employee.getId());
        vo.setEmployeeNo(employee.getEmployeeNo());
        vo.setEmployeeName(employee.getEmployeeName());
        vo.setPersonCategory(employee.getPersonCategory());
        vo.setGender(employee.getGender());
        vo.setBirthday(employee.getBirthday());
        vo.setMobile(employee.getMobile());
        vo.setEmail(employee.getEmail());
        vo.setIdType(employee.getIdType());
        vo.setNationality(employee.getNationality());
        vo.setEmployeeStatus(employee.getEmployeeStatus());
        vo.setRemark(employee.getRemark());
        vo.setCreateTime(employee.getGmtCreate());
        return vo;
    }

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getEmployeeNo()
    {
        return employeeNo;
    }

    public void setEmployeeNo(String employeeNo)
    {
        this.employeeNo = employeeNo;
    }

    public String getEmployeeName()
    {
        return employeeName;
    }

    public void setEmployeeName(String employeeName)
    {
        this.employeeName = employeeName;
    }

    public String getPersonCategory()
    {
        return personCategory;
    }

    public void setPersonCategory(String personCategory)
    {
        this.personCategory = personCategory;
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

    public String getIdNoMasked()
    {
        return idNoMasked;
    }

    public void setIdNoMasked(String idNoMasked)
    {
        this.idNoMasked = idNoMasked;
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

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }
}
