package com.bory.dms.support;

/**
 * 审计请求元信息（请求追踪号、来源 IP、客户端标识）。
 */
public class FileRequestMeta
{
    private final String requestId;

    private final String sourceIp;

    private final String userAgent;

    public FileRequestMeta(String requestId, String sourceIp, String userAgent)
    {
        this.requestId = requestId;
        this.sourceIp = sourceIp;
        this.userAgent = userAgent;
    }

    public static FileRequestMeta none()
    {
        return new FileRequestMeta(null, null, null);
    }

    public String getRequestId()
    {
        return requestId;
    }

    public String getSourceIp()
    {
        return sourceIp;
    }

    public String getUserAgent()
    {
        return userAgent;
    }
}
