package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 会议预约写事务：预约主档 + 预约会议室明细 + 审核历史 + 状态审计 + 幂等键同事务。
 *
 * <p>凡是涉及占用会议室时段或释放占用的动作（新建/编辑/提交/审核通过/审核拒绝/退回/取消），
 * 都在事务内先按 room_id 升序对 gad_meeting_room 加行锁，再逐会议室重跑可预约性与时间冲突检查，
 * 提交与审核通过时把冲突检查结果写入 booking_room.conflict_snapshot。
 */
@Service
public class MeetingBookingTxService {

    static final String BIZ = MeetingBookingConstants.BIZ_BOOKING;

    private static final String BOOKING_LABEL = "会议预约";

    private static final String BOOKING_ROOM_LABEL = "预约会议室明细";

    private final MeetingBookingMapper bookingMapper;

    private final MeetingBookingRoomMapper bookingRoomMapper;

    private final MeetingRoomAvailabilityChecker availabilityChecker;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final MeetingReviewHistoryRecorder reviewHistoryRecorder;

    public MeetingBookingTxService(MeetingBookingMapper bookingMapper,
                                   MeetingBookingRoomMapper bookingRoomMapper,
                                   MeetingRoomAvailabilityChecker availabilityChecker,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard,
                                   MeetingReviewHistoryRecorder reviewHistoryRecorder) {
        this.bookingMapper = bookingMapper;
        this.bookingRoomMapper = bookingRoomMapper;
        this.availabilityChecker = availabilityChecker;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.reviewHistoryRecorder = reviewHistoryRecorder;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingBooking booking, List<MeetingBookingRoom> rooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (rooms == null || rooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        lockRoomIds(booking.getCompanyId(), collectRoomIds(rooms, null));
        verifyRoomRows(booking, rooms, null, null, now);
        booking.setCreatedAt(now);
        booking.setUpdatedAt(now);
        try {
            bookingMapper.insert(booking);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议预约编号已存在");
        }
        insertRooms(booking, rooms, now);
        auditTrail.logStatus(booking.getCompanyId(), BIZ, booking.getId(), StatusLog.DIM_BUSINESS,
                null, booking.getStatus(), MeetingBookingConstants.ACTION_CREATE, operator,
                MeetingBookingSupport.truncate(MeetingBookingSupport.firstNonBlank(
                                booking.getMeetingSubject(), "新建会议预约"),
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, booking.getId(),
                booking.getCompanyId(), operator.getOperatorId());
        return booking.getId();
    }

    // ------------------------------------------------------------ 编辑（仅草稿）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingBooking current, MeetingBooking patch,
                       List<MeetingBookingRoom> existingRooms, List<MeetingBookingRoom> newRooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<MeetingBookingRoom> targetRooms = newRooms == null
                ? (existingRooms == null ? new ArrayList<>() : existingRooms)
                : newRooms;
        if (targetRooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        Set<Long> lockIds = new HashSet<>();
        if (existingRooms != null) {
            for (MeetingBookingRoom room : existingRooms) {
                if (room.getRoomId() != null) {
                    lockIds.add(room.getRoomId());
                }
            }
        }
        for (MeetingBookingRoom room : targetRooms) {
            if (room.getRoomId() != null) {
                lockIds.add(room.getRoomId());
            }
        }
        lockRoomIds(current.getCompanyId(), lockIds);
        verifyRoomRows(patch, targetRooms, current.getId(), null, now);
        int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                .set(MeetingBooking::getBookingType, patch.getBookingType())
                .set(MeetingBooking::getApplicantDeptId, patch.getApplicantDeptId())
                .set(MeetingBooking::getMeetingSubject, patch.getMeetingSubject())
                .set(MeetingBooking::getMeetingType, patch.getMeetingType())
                .set(MeetingBooking::getMeetingMode, patch.getMeetingMode())
                .set(MeetingBooking::getExpectedAttendeeCount, patch.getExpectedAttendeeCount())
                .set(MeetingBooking::getStartAt, patch.getStartAt())
                .set(MeetingBooking::getEndAt, patch.getEndAt())
                .set(MeetingBooking::getRecurrenceType, patch.getRecurrenceType())
                .set(MeetingBooking::getRecurrenceConfig, patch.getRecurrenceConfig())
                .set(MeetingBooking::getUpdatedAt, now)
                .eq(MeetingBooking::getId, current.getId())
                .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                .eq(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        if (newRooms == null) {
            for (MeetingBookingRoom room : targetRooms) {
                int roomRows = bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                        .set(MeetingBookingRoom::getExpectedCapacity, room.getExpectedCapacity())
                        .set(MeetingBookingRoom::getConflictSnapshot, room.getConflictSnapshot())
                        .eq(MeetingBookingRoom::getId, room.getId())
                        .eq(MeetingBookingRoom::getBookingId, current.getId()));
                OptimisticLockUtils.checkUpdated(roomRows, BOOKING_ROOM_LABEL);
            }
        } else {
            bookingRoomMapper.delete(Wrappers.<MeetingBookingRoom>lambdaQuery()
                    .eq(MeetingBookingRoom::getBookingId, current.getId()));
            insertRooms(current, newRooms, now);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), MeetingBookingConstants.ACTION_UPDATE, operator,
                "编辑会议预约");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交

    @Transactional(rollbackFor = Exception.class)
    public void submit(MeetingBooking current, List<MeetingBookingRoom> rooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (rooms == null || rooms.isEmpty()) {
            throw new ServiceException("预约会议室明细不能为空");
        }
        lockRoomIds(current.getCompanyId(), collectRoomIds(rooms, null));
        verifyRoomRows(current, rooms, current.getId(), null, now);
        for (MeetingBookingRoom room : rooms) {
            int roomRows = bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                    .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_PENDING)
                    .set(MeetingBookingRoom::getExpectedCapacity, room.getExpectedCapacity())
                    .set(MeetingBookingRoom::getConflictSnapshot, room.getConflictSnapshot())
                    .eq(MeetingBookingRoom::getId, room.getId())
                    .eq(MeetingBookingRoom::getBookingId, current.getId()));
            OptimisticLockUtils.checkUpdated(roomRows, BOOKING_ROOM_LABEL);
        }
        int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_SUBMITTED)
                .set(MeetingBooking::getSubmittedAt, now)
                .set(MeetingBooking::getUpdatedAt, now)
                .eq(MeetingBooking::getId, current.getId())
                .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                .eq(MeetingBooking::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingBookingConstants.BOOKING_STATUS_SUBMITTED,
                MeetingBookingConstants.ACTION_SUBMIT, operator,
                MeetingBookingConstants.DEFAULT_BOOKING_SUBMIT_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 审核

    @Transactional(rollbackFor = Exception.class)
    public void review(MeetingBooking current, List<MeetingBookingRoom> rooms, String reviewResult,
                       String reviewComment, Long attachmentRelationId,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String fromStatus = current.getStatus();
        if (MeetingBookingConstants.REVIEW_RESULT_APPROVED.equals(reviewResult)) {
            if (rooms == null || rooms.isEmpty()) {
                throw new ServiceException("预约会议室明细不能为空");
            }
            lockRoomIds(current.getCompanyId(), collectRoomIds(rooms, null));
            verifyRoomRows(current, rooms, current.getId(), null, now);
            for (MeetingBookingRoom room : rooms) {
                int roomRows = bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                        .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_CONFIRMED)
                        .set(MeetingBookingRoom::getExpectedCapacity, room.getExpectedCapacity())
                        .set(MeetingBookingRoom::getConflictSnapshot, room.getConflictSnapshot())
                        .eq(MeetingBookingRoom::getId, room.getId())
                        .eq(MeetingBookingRoom::getBookingId, current.getId()));
                OptimisticLockUtils.checkUpdated(roomRows, BOOKING_ROOM_LABEL);
            }
            int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                    .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_CONFIRMED)
                    .set(MeetingBooking::getReviewerId, operator.getOperatorId())
                    .set(MeetingBooking::getReviewedAt, now)
                    .set(MeetingBooking::getReviewResult, reviewResult)
                    .set(MeetingBooking::getReviewComment, reviewComment)
                    .set(MeetingBooking::getConfirmedAt, now)
                    .set(MeetingBooking::getUpdatedAt, now)
                    .eq(MeetingBooking::getId, current.getId())
                    .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                    .eq(MeetingBooking::getStatus, fromStatus));
            OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    fromStatus, MeetingBookingConstants.BOOKING_STATUS_CONFIRMED,
                    MeetingBookingConstants.ACTION_REVIEW, operator,
                    MeetingBookingSupport.truncate(reviewComment == null
                                    ? MeetingBookingConstants.DEFAULT_APPROVE_REASON : reviewComment,
                            MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
            reviewHistoryRecorder.append(current.getCompanyId(),
                    MeetingBookingConstants.REVIEW_BIZ_BOOKING, current.getId(), reviewResult,
                    operator, reviewComment, attachmentRelationId, now);
        } else if (MeetingBookingConstants.REVIEW_RESULT_REJECTED.equals(reviewResult)) {
            lockRoomIds(current.getCompanyId(), collectRoomIds(rooms, null));
            bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                    .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_REJECTED)
                    .eq(MeetingBookingRoom::getBookingId, current.getId()));
            int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                    .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_REJECTED)
                    .set(MeetingBooking::getReviewerId, operator.getOperatorId())
                    .set(MeetingBooking::getReviewedAt, now)
                    .set(MeetingBooking::getReviewResult, reviewResult)
                    .set(MeetingBooking::getReviewComment, reviewComment)
                    .set(MeetingBooking::getUpdatedAt, now)
                    .eq(MeetingBooking::getId, current.getId())
                    .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                    .eq(MeetingBooking::getStatus, fromStatus));
            OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    fromStatus, MeetingBookingConstants.BOOKING_STATUS_REJECTED,
                    MeetingBookingConstants.ACTION_REVIEW, operator,
                    MeetingBookingSupport.truncate(reviewComment == null
                                    ? MeetingBookingConstants.DEFAULT_REJECT_REASON : reviewComment,
                            MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
            reviewHistoryRecorder.append(current.getCompanyId(),
                    MeetingBookingConstants.REVIEW_BIZ_BOOKING, current.getId(), reviewResult,
                    operator, reviewComment, attachmentRelationId, now);
        } else {
            lockRoomIds(current.getCompanyId(), collectRoomIds(rooms, null));
            bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                    .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_PENDING)
                    .eq(MeetingBookingRoom::getBookingId, current.getId()));
            int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                    .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_DRAFT)
                    .set(MeetingBooking::getReviewerId, operator.getOperatorId())
                    .set(MeetingBooking::getReviewedAt, now)
                    .set(MeetingBooking::getReviewResult, reviewResult)
                    .set(MeetingBooking::getReviewComment, reviewComment)
                    .set(MeetingBooking::getUpdatedAt, now)
                    .eq(MeetingBooking::getId, current.getId())
                    .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                    .eq(MeetingBooking::getStatus, fromStatus));
            OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    fromStatus, MeetingBookingConstants.BOOKING_STATUS_DRAFT,
                    MeetingBookingConstants.ACTION_REVIEW, operator,
                    MeetingBookingSupport.truncate(reviewComment == null
                                    ? MeetingBookingConstants.DEFAULT_RETURN_REASON : reviewComment,
                            MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
            reviewHistoryRecorder.append(current.getCompanyId(),
                    MeetingBookingConstants.REVIEW_BIZ_BOOKING, current.getId(), reviewResult,
                    operator, reviewComment, attachmentRelationId, now);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingBooking current, List<MeetingBookingRoom> rooms, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        lockRoomIds(current.getCompanyId(), collectRoomIds(rooms, null));
        int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_CANCELLED)
                .set(MeetingBooking::getCancelReason, reason)
                .set(MeetingBooking::getUpdatedAt, now)
                .eq(MeetingBooking::getId, current.getId())
                .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                .eq(MeetingBooking::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_CANCELLED)
                .eq(MeetingBookingRoom::getBookingId, current.getId()));
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingBookingConstants.BOOKING_STATUS_CANCELLED,
                MeetingBookingConstants.ACTION_CANCEL, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成

    @Transactional(rollbackFor = Exception.class)
    public void complete(MeetingBooking current, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_COMPLETED)
                .set(MeetingBooking::getUpdatedAt, now)
                .eq(MeetingBooking::getId, current.getId())
                .eq(MeetingBooking::getCompanyId, current.getCompanyId())
                .eq(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, BOOKING_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingBookingConstants.BOOKING_STATUS_COMPLETED,
                MeetingBookingConstants.ACTION_COMPLETE, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private void lockRoomIds(Long companyId, Set<Long> roomIds) {
        if (roomIds == null || roomIds.isEmpty()) {
            return;
        }
        availabilityChecker.lockRoomsForUpdate(companyId, roomIds);
    }

    static Set<Long> collectRoomIds(List<MeetingBookingRoom> rooms, Set<Long> extra) {
        Set<Long> ids = new HashSet<>();
        if (extra != null) {
            ids.addAll(extra);
        }
        if (rooms != null) {
            for (MeetingBookingRoom room : rooms) {
                if (room != null && room.getRoomId() != null) {
                    ids.add(room.getRoomId());
                }
            }
        }
        return ids;
    }

    /**
     * 逐会议室校验：时间范围、会议室存在/开放/状态/容量/布局/开放时段、并发冲突快照。
     * 调用前必须已按升序锁定全部涉及会议室。
     */
    private void verifyRoomRows(MeetingBooking booking, List<MeetingBookingRoom> rooms,
                                Long excludeBookingId, Long excludeArrangementId, LocalDateTime now) {
        for (MeetingBookingRoom room : rooms) {
            if (room == null) {
                throw new ServiceException("预约会议室明细不能为空");
            }
            LocalDateTime startAt = room.getStartAt();
            LocalDateTime endAt = room.getEndAt();
            if (startAt == null || endAt == null || !startAt.isBefore(endAt)) {
                throw new ServiceException("预约会议室使用时间不合法：开始时间必须早于结束时间");
            }
            if (booking.getStartAt() != null && startAt.isBefore(booking.getStartAt())
                    || booking.getEndAt() != null && endAt.isAfter(booking.getEndAt())) {
                throw new ServiceException("预约会议室使用时间必须在会议预约时间范围内");
            }
            Integer effectiveCapacity = room.getExpectedCapacity() != null
                    ? room.getExpectedCapacity() : booking.getExpectedAttendeeCount();
            MeetingRoom realRoom = availabilityChecker.loadAndVerifyRoom(booking.getCompanyId(),
                    room.getRoomId(), room.getLayoutId(), effectiveCapacity, startAt, endAt, "预约会议室");
            if (room.getExpectedCapacity() == null && booking.getExpectedAttendeeCount() != null) {
                room.setExpectedCapacity(booking.getExpectedAttendeeCount());
            }
            String snapshot = availabilityChecker.checkConflictsAndBuildSnapshot(booking.getCompanyId(),
                    realRoom.getId(), startAt, endAt, excludeBookingId, excludeArrangementId, now);
            room.setConflictSnapshot(snapshot);
        }
    }

    private void insertRooms(MeetingBooking booking, List<MeetingBookingRoom> rooms, LocalDateTime now) {
        for (MeetingBookingRoom room : rooms) {
            room.setId(null);
            room.setBookingId(booking.getId());
            room.setStatus(MeetingBookingConstants.BOOKING_ROOM_STATUS_PENDING);
            room.setCreatedAt(now);
            try {
                bookingRoomMapper.insert(room);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("同一会议室内存在重复时段的预约明细");
            }
        }
    }
}
