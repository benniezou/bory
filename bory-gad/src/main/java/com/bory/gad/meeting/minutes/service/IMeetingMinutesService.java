package com.bory.gad.meeting.minutes.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesQuery;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesUpsertRequest;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesActionRequest;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVO;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVersionVO;

import java.util.List;

/** GAD-04 批次5E 会议纪要服务（gad_meeting_minutes / gad_meeting_minutes_version）。 */
public interface IMeetingMinutesService {

    IPage<MeetingMinutesVO> page(MeetingMinutesQuery query);

    MeetingMinutesVO detail(Long companyId, Long id);

    /** 版本历史（按版本号倒序；versionNo 非空时仅返回该版本）。 */
    List<MeetingMinutesVersionVO> versions(Long companyId, Long id, Integer versionNo);

    String create(MeetingMinutesUpsertRequest request, String rawKey);

    void update(Long id, MeetingMinutesUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey);

    void publish(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey);

    void archive(Long companyId, Long id, MeetingMinutesActionRequest request, String rawKey);
}
