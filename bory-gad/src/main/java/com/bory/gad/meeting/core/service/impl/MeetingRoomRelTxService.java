package com.bory.gad.meeting.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.booking.service.impl.MeetingRoomAvailabilityChecker;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingRoomRelMapper;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 会议会议室关联写事务（gad_meeting_room_rel）：关联写 + 会议室防并发占用 + 快照 + 审计 + 幂等键同事务。
 *
 * <p>并发控制（多会议室独立检查，每个关联行只占用一个会议室）：
 * <ol>
 *   <li>事务内先复用 5B {@link MeetingRoomAvailabilityChecker#lockRoomsForUpdate} 按 room_id 升序对
 *       gad_meeting_room 加 {@code FOR UPDATE} 行锁（与 5B 预约/安排共享同一把会议室行锁）；</li>
 *   <li>重读会议主档：必须同公司且状态不为 CANCELLED/COMPLETED；</li>
 *   <li>校验 5A 会议室存在同公司、open_status=OPEN、room_status=AVAILABLE，layout_id 非空时必须属于该会议室且未停用；</li>
 *   <li>写入会议室名称/地点/容量快照（room_name_snapshot/location_snapshot/capacity_snapshot）；</li>
 *   <li>应用层校验唯一键 (meeting_id, room_id, start_at)，并依次检查三类时段重叠占用：
 *       本表正式会议占用（排除自身 rel.id 与已取消会议）、5B 预约明细占用（PENDING/CONFIRMED 且预约非 CANCELLED/REJECTED，
 *       排除本会议来源 booking_id）、5B 安排明细占用（ARRANGED/CONFIRMED，排除本会议来源 arrangement_id）。</li>
 * </ol>
 */
@Service
public class MeetingRoomRelTxService {

    private static final String ROOM_REL_LABEL = "会议会议室关联";

    private static final String BIZ = MeetingCoreConstants.BIZ_ROOM_REL;

    private final MeetingRoomRelMapper roomRelMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final MeetingRoomMapper roomMapper;

    private final MeetingRoomLayoutMapper layoutMapper;

    private final MeetingRoomAvailabilityChecker availabilityChecker;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomRelTxService(MeetingRoomRelMapper roomRelMapper,
                                   MeetingInfoMapper meetingInfoMapper,
                                   MeetingRoomMapper roomMapper,
                                   MeetingRoomLayoutMapper layoutMapper,
                                   MeetingRoomAvailabilityChecker availabilityChecker,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.roomRelMapper = roomRelMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.roomMapper = roomMapper;
        this.layoutMapper = layoutMapper;
        this.availabilityChecker = availabilityChecker;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingInfo validatedMeeting, MeetingRoomRel rel, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        MeetingInfo meeting = reloadEditableMeeting(validatedMeeting.getCompanyId(), validatedMeeting.getId());
        availabilityChecker.lockRoomsForUpdate(meeting.getCompanyId(), List.of(rel.getRoomId()));
        verifyAndFill(meeting, rel, null);
        rel.setCreatedAt(now);
        try {
            roomRelMapper.insert(rel);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该会议已关联同一会议室同一开始时间的使用记录");
        }
        auditTrail.logStatus(meeting.getCompanyId(), BIZ, rel.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.ACTION_CREATE,
                operator, "新增会议会议室关联：" + rel.getRoomNameSnapshot());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rel.getId(),
                meeting.getCompanyId(), operator.getOperatorId());
        return rel.getId();
    }

    // ------------------------------------------------------------ 编辑

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingInfo validatedMeeting, MeetingRoomRel existing, MeetingRoomRel patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        MeetingInfo meeting = reloadEditableMeeting(validatedMeeting.getCompanyId(), validatedMeeting.getId());
        Set<Long> lockRoomIds = new HashSet<>();
        lockRoomIds.add(existing.getRoomId());
        lockRoomIds.add(patch.getRoomId());
        availabilityChecker.lockRoomsForUpdate(meeting.getCompanyId(), lockRoomIds);
        verifyAndFill(meeting, patch, existing.getId());
        int rows;
        try {
            rows = roomRelMapper.update(null, Wrappers.<MeetingRoomRel>lambdaUpdate()
                    .set(MeetingRoomRel::getRoomId, patch.getRoomId())
                    .set(MeetingRoomRel::getLayoutId, patch.getLayoutId())
                    .set(MeetingRoomRel::getUsageType, patch.getUsageType())
                    .set(MeetingRoomRel::getStartAt, patch.getStartAt())
                    .set(MeetingRoomRel::getEndAt, patch.getEndAt())
                    .set(MeetingRoomRel::getRoomNameSnapshot, patch.getRoomNameSnapshot())
                    .set(MeetingRoomRel::getLocationSnapshot, patch.getLocationSnapshot())
                    .set(MeetingRoomRel::getCapacitySnapshot, patch.getCapacitySnapshot())
                    .eq(MeetingRoomRel::getId, existing.getId())
                    .eq(MeetingRoomRel::getMeetingId, existing.getMeetingId())
                    .eq(MeetingRoomRel::getRoomId, existing.getRoomId())
                    .eq(MeetingRoomRel::getStartAt, existing.getStartAt()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该会议已关联同一会议室同一开始时间的使用记录");
        }
        OptimisticLockUtils.checkUpdated(rows, ROOM_REL_LABEL);
        auditTrail.logStatus(meeting.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE,
                MeetingCoreConstants.ACTION_UPDATE, operator, "编辑会议会议室关联：" + patch.getRoomNameSnapshot());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                meeting.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 移除

    @Transactional(rollbackFor = Exception.class)
    public void remove(MeetingInfo validatedMeeting, MeetingRoomRel existing, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        MeetingInfo meeting = reloadEditableMeeting(validatedMeeting.getCompanyId(), validatedMeeting.getId());
        availabilityChecker.lockRoomsForUpdate(meeting.getCompanyId(), List.of(existing.getRoomId()));
        int rows = roomRelMapper.delete(Wrappers.<MeetingRoomRel>lambdaQuery()
                .eq(MeetingRoomRel::getId, existing.getId())
                .eq(MeetingRoomRel::getMeetingId, existing.getMeetingId())
                .eq(MeetingRoomRel::getRoomId, existing.getRoomId())
                .eq(MeetingRoomRel::getStartAt, existing.getStartAt()));
        OptimisticLockUtils.checkUpdated(rows, ROOM_REL_LABEL);
        auditTrail.logStatus(meeting.getCompanyId(), BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_REMOVED,
                MeetingCoreConstants.ACTION_REMOVE, operator, "移除会议会议室关联");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, existing.getId(),
                meeting.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    /** 事务内重读会议，确认同公司且状态允许维护会议室关联（非 CANCELLED/COMPLETED）。 */
    private MeetingInfo reloadEditableMeeting(Long companyId, Long meetingId) {
        MeetingInfo meeting = meetingInfoMapper.selectById(meetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
        if (meeting.getStatus() != null
                && MeetingCoreConstants.ROOM_REL_LOCKED_MEETING_STATUSES.contains(meeting.getStatus())) {
            throw new ServiceException("正式会议当前状态不允许维护会议室关联：" + meeting.getStatus());
        }
        return meeting;
    }

    /**
     * 校验会议室可占用性、回填快照、校验唯一键与三类时段占用冲突。调用前必须已锁定涉及会议室行。
     *
     * @param existingRelId 编辑时排除自身关联ID（新增传 null）
     */
    private void verifyAndFill(MeetingInfo meeting, MeetingRoomRel rel, Long existingRelId) {
        Long companyId = meeting.getCompanyId();
        Long roomId = rel.getRoomId();
        LocalDateTime startAt = rel.getStartAt();
        LocalDateTime endAt = rel.getEndAt();
        if (roomId == null || roomId <= 0L) {
            throw new ServiceException("会议室ID不能为空");
        }
        if (startAt == null || endAt == null || !startAt.isBefore(endAt)) {
            throw new ServiceException("会议室使用时间不合法：开始时间必须早于结束时间");
        }
        MeetingRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        if (!MeetingRoomConstants.OPEN_STATUS_OPEN.equalsIgnoreCase(room.getOpenStatus())) {
            throw new ServiceException("会议室未开放：" + room.getRoomName());
        }
        if (!MeetingRoomConstants.ROOM_STATUS_AVAILABLE.equalsIgnoreCase(room.getRoomStatus())) {
            throw new ServiceException("会议室当前状态不可用：" + room.getRoomName()
                    + "（" + room.getRoomStatus() + "）");
        }
        if (rel.getLayoutId() != null) {
            MeetingRoomLayout layout = layoutMapper.selectById(rel.getLayoutId());
            if (layout == null || !roomId.equals(layout.getRoomId())) {
                throw new ServiceException("会议室布局不存在或不属于该会议室");
            }
            if (layout.getStatus() != null
                    && !MeetingRoomConstants.STATUS_ACTIVE.equalsIgnoreCase(layout.getStatus())) {
                throw new ServiceException("会议室布局已停用：" + layout.getLayoutName());
            }
        }
        rel.setRoomNameSnapshot(room.getRoomName());
        rel.setLocationSnapshot(room.getLocationId());
        rel.setCapacitySnapshot(room.getCapacity());
        Long duplicateCount = roomRelMapper.selectCount(Wrappers.<MeetingRoomRel>lambdaQuery()
                .eq(MeetingRoomRel::getMeetingId, meeting.getId())
                .eq(MeetingRoomRel::getRoomId, roomId)
                .eq(MeetingRoomRel::getStartAt, startAt)
                .ne(existingRelId != null, MeetingRoomRel::getId, existingRelId));
        if (duplicateCount != null && duplicateCount > 0L) {
            throw new ServiceException("该会议已关联同一会议室同一开始时间的使用记录");
        }
        List<Long> relConflicts = roomRelMapper.selectActiveConflictMeetingRoomRelIds(
                companyId, roomId, startAt, endAt, existingRelId);
        List<Long> bookingConflicts = roomRelMapper.selectActiveConflictBookingRoomIds(
                companyId, roomId, startAt, endAt, meeting.getBookingId());
        List<Long> arrangementConflicts = roomRelMapper.selectActiveConflictArrangementRoomIds(
                companyId, roomId, startAt, endAt, meeting.getArrangementId());
        if (nonEmpty(relConflicts) || nonEmpty(bookingConflicts) || nonEmpty(arrangementConflicts)) {
            throw new ServiceException("会议室在所选时段已被占用，无法关联：roomId=" + roomId);
        }
    }

    private static boolean nonEmpty(List<Long> ids) {
        return ids != null && !ids.isEmpty();
    }
}
