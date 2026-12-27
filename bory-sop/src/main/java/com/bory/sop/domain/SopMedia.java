package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP版本正式资料 sop_media（规格 §3.1.5）：文件本体一律走 DMS file_id。
 */
@TableName("sop_media")
public class SopMedia extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 版本ID（FK→sop_version） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long versionId;

    /** DMS 唯一文件本体（跨域不建FK） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;

    /** DMS 文件版本断言（发布时点） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileVersionId;

    /** 发布时点文件哈希断言（CHAR(64)） */
    private String fileHash;

    /** 媒体类型：IMAGE/VIDEO/PDF（字典 sop_media_kind） */
    private String mediaKind;

    /** 用途角色：COVER/STEP/VIDEO/REFERENCE（字典 sop_media_role） */
    private String mediaRole;

    /** 显示顺序，uk(version_id,sort_no) */
    private Integer sortNo;

    /** 显示名 */
    private String title;

    /** 关联步骤ID（一步可多图/文件） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedStepId;

    /** 上传人（角色=工程师） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadedBy;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }
    public Long getFileId()
    {
        return fileId;
    }

    public void setFileId(Long fileId)
    {
        this.fileId = fileId;
    }
    public Long getFileVersionId()
    {
        return fileVersionId;
    }

    public void setFileVersionId(Long fileVersionId)
    {
        this.fileVersionId = fileVersionId;
    }
    public String getFileHash()
    {
        return fileHash;
    }

    public void setFileHash(String fileHash)
    {
        this.fileHash = fileHash;
    }
    public String getMediaKind()
    {
        return mediaKind;
    }

    public void setMediaKind(String mediaKind)
    {
        this.mediaKind = mediaKind;
    }
    public String getMediaRole()
    {
        return mediaRole;
    }

    public void setMediaRole(String mediaRole)
    {
        this.mediaRole = mediaRole;
    }
    public Integer getSortNo()
    {
        return sortNo;
    }

    public void setSortNo(Integer sortNo)
    {
        this.sortNo = sortNo;
    }
    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }
    public Long getRelatedStepId()
    {
        return relatedStepId;
    }

    public void setRelatedStepId(Long relatedStepId)
    {
        this.relatedStepId = relatedStepId;
    }
    public Long getUploadedBy()
    {
        return uploadedBy;
    }

    public void setUploadedBy(Long uploadedBy)
    {
        this.uploadedBy = uploadedBy;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
