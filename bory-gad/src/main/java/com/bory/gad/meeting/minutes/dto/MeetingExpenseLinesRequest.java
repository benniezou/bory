package com.bory.gad.meeting.minutes.dto;

import java.util.List;

/** 会议费用明细整单替换请求（仅 DRAFT/REJECTED 且未归集/未冲销的费用可维护）。 */
public class MeetingExpenseLinesRequest {

    private Long companyId;

    /** 明细列表（整单替换；null 视为空列表） */
    private List<MeetingExpenseLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public List<MeetingExpenseLineRequest> getLines() { return lines; }
    public void setLines(List<MeetingExpenseLineRequest> lines) { this.lines = lines; }
}
