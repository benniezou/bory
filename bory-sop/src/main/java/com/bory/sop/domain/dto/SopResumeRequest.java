package com.bory.sop.domain.dto;


/**
 * 恢复请求（§4.2 RESUME，G07 采用值：误判/外部原因可恢复但必须新审核轮次确认）。
 */
public class SopResumeRequest
{

    /** 确认已启动新审核轮次（不确认则拒绝恢复） */
    private boolean newReviewRoundConfirmed;

    /** 恢复备注 */
    private String remark;

    public boolean isNewReviewRoundConfirmed()
    {
        return newReviewRoundConfirmed;
    }

    public void setNewReviewRoundConfirmed(boolean newReviewRoundConfirmed)
    {
        this.newReviewRoundConfirmed = newReviewRoundConfirmed;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
