package com.bory.gad.meeting.minutes.vo;

/** 会议决议进度跟踪视图对象（gad_meeting_resolution_tracking）。 */
public class MeetingResolutionTrackingVO {

    private String id;

    private String resolutionId;

    private String progressPercent;

    private String progressNote;

    private String issueDescription;

    private String nextAction;

    private String operatorId;

    private String operatedAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getResolutionId() { return resolutionId; }
    public void setResolutionId(String resolutionId) { this.resolutionId = resolutionId; }
    public String getProgressPercent() { return progressPercent; }
    public void setProgressPercent(String progressPercent) { this.progressPercent = progressPercent; }
    public String getProgressNote() { return progressNote; }
    public void setProgressNote(String progressNote) { this.progressNote = progressNote; }
    public String getIssueDescription() { return issueDescription; }
    public void setIssueDescription(String issueDescription) { this.issueDescription = issueDescription; }
    public String getNextAction() { return nextAction; }
    public void setNextAction(String nextAction) { this.nextAction = nextAction; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatedAt() { return operatedAt; }
    public void setOperatedAt(String operatedAt) { this.operatedAt = operatedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
