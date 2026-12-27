package com.bory.sop.domain.dto;


/**
 * 版本签收请求（§3.1.12；新版发布→旧版签收需重做）。
 */
public class SopAckRequest
{

    /** 签收版本ID */
    private Long versionId;

    /** 签收渠道 */
    private String channel;

    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }

    public String getChannel()
    {
        return channel;
    }

    public void setChannel(String channel)
    {
        this.channel = channel;
    }
}
