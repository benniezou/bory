package com.bory.sop.domain.dto;


/**
 * 暂停请求（§4.2 SUSPEND；原因必填，G07 双情形判定输入）。
 */
public class SopSuspendRequest
{

    /** 暂停原因；以「内容错误」开头视为内容缺陷类暂停（禁止恢复，须新版本） */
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
