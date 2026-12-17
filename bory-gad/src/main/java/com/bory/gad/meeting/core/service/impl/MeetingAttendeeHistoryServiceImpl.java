package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingAttendeeHistoryQuery;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeHistoryMapper;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.IMeetingAttendeeHistoryService;
import com.bory.gad.meeting.core.vo.MeetingAttendeeHistoryVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 参会人员变更历史查询（gad_meeting_attendee_history，只读）。
 *
 * <p>历史表无 company_id：按会议归属公司做隔离——指定 attendee_id 时先校验参会人员归属公司并推导所属会议，
 * 再校验会议归属公司；仅指定 meeting_id 时直接校验会议归属公司。
 */
@Service
public class MeetingAttendeeHistoryServiceImpl implements IMeetingAttendeeHistoryService {

    private final MeetingAttendeeHistoryMapper historyMapper;

    private final MeetingAttendeeMapper attendeeMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    public MeetingAttendeeHistoryServiceImpl(MeetingAttendeeHistoryMapper historyMapper,
                                             MeetingAttendeeMapper attendeeMapper,
                                             MeetingInfoMapper meetingInfoMapper) {
        this.historyMapper = historyMapper;
        this.attendeeMapper = attendeeMapper;
        this.meetingInfoMapper = meetingInfoMapper;
    }

    @Override
    public List<MeetingAttendeeHistoryVO> list(MeetingAttendeeHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingCoreSupport.requireCompany(query.getCompanyId());
        Long meetingId = MeetingCoreSupport.optionalId(query.getMeetingId(), "会议ID");
        Long attendeeId = MeetingCoreSupport.optionalId(query.getAttendeeId(), "参会人员ID");
        if (meetingId == null && attendeeId == null) {
            throw new ServiceException("查询参会人员变更历史时必须指定会议ID或参会人员ID");
        }
        String changeType = MeetingCoreSupport.normalizeOptional(query.getChangeType(),
                MeetingCoreConstants.HISTORY_CHANGE_TYPES, "变更类型", null);
        if (attendeeId != null) {
            MeetingAttendee attendee = attendeeMapper.selectById(attendeeId);
            if (attendee == null || !companyId.equals(attendee.getCompanyId())) {
                throw new ServiceException("参会人员不存在或无权访问");
            }
            if (meetingId != null && !meetingId.equals(attendee.getMeetingId())) {
                throw new ServiceException("参会人员不属于指定会议");
            }
            meetingId = attendee.getMeetingId();
        }
        MeetingInfo meeting = meetingInfoMapper.selectById(meetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        List<MeetingAttendeeHistory> rows = historyMapper.selectList(
                Wrappers.<MeetingAttendeeHistory>lambdaQuery()
                        .eq(MeetingAttendeeHistory::getMeetingId, meetingId)
                        .eq(attendeeId != null, MeetingAttendeeHistory::getAttendeeId, attendeeId)
                        .eq(changeType != null, MeetingAttendeeHistory::getChangeType, changeType)
                        .orderByAsc(MeetingAttendeeHistory::getOperatedAt)
                        .orderByAsc(MeetingAttendeeHistory::getId));
        if (rows == null) {
            return new ArrayList<>();
        }
        return rows.stream().map(this::toVO).collect(Collectors.toList());
    }

    private MeetingAttendeeHistoryVO toVO(MeetingAttendeeHistory history) {
        MeetingAttendeeHistoryVO vo = new MeetingAttendeeHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setMeetingId(ValueFormats.id(history.getMeetingId()));
        vo.setAttendeeId(ValueFormats.id(history.getAttendeeId()));
        vo.setChangeType(history.getChangeType());
        vo.setBeforeSnapshot(history.getBeforeSnapshot());
        vo.setAfterSnapshot(history.getAfterSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }
}
