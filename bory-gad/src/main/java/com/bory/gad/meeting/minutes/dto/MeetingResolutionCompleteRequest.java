package com.bory.gad.meeting.minutes.dto;

/** 会议决议完成确认请求：写 completion_note、progress=100、completed_at、confirmed_by/confirmed_at，并追加跟踪记录。 */
public class MeetingResolutionCompleteRequest {

    /** 完成说明（必填） */
    private String completionNote;

    public String getCompletionNote() { return completionNote; }
    public void setCompletionNote(String completionNote) { this.completionNote = completionNote; }
}
