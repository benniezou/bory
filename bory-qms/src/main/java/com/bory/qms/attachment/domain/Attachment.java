package com.bory.qms.attachment.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * QMS附件与文件中心关联，对应数据库表 qm_attachment
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_attachment")
public class Attachment implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属业务类型：INSPECTION_ORDER/NCR/CAPA/HOLD等 */
    private String ownerType;

    /** 所属业务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 文件中心文件ID，逻辑关联文件中心 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;

    /** 文件名称快照 */
    private String fileNameSnapshot;

    /** 文件扩展名 */
    private String fileExtension;

    /** 文件大小（字节） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileSize;

    /** 附件分类：PHOTO/REPORT/VIDEO/OTHER */
    private String attachmentCategory;

    /** 上传人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadedBy;

    /** 上传时间 */
    private Date uploadedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getOwnerType()
    {
        return ownerType;
    }

    public void setOwnerType(String ownerType)
    {
        this.ownerType = ownerType;
    }

    public Long getOwnerId()
    {
        return ownerId;
    }

    public void setOwnerId(Long ownerId)
    {
        this.ownerId = ownerId;
    }

    public Long getFileId()
    {
        return fileId;
    }

    public void setFileId(Long fileId)
    {
        this.fileId = fileId;
    }

    public String getFileNameSnapshot()
    {
        return fileNameSnapshot;
    }

    public void setFileNameSnapshot(String fileNameSnapshot)
    {
        this.fileNameSnapshot = fileNameSnapshot;
    }

    public String getFileExtension()
    {
        return fileExtension;
    }

    public void setFileExtension(String fileExtension)
    {
        this.fileExtension = fileExtension;
    }

    public Long getFileSize()
    {
        return fileSize;
    }

    public void setFileSize(Long fileSize)
    {
        this.fileSize = fileSize;
    }

    public String getAttachmentCategory()
    {
        return attachmentCategory;
    }

    public void setAttachmentCategory(String attachmentCategory)
    {
        this.attachmentCategory = attachmentCategory;
    }

    public Long getUploadedBy()
    {
        return uploadedBy;
    }

    public void setUploadedBy(Long uploadedBy)
    {
        this.uploadedBy = uploadedBy;
    }

    public Date getUploadedAt()
    {
        return uploadedAt;
    }

    public void setUploadedAt(Date uploadedAt)
    {
        this.uploadedAt = uploadedAt;
    }
}
