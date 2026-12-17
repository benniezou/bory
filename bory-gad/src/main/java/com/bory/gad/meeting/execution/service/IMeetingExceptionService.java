package com.bory.gad.meeting.execution.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.execution.dto.MeetingExceptionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExceptionQuery;
import com.bory.gad.meeting.execution.dto.MeetingExceptionUpsertRequest;
import com.bory.gad.meeting.execution.vo.MeetingExceptionVO;

/** GAD-04 批次5D 会议现场异常服务（gad_meeting_exception）。 */
public interface IMeetingExceptionService {

    IPage<MeetingExceptionVO> page(MeetingExceptionQuery query);

    MeetingExceptionVO detail(Long companyId, Long id);

    String create(MeetingExceptionUpsertRequest request, String rawKey);

    /** 编辑：仅 OPEN/PROCESSING 允许。 */
    void update(Long id, MeetingExceptionUpsertRequest request, String rawKey);

    /** 指派：OPEN/PROCESSING → PROCESSING，写 assigned_to。 */
    void assign(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey);

    /** 解决：PROCESSING → RESOLVED，必填处理结果并写 resolved_by/resolved_at。 */
    void resolve(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey);

    /** 复核关闭：RESOLVED → CLOSED，写 verified_by/verified_at，复核人不得为解决人。 */
    void verify(Long companyId, Long id, MeetingExceptionActionRequest request, String rawKey);
}
