package com.bory.gad.base.contract.dto;

/**
 * 合同状态动作请求（审核 / 驳回 / 终止 / 关闭）。
 *
 * <p>审批类动作取 comment（缺省回退 reason），驳回/终止/关闭取 reason（缺省回退 comment），
 * 避免前端只传其中一个字段时被误判为空。
 */
public class ContractActionRequest {

    private String reason;

    private String comment;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
