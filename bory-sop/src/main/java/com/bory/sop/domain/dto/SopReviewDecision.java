package com.bory.sop.domain.dto;


/**
 * 审核决定（§4.2 APPROVE/REJECT/RETURN；驳回/退回意见必填）。
 */
public class SopReviewDecision
{

    /** 审核结论：APPROVED/REJECTED/RETURNED（不是版本状态） */
    private String result;

    /** 审核意见（驳回/退回必填） */
    private String comment;

    public String getResult()
    {
        return result;
    }

    public void setResult(String result)
    {
        this.result = result;
    }

    public String getComment()
    {
        return comment;
    }

    public void setComment(String comment)
    {
        this.comment = comment;
    }
}
