package com.bory.sop.domain.vo;


/**
 * 发布结果（幂等重复提交时 alreadyReleased=true 并回显既有发布）。
 */
public class SopPublishResultVO
{

    /** 发布记录ID */
    private Long releaseId;

    /** 发布编号 */
    private String releaseCode;

    /** 发布后版本状态：EFFECTIVE/SCHEDULED */
    private String versionStatus;

    /** 是否命中幂等（已发布，未产生新副作用） */
    private boolean alreadyReleased;

    /** 提示 */
    private String message;

    public Long getReleaseId()
    {
        return releaseId;
    }

    public void setReleaseId(Long releaseId)
    {
        this.releaseId = releaseId;
    }

    public String getReleaseCode()
    {
        return releaseCode;
    }

    public void setReleaseCode(String releaseCode)
    {
        this.releaseCode = releaseCode;
    }

    public String getVersionStatus()
    {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus)
    {
        this.versionStatus = versionStatus;
    }

    public boolean isAlreadyReleased()
    {
        return alreadyReleased;
    }

    public void setAlreadyReleased(boolean alreadyReleased)
    {
        this.alreadyReleased = alreadyReleased;
    }

    public String getMessage()
    {
        return message;
    }

    public void setMessage(String message)
    {
        this.message = message;
    }
}
