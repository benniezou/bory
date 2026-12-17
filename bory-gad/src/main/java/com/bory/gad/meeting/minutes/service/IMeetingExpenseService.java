package com.bory.gad.meeting.minutes.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLinesRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseUpsertRequest;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseVO;

/** GAD-04 批次5E 会议费用登记服务（gad_meeting_expense / gad_meeting_expense_line）。 */
public interface IMeetingExpenseService {

    IPage<MeetingExpenseVO> page(MeetingExpenseQuery query);

    MeetingExpenseVO detail(Long companyId, Long id);

    String create(MeetingExpenseUpsertRequest request, String rawKey);

    void update(Long id, MeetingExpenseUpsertRequest request, String rawKey);

    void replaceLines(Long id, MeetingExpenseLinesRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey);

    void reject(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, MeetingExpenseActionRequest request, String rawKey);
}
