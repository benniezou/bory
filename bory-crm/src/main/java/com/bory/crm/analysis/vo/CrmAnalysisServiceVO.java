package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 服务分析：工单状态/类型/问题分类分布与满意度统计。
 */
public class CrmAnalysisServiceVO
{
    private Long ticketCount = 0L;
    private Long openTicketCount = 0L;
    private Long closedCount = 0L;
    private Long qualityIssueCount = 0L;
    private Long feedbackCount = 0L;
    private BigDecimal avgSatisfactionScore = BigDecimal.ZERO;
    private List<CrmAnalysisDistributionVO> statusDistribution = new ArrayList<>();
    private List<CrmAnalysisDistributionVO> ticketTypeDistribution = new ArrayList<>();
    private List<CrmAnalysisDistributionVO> problemCategoryDistribution = new ArrayList<>();
    private List<CrmAnalysisDistributionVO> satisfactionDistribution = new ArrayList<>();

    public Long getTicketCount() { return ticketCount; }
    public void setTicketCount(Long ticketCount) { this.ticketCount = ticketCount; }
    public Long getOpenTicketCount() { return openTicketCount; }
    public void setOpenTicketCount(Long openTicketCount) { this.openTicketCount = openTicketCount; }
    public Long getClosedCount() { return closedCount; }
    public void setClosedCount(Long closedCount) { this.closedCount = closedCount; }
    public Long getQualityIssueCount() { return qualityIssueCount; }
    public void setQualityIssueCount(Long qualityIssueCount) { this.qualityIssueCount = qualityIssueCount; }
    public Long getFeedbackCount() { return feedbackCount; }
    public void setFeedbackCount(Long feedbackCount) { this.feedbackCount = feedbackCount; }
    public BigDecimal getAvgSatisfactionScore() { return avgSatisfactionScore; }
    public void setAvgSatisfactionScore(BigDecimal avgSatisfactionScore) { this.avgSatisfactionScore = avgSatisfactionScore; }
    public List<CrmAnalysisDistributionVO> getStatusDistribution() { return statusDistribution; }
    public void setStatusDistribution(List<CrmAnalysisDistributionVO> statusDistribution) { this.statusDistribution = statusDistribution; }
    public List<CrmAnalysisDistributionVO> getTicketTypeDistribution() { return ticketTypeDistribution; }
    public void setTicketTypeDistribution(List<CrmAnalysisDistributionVO> ticketTypeDistribution) { this.ticketTypeDistribution = ticketTypeDistribution; }
    public List<CrmAnalysisDistributionVO> getProblemCategoryDistribution() { return problemCategoryDistribution; }
    public void setProblemCategoryDistribution(List<CrmAnalysisDistributionVO> problemCategoryDistribution) { this.problemCategoryDistribution = problemCategoryDistribution; }
    public List<CrmAnalysisDistributionVO> getSatisfactionDistribution() { return satisfactionDistribution; }
    public void setSatisfactionDistribution(List<CrmAnalysisDistributionVO> satisfactionDistribution) { this.satisfactionDistribution = satisfactionDistribution; }
}
