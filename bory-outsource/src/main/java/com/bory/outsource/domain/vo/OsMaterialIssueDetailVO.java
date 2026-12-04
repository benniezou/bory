package com.bory.outsource.domain.vo;

import java.util.List;

import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsMaterialIssueDetail;

/**
 * 委外发料单聚合详情：主档 + 发料明细。
 * <p>明细按行号升序；outsideTxnId 在确认发料后回填外协仓流水。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsMaterialIssueDetailVO
{
    /** 发料单主档 */
    private OsMaterialIssue issue;

    /** 发料明细行 */
    private List<OsMaterialIssueDetail> details;

    public OsMaterialIssue getIssue()
    {
        return issue;
    }

    public void setIssue(OsMaterialIssue issue)
    {
        this.issue = issue;
    }

    public List<OsMaterialIssueDetail> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsMaterialIssueDetail> details)
    {
        this.details = details;
    }
}
