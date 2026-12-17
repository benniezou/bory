package com.bory.gad.meeting.core.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeHistoryMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 参会人员变更历史追加器：在参会人员新增/移除/角色变更/状态变更的同一事务内追加一条变更历史。
 *
 * <p>快照约定：
 * <ul>
 *   <li>ADD：before_snapshot 为空，after_snapshot 为新增后的完整快照；</li>
 *   <li>ROLE_CHANGE / STATUS_CHANGE：before_snapshot 为变更前完整快照，after_snapshot 为变更后完整快照；</li>
 *   <li>REMOVE：before_snapshot 与 after_snapshot 均为被移除记录的最终完整快照（after_snapshot 列 NOT NULL）。</li>
 * </ul>
 */
@Component
public class MeetingAttendeeHistoryRecorder {

    private final MeetingAttendeeHistoryMapper historyMapper;

    public MeetingAttendeeHistoryRecorder(MeetingAttendeeHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    /**
     * 追加一条参会人员变更历史（调用方事务内）。
     *
     * @param before 变更前状态（ADD 时传 null）
     * @param after  变更后状态（不可为 null）
     */
    public MeetingAttendeeHistory append(Long meetingId, Long attendeeId, String changeType,
                                         MeetingAttendee before, MeetingAttendee after,
                                         String changeReason, OperatorContext operator,
                                         LocalDateTime operatedAt) {
        if (meetingId == null || meetingId <= 0L) {
            throw new ServiceException("参会人员变更历史缺少会议ID");
        }
        if (attendeeId == null || attendeeId <= 0L) {
            throw new ServiceException("参会人员变更历史缺少参会人员ID");
        }
        if (changeType == null || !MeetingCoreConstants.HISTORY_CHANGE_TYPES.contains(changeType)) {
            throw new ServiceException("参会人员变更类型不正确：" + changeType);
        }
        if (operator == null || operator.getOperatorId() == null || operator.getOperatorId() <= 0L) {
            throw new ServiceException("无法获取当前操作人，拒绝写入");
        }
        String afterSnapshot = MeetingCoreSupport.toJson(snapshotOf(after));
        if (afterSnapshot == null || afterSnapshot.isBlank()) {
            throw new ServiceException("参会人员变更后快照不能为空");
        }
        String beforeSnapshot = before == null ? null : MeetingCoreSupport.toJson(snapshotOf(before));
        LocalDateTime now = operatedAt == null ? LocalDateTime.now() : operatedAt;
        MeetingAttendeeHistory history = new MeetingAttendeeHistory();
        history.setMeetingId(meetingId);
        history.setAttendeeId(attendeeId);
        history.setChangeType(changeType);
        history.setBeforeSnapshot(beforeSnapshot);
        history.setAfterSnapshot(afterSnapshot);
        history.setChangeReason(MeetingCoreSupport.truncate(MeetingCoreSupport.trimToNull(changeReason),
                MeetingCoreConstants.CHANGE_REASON_MAX_LEN));
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        return history;
    }

    /** 参会人员快照（ID/时间统一字符串，保证 JSON 序列化稳定）。 */
    public static Map<String, Object> snapshotOf(MeetingAttendee attendee) {
        if (attendee == null) {
            throw new ServiceException("参会人员快照不能为空");
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", MeetingCoreSupport.str(attendee.getId()));
        snapshot.put("companyId", MeetingCoreSupport.str(attendee.getCompanyId()));
        snapshot.put("meetingId", MeetingCoreSupport.str(attendee.getMeetingId()));
        snapshot.put("attendeeType", attendee.getAttendeeType());
        snapshot.put("employeeId", MeetingCoreSupport.str(attendee.getEmployeeId()));
        snapshot.put("visitorId", MeetingCoreSupport.str(attendee.getVisitorId()));
        snapshot.put("attendeeName", attendee.getAttendeeName());
        snapshot.put("deptId", MeetingCoreSupport.str(attendee.getDeptId()));
        snapshot.put("mobile", attendee.getMobile());
        snapshot.put("email", attendee.getEmail());
        snapshot.put("attendeeRole", attendee.getAttendeeRole());
        snapshot.put("isRequired", attendee.getIsRequired());
        snapshot.put("invitationStatus", attendee.getInvitationStatus());
        snapshot.put("attendanceStatus", attendee.getAttendanceStatus());
        snapshot.put("checkInAt", MeetingCoreSupport.fp(attendee.getCheckInAt()));
        snapshot.put("checkOutAt", MeetingCoreSupport.fp(attendee.getCheckOutAt()));
        snapshot.put("remark", attendee.getRemark());
        return snapshot;
    }
}
