package com.bory.sop.domain.dto;


/**
 * 打印回收/挂失请求。
 */
public class SopPrintRecoverRequest
{

    /** true=挂失 LOST，false=正常回收 RECOVERED */
    private Boolean markLost;

    /** 回收/挂失说明 */
    private String reason;

    public Boolean getMarkLost()
    {
        return markLost;
    }

    public void setMarkLost(Boolean markLost)
    {
        this.markLost = markLost;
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
