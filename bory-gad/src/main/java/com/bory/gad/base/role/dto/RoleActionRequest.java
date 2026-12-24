package com.bory.gad.base.role.dto;

/** 角色状态动作请求（启用 / 停用）：原因可选。 */
public class RoleActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
