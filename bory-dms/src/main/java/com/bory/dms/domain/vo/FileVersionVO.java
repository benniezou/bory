package com.bory.dms.domain.vo;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 文件版本行输出：当前版由 versionNo 最大值判定，不额外落库布尔标记。
 */
public class FileVersionVO
{
    private Integer versionNo;

    private String changeRemark;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date uploadedAt;

    private boolean current;

    public Integer getVersionNo()
    {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo)
    {
        this.versionNo = versionNo;
    }

    public String getChangeRemark()
    {
        return changeRemark;
    }

    public void setChangeRemark(String changeRemark)
    {
        this.changeRemark = changeRemark;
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

    public boolean isCurrent()
    {
        return current;
    }

    public void setCurrent(boolean current)
    {
        this.current = current;
    }
}
