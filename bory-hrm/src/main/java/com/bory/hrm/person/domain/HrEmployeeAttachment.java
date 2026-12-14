package com.bory.hrm.person.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 员工附件元数据，对应 hr_employee_attachment（20261214_q310_hrm_org_person.sql 冻结 DDL，14 列）。
 * <p>
 * 该表<b>无审计列（create_by/update_by）且无 del_flag</b>，不继承 BaseEntity，为独立 POJO；
 * 内含 remark 列。上传走系统通用上传，V1 仅登记元数据、不深集成文件中心。
 * upload_by/upload_time 由服务端在 create 时盖章（不信前端）；update 仅允许改
 * file_name/security_level/remark，路径/哈希等元数据不可改（防替换攻击面）；
 * remove 物理删除（DDL 无逻辑删除列）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_attachment")
public class HrEmployeeAttachment implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 员工ID（逻辑引用 hr_employee） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 用工关系ID（可空，逻辑引用 hr_employment） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employmentId;

    /** 附件类型（VARCHAR(30)，如 CONTRACT/ID_CARD/CERTIFICATE） */
    private String attachmentType;

    /** 文件名（VARCHAR(255)，update 可改） */
    private String fileName;

    /** 文件存储路径（VARCHAR(1000)，创建后不可改——防替换攻击面） */
    private String filePath;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件扩展名（VARCHAR(20)） */
    private String fileExtension;

    /** 文件哈希（VARCHAR(128)，创建后不可改——防替换攻击面） */
    private String fileHash;

    /** 密级：默认 PRIVATE（VARCHAR(20)） */
    private String securityLevel;

    /** 上传人（服务端 create 时落登录用户ID，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadBy;

    /** 上传时间（服务端 create 时落当前时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date uploadTime;

    /** 备注（VARCHAR(500)，update 可改） */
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

    public String getAttachmentType()
    {
        return attachmentType;
    }

    public void setAttachmentType(String attachmentType)
    {
        this.attachmentType = attachmentType;
    }

    public String getFileName()
    {
        return fileName;
    }

    public void setFileName(String fileName)
    {
        this.fileName = fileName;
    }

    public String getFilePath()
    {
        return filePath;
    }

    public void setFilePath(String filePath)
    {
        this.filePath = filePath;
    }

    public Long getFileSize()
    {
        return fileSize;
    }

    public void setFileSize(Long fileSize)
    {
        this.fileSize = fileSize;
    }

    public String getFileExtension()
    {
        return fileExtension;
    }

    public void setFileExtension(String fileExtension)
    {
        this.fileExtension = fileExtension;
    }

    public String getFileHash()
    {
        return fileHash;
    }

    public void setFileHash(String fileHash)
    {
        this.fileHash = fileHash;
    }

    public String getSecurityLevel()
    {
        return securityLevel;
    }

    public void setSecurityLevel(String securityLevel)
    {
        this.securityLevel = securityLevel;
    }

    public Long getUploadBy()
    {
        return uploadBy;
    }

    public void setUploadBy(Long uploadBy)
    {
        this.uploadBy = uploadBy;
    }

    public Date getUploadTime()
    {
        return uploadTime;
    }

    public void setUploadTime(Date uploadTime)
    {
        this.uploadTime = uploadTime;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
