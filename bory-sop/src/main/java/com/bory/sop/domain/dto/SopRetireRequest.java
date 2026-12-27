package com.bory.sop.domain.dto;


/**
 * 废止请求（RETIRE 不可回、不物理删）。
 */
public class SopRetireRequest
{

    /** 废止原因（必填留痕） */
    private String reason;

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
