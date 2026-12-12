package com.bory.purchase.domain.dto;

import jakarta.validation.constraints.Size;

/**
 * 采购单据审批动作入参（通过/驳回/撤销/关闭共用）
 * <p>
 * body 允许整体缺省（approve/withdraw 可不填意见）；驳回时 opinion 由服务端强制必填，
 * 因为「已驳回状态必须能回答为什么被驳回」是本字段存在的原因。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class PurchaseApprovalDTO
{
    /** 审批意见（驳回必填，上限 500 字与列宽一致） */
    @Size(max = 500, message = "审批意见不能超过 500 字")
    private String opinion;

    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }
}
