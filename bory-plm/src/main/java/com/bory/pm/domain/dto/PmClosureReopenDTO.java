package com.bory.pm.domain.dto;

/**
 * 项目重开请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmClosureReopenDTO
{
    /** 重开原因，必填 */
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
