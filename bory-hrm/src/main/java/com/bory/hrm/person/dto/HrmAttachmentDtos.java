package com.bory.hrm.person.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 员工附件元数据出入参 DTO（静态内嵌类，与 HrmPersonDtos 惯例一致）。
 * <p>
 * V1 仅登记元数据，上传走系统通用上传；upload_by/upload_time 由服务端 create 时盖章。
 * update <b>仅允许</b>改 file_name/security_level/remark——file_path/file_hash 等
 * 元数据不可改（防替换攻击面）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmAttachmentDtos
{
    private HrmAttachmentDtos()
    {
    }

    /** 附件元数据新增入参 */
    public static class AttachmentSaveDTO
    {
        /** 员工ID（须存在且本公司） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 用工关系ID（可空，逻辑引用） */
        private Long employmentId;

        /** 附件类型（列宽 VARCHAR(30)） */
        @NotBlank(message = "附件类型不能为空")
        @Size(max = 30, message = "附件类型长度不能超过30个字符")
        private String attachmentType;

        /** 文件名（列宽 VARCHAR(255)） */
        @NotBlank(message = "文件名不能为空")
        @Size(max = 255, message = "文件名长度不能超过255个字符")
        private String fileName;

        /** 文件存储路径（列宽 VARCHAR(1000)，创建后不可改） */
        @NotBlank(message = "文件路径不能为空")
        @Size(max = 1000, message = "文件路径长度不能超过1000个字符")
        private String filePath;

        /** 文件大小（字节） */
        @Min(value = 0, message = "文件大小不能为负")
        private Long fileSize;

        /** 文件扩展名（列宽 VARCHAR(20)） */
        @Size(max = 20, message = "文件扩展名长度不能超过20个字符")
        private String fileExtension;

        /** 文件哈希（列宽 VARCHAR(128)，创建后不可改） */
        @Size(max = 128, message = "文件哈希长度不能超过128个字符")
        private String fileHash;

        /** 密级：默认 PRIVATE */
        @Size(max = 20, message = "密级长度不能超过20个字符")
        private String securityLevel;

        /** 备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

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

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }
    }

    /** 附件元数据修改入参：仅 file_name/security_level/remark 可改（路径/哈希不可改） */
    public static class AttachmentUpdateDTO
    {
        /** 附件ID */
        @NotNull(message = "附件ID不能为空")
        private Long id;

        /** 文件名（null = 不修改） */
        @Size(max = 255, message = "文件名长度不能超过255个字符")
        private String fileName;

        /** 密级（null = 不修改） */
        @Size(max = 20, message = "密级长度不能超过20个字符")
        private String securityLevel;

        /** 备注（null = 不修改） */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getFileName()
        {
            return fileName;
        }

        public void setFileName(String fileName)
        {
            this.fileName = fileName;
        }

        public String getSecurityLevel()
        {
            return securityLevel;
        }

        public void setSecurityLevel(String securityLevel)
        {
            this.securityLevel = securityLevel;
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
}
