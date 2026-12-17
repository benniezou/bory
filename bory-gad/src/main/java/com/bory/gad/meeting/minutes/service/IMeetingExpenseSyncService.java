package com.bory.gad.meeting.minutes.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncFailRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncLogQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncReverseRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncSuccessRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncTriggerRequest;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncCheckVO;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncLogVO;

/**
 * GAD-04 批次5E 会议费用归集交接服务（gad_meeting_expense_sync_log，05.7 #8）。
 *
 * <p>GAD-10 尚未落地，本服务只实现幂等交接协议（发起/重试/成功回写/失败回写/冲销/对账），
 * 不调用 GAD-10 接口、不直接写 GAD-10 数据。
 */
public interface IMeetingExpenseSyncService {

    IPage<MeetingExpenseSyncLogVO> page(MeetingExpenseSyncLogQuery query);

    MeetingExpenseSyncLogVO detail(Long companyId, Long id);

    /** 对账：核对费用 gad10_collect_status/gad10_expense_id 与交接记录 sync_status/target_record_id 一致性。 */
    MeetingExpenseSyncCheckVO check(Long companyId, Long expenseId);

    /** 发起费用归集：返回交接记录ID（既有 PENDING/FAILED 记录则复用并 attempt+1）。 */
    String trigger(MeetingExpenseSyncTriggerRequest request, String rawKey);

    void retry(Long companyId, Long id, String rawKey);

    void markSuccess(Long companyId, Long id, MeetingExpenseSyncSuccessRequest request, String rawKey);

    void markFailed(Long companyId, Long id, MeetingExpenseSyncFailRequest request, String rawKey);

    void reverse(Long companyId, Long id, MeetingExpenseSyncReverseRequest request, String rawKey);
}
