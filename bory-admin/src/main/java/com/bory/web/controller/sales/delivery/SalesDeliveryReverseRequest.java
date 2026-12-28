package com.bory.web.controller.sales.delivery;

/**
 * 销售发货红冲请求体：携带红冲原因与客户端所见的单据版本（gmtModified）。
 *
 * @author bory
 */
public class SalesDeliveryReverseRequest
{
    /** 发货单 ID（与路径参数一致，兼容前端 payload 透传） */
    private String id;

    /** 乐观锁版本：列表/详情上的 gmtModified，可为空以兼容旧客户端 */
    private String version;

    /** 红冲原因 */
    private String reason;

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getVersion()
    {
        return version;
    }

    public void setVersion(String version)
    {
        this.version = version;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
