package com.bory.eam.maintenance.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** EAM 保养工单完工提交请求。 */
public class EamTaskCompleteRequest {

    private String workSummary;
    private String findings;
    private Integer followUpRequired;
    private String resultStatus;
    private BigDecimal actualRunHours;
    private BigDecimal actualProductionQty;
    private Integer downtimeMinutes;
    private Map<String, Object> executorSummary;
    private List<Long> fileIds;
    private String fileRole;
    private String level;
    private String followUpTitle;
    private String followUpDescription;
    private String responsibleUserName;
    private String reviewerUserId;
    private String reviewerUserName;
    private String remark;

    public String getWorkSummary() { return workSummary; }
    public void setWorkSummary(String workSummary) { this.workSummary = workSummary; }
    public String getFindings() { return findings; }
    public void setFindings(String findings) { this.findings = findings; }
    public Integer getFollowUpRequired() { return followUpRequired; }
    public void setFollowUpRequired(Integer followUpRequired) { this.followUpRequired = followUpRequired; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public BigDecimal getActualRunHours() { return actualRunHours; }
    public void setActualRunHours(BigDecimal actualRunHours) { this.actualRunHours = actualRunHours; }
    public BigDecimal getActualProductionQty() { return actualProductionQty; }
    public void setActualProductionQty(BigDecimal actualProductionQty) { this.actualProductionQty = actualProductionQty; }
    public Integer getDowntimeMinutes() { return downtimeMinutes; }
    public void setDowntimeMinutes(Integer downtimeMinutes) { this.downtimeMinutes = downtimeMinutes; }
    public Map<String, Object> getExecutorSummary() { return executorSummary; }
    public void setExecutorSummary(Map<String, Object> executorSummary) { this.executorSummary = executorSummary; }
    public List<Long> getFileIds() { return fileIds; }
    public void setFileIds(List<Long> fileIds) { this.fileIds = fileIds; }
    public String getFileRole() { return fileRole; }
    public void setFileRole(String fileRole) { this.fileRole = fileRole; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getFollowUpTitle() { return followUpTitle; }
    public void setFollowUpTitle(String followUpTitle) { this.followUpTitle = followUpTitle; }
    public String getFollowUpDescription() { return followUpDescription; }
    public void setFollowUpDescription(String followUpDescription) { this.followUpDescription = followUpDescription; }
    public String getResponsibleUserName() { return responsibleUserName; }
    public void setResponsibleUserName(String responsibleUserName) { this.responsibleUserName = responsibleUserName; }
    public String getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(String reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public String getReviewerUserName() { return reviewerUserName; }
    public void setReviewerUserName(String reviewerUserName) { this.reviewerUserName = reviewerUserName; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
