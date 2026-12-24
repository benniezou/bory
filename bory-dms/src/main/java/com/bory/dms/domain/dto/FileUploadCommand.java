package com.bory.dms.domain.dto;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传命令。客户端不能指定存储路径、存储 Key、blob_id、file_hash、上传人、公司等字段。
 */
public class FileUploadCommand
{
    private MultipartFile file;

    private String uploadPurpose;

    private String businessType;

    private String attachmentType;

    private Long directoryId;

    public MultipartFile getFile()
    {
        return file;
    }

    public void setFile(MultipartFile file)
    {
        this.file = file;
    }

    public String getUploadPurpose()
    {
        return uploadPurpose;
    }

    public void setUploadPurpose(String uploadPurpose)
    {
        this.uploadPurpose = uploadPurpose;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public String getAttachmentType()
    {
        return attachmentType;
    }

    public void setAttachmentType(String attachmentType)
    {
        this.attachmentType = attachmentType;
    }

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
    }
}
