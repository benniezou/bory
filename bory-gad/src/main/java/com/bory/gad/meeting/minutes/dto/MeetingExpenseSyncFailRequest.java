package com.bory.gad.meeting.minutes.dto;

/** 会议费用归集失败回写请求（写 result_message，联动费用 FAILED，可重试）。 */
public class MeetingExpenseSyncFailRequest {

    /** 失败原因/处理结果（必填） */
    private String resultMessage;

    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String resultMessage) { this.resultMessage = resultMessage; }
}
