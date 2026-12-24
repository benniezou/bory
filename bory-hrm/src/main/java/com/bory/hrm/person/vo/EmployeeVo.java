package com.bory.hrm.person.vo;

import java.time.LocalDate;
import java.util.Date;

import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.domain.EmployeeExtension;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 员工出参 VO（spec §5.3，Ruling S）。
 * <p>
 * 读路径（分页/详情/回写）一律返回本 VO，HTTP 响应绝不出现 Employee 实体：
 * 无任何账号字段、无 idNoHmac、无 idNoEncrypted 原文，证件号只回显服务端掩码后的
 * idNoMasked，银行账号只回显 bankAccountMasked。
 * 详情接口嵌套返回 extension（主档 + 扩展资料一次查询）；分页列表不加载扩展。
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

    /** 员工工号（全局唯一） */
    private String code;

    /** 自然编号（旧系统迁移对账键） */
    private String naturalNo;

    /** 姓名 */
    private String employeeName;

    /** 英文姓名 */
    private String nameEn;

    /** 人员类别：EMPLOYEE/LABOR/CONTRACT/MOM */
    private String personCategory;

    /** 性别 */
    private String gender;

    /** 生日 */
    private LocalDate birthday;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 员工照片附件ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long photoAttachmentId;

    /** 档案所有者用户ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 证件类型（来自扩展资料，兼容旧字段） */
    private String idType;

    /** 证件号掩码（来自扩展资料，绝不含原文） */
    private String idNoMasked;

    /** 国籍（来自扩展资料，兼容旧字段） */
    private String nationality;

    /** 员工状态 */
    private String employeeStatus;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private Date createTime;

    /** 扩展资料（详情加载；列表为 null） */
    private EmployeeExtensionVo extension;

    public static EmployeeVo from(Employee employee)
    {
        return from(employee, null);
    }

    public static EmployeeVo from(Employee employee, EmployeeExtension extension)
    {
        if (employee == null)
        {
            return null;
        }
        EmployeeVo vo = new EmployeeVo();
        vo.setId(employee.getId());
        vo.setCode(employee.getCode());
        vo.setNaturalNo(employee.getNaturalNo());
        vo.setEmployeeName(employee.getEmployeeName());
        vo.setNameEn(employee.getNameEn());
        vo.setPersonCategory(employee.getPersonCategory());
        vo.setGender(employee.getGender());
        vo.setBirthday(employee.getBirthday());
        vo.setMobile(employee.getMobile());
        vo.setEmail(employee.getEmail());
        vo.setPhotoAttachmentId(employee.getPhotoAttachmentId());
        vo.setOwnerId(employee.getOwnerId());
        vo.setEmployeeStatus(employee.getEmployeeStatus());
        vo.setRemark(employee.getRemark());
        vo.setCreateTime(employee.getGmtCreate());
        if (extension != null)
        {
            EmployeeExtensionVo extVo = EmployeeExtensionVo.from(extension);
            vo.setExtension(extVo);
            vo.setIdType(extVo.getIdType());
            vo.setIdNoMasked(extVo.getIdNoMasked());
            vo.setNationality(extVo.getNationality());
        }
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

    public EmployeeExtensionVo getExtension()
    {
        return extension;
    }

    public void setExtension(EmployeeExtensionVo extension)
    {
        this.extension = extension;
    }
}
