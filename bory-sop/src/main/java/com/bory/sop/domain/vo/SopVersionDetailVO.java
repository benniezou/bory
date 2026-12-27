package com.bory.sop.domain.vo;

import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopReview;
import java.util.List;

/**
 * 版本详情（内容 + 审核进度；REVIEWING 时回显当前阶段）。
 */
public class SopVersionDetailVO
{

    /** 版本行 */
    private SopVersion version;

    /** 步骤（按 step_no） */
    private List<SopStep> steps;

    /** 资料（按 sort_no） */
    private List<SopMedia> media;

    /** 审核记录（本轮次） */
    private List<SopReview> reviews;

    /** 当前待审阶段 stage_code */
    private String currentStage;

    /** 当前轮次 */
    private Integer reviewRound;

    /** 提交时冻结的策略快照 */
    private String policySnapshot;

    public SopVersion getVersion()
    {
        return version;
    }

    public void setVersion(SopVersion version)
    {
        this.version = version;
    }

    public List<SopStep> getSteps()
    {
        return steps;
    }

    public void setSteps(List<SopStep> steps)
    {
        this.steps = steps;
    }

    public List<SopMedia> getMedia()
    {
        return media;
    }

    public void setMedia(List<SopMedia> media)
    {
        this.media = media;
    }

    public List<SopReview> getReviews()
    {
        return reviews;
    }

    public void setReviews(List<SopReview> reviews)
    {
        this.reviews = reviews;
    }

    public String getCurrentStage()
    {
        return currentStage;
    }

    public void setCurrentStage(String currentStage)
    {
        this.currentStage = currentStage;
    }

    public Integer getReviewRound()
    {
        return reviewRound;
    }

    public void setReviewRound(Integer reviewRound)
    {
        this.reviewRound = reviewRound;
    }

    public String getPolicySnapshot()
    {
        return policySnapshot;
    }

    public void setPolicySnapshot(String policySnapshot)
    {
        this.policySnapshot = policySnapshot;
    }
}
