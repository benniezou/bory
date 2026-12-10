package com.bory.pm.domain.dto;

/**
 * 结项申请/执行请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmClosureSaveDTO
{
    /** 项目总结 */
    private String summary;
    /** 经验教训 */
    private String lessonsLearned;
    /** 遗留风险 */
    private String residualRisk;

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getLessonsLearned() { return lessonsLearned; }
    public void setLessonsLearned(String lessonsLearned) { this.lessonsLearned = lessonsLearned; }
    public String getResidualRisk() { return residualRisk; }
    public void setResidualRisk(String residualRisk) { this.residualRisk = residualRisk; }
}
