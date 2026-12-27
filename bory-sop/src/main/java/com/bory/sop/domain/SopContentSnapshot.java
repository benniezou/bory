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
 * SOP内容寻址快照 sop_content_snapshot（规格 §3.1.10）：content_hash 唯一，审核/发布/版本共用同一行。
 */
@TableName("sop_content_snapshot")
public class SopContentSnapshot extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** sha256(canonical)：步骤按step_no、媒体按sort_no、字段字典序，uk */
    private String contentHash;

    /** 四段式快照JSON串（LONGTEXT；雪花ID存字符串） */
    private String content;

    /** 快照结构版本 */
    private String snapshotSchemaVersion;

    /** 体积（量级监控） */
    private Integer byteSize;

    /** 生成来源：SUBMIT/REVIEW/PUBLISH */
    private String generatedBy;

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

    public String getContentHash()
    {
        return contentHash;
    }

    public void setContentHash(String contentHash)
    {
        this.contentHash = contentHash;
    }
    public String getContent()
    {
        return content;
    }

    public void setContent(String content)
    {
        this.content = content;
    }
    public String getSnapshotSchemaVersion()
    {
        return snapshotSchemaVersion;
    }

    public void setSnapshotSchemaVersion(String snapshotSchemaVersion)
    {
        this.snapshotSchemaVersion = snapshotSchemaVersion;
    }
    public Integer getByteSize()
    {
        return byteSize;
    }

    public void setByteSize(Integer byteSize)
    {
        this.byteSize = byteSize;
    }
    public String getGeneratedBy()
    {
        return generatedBy;
    }

    public void setGeneratedBy(String generatedBy)
    {
        this.generatedBy = generatedBy;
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
