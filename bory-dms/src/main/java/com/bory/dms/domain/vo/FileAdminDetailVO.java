package com.bory.dms.domain.vo;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 管理后台文件详情。
 */
public class FileAdminDetailVO extends FileAdminVO
{
    private String fileHash;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long blobId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    private Integer imageWidth;

    private Integer imageHeight;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    private List<FileRelationRecordVO> relations = new ArrayList<>();

    private List<FileOperationLogVO> logs = new ArrayList<>();

    public String getFileHash()
    {
        return fileHash;
    }

    public void setFileHash(String fileHash)
    {
        this.fileHash = fileHash;
    }

    public Long getBlobId()
    {
        return blobId;
    }

    public void setBlobId(Long blobId)
    {
        this.blobId = blobId;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Integer getImageWidth()
    {
        return imageWidth;
    }

    public void setImageWidth(Integer imageWidth)
    {
        this.imageWidth = imageWidth;
    }

    public Integer getImageHeight()
    {
        return imageHeight;
    }

    public void setImageHeight(Integer imageHeight)
    {
        this.imageHeight = imageHeight;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }

    public Date getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime)
    {
        this.updateTime = updateTime;
    }

    public List<FileRelationRecordVO> getRelations()
    {
        return relations;
    }

    public void setRelations(List<FileRelationRecordVO> relations)
    {
        this.relations = relations;
    }

    public List<FileOperationLogVO> getLogs()
    {
        return logs;
    }

    public void setLogs(List<FileOperationLogVO> logs)
    {
        this.logs = logs;
    }
}
