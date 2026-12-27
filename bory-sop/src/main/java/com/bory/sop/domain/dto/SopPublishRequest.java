package com.bory.sop.domain.dto;


/**
 * 发布请求（§6.1 T1）。request_key 幂等：重复提交命中已发布返回而非唯一键异常。
 */
public class SopPublishRequest
{

    /** 幂等键（可空；重试/断网补传场景必带） */
    private String requestKey;

    /** NORMAL/EMERGENCY/ROLLBACK，缺省 NORMAL */
    private String releaseType;

    public String getRequestKey()
    {
        return requestKey;
    }

    public void setRequestKey(String requestKey)
    {
        this.requestKey = requestKey;
    }

    public String getReleaseType()
    {
        return releaseType;
    }

    public void setReleaseType(String releaseType)
    {
        this.releaseType = releaseType;
    }
}
