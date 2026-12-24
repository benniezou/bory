package com.bory.gad.meeting.minutes.dto;

import java.math.BigDecimal;

/** 会议决议进度跟踪请求（同事务追加跟踪记录并同步主档进度/状态）。 */
public class MeetingResolutionTrackRequest {

    /** 本次进度百分比（0–100，最多 2 位小数；100% 请使用完成确认操作） */
    private BigDecimal progressPercent;

    /** 进度说明（必填） */
    private String progressNote;

    /** 遇到的问题（可空） */
    private String issueDescription;

    /** 下一步行动（可空） */
    private String nextAction;

    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public String getProgressNote() { return progressNote; }
    public void setProgressNote(String progressNote) { this.progressNote = progressNote; }
    public String getIssueDescription() { return issueDescription; }
    public void setIssueDescription(String issueDescription) { this.issueDescription = issueDescription; }
    public String getNextAction() { return nextAction; }
    public void setNextAction(String nextAction) { this.nextAction = nextAction; }
}
