package com.bory.gad.meeting.booking.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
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
 * 会议安排写事务：安排主档 + 安排会议室明细（快照）+ 来源单据回写 + 审核历史 + 状态审计 + 幂等键同事务。
 *
 * <p>新建/编辑/确认在事务内先按 room_id 升序对涉及会议室加行锁，再逐会议室重跑可预约性与时间冲突检查
 * （安排来源为预约时排除来源预约自身的占用，检查自身时排除自身安排ID）；确认成功时安排明细置 CONFIRMED，
 * 来源预约 SUBMITTED→CONFIRMED、来源申请 APPROVED→ARRANGED。
 */
@Service
public class MeetingArrangementTxService {

    static final String BIZ = MeetingBookingConstants.BIZ_ARRANGEMENT;

    private static final String ARRANGEMENT_LABEL = "会议安排";

    private static final String ARRANGEMENT_ROOM_LABEL = "安排会议室明细";

    private final MeetingArrangementMapper arrangementMapper;

    private final MeetingArrangementRoomMapper arrangementRoomMapper;

    private final MeetingBookingMapper bookingMapper;

    private final MeetingBookingRoomMapper bookingRoomMapper;

    private final MeetingApplicationMapper applicationMapper;

    private final MeetingRoomAvailabilityChecker availabilityChecker;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final MeetingReviewHistoryRecorder reviewHistoryRecorder;

    public MeetingArrangementTxService(MeetingArrangementMapper arrangementMapper,
                                       MeetingArrangementRoomMapper arrangementRoomMapper,
                                       MeetingBookingMapper bookingMapper,
                                       MeetingBookingRoomMapper bookingRoomMapper,
                                       MeetingApplicationMapper applicationMapper,
                                       MeetingRoomAvailabilityChecker availabilityChecker,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard,
                                       MeetingReviewHistoryRecorder reviewHistoryRecorder) {
        this.arrangementMapper = arrangementMapper;
        this.arrangementRoomMapper = arrangementRoomMapper;
        this.bookingMapper = bookingMapper;
        this.bookingRoomMapper = bookingRoomMapper;
        this.applicationMapper = applicationMapper;
        this.availabilityChecker = availabilityChecker;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.reviewHistoryRecorder = reviewHistoryRecorder;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingArrangement arrangement, List<MeetingArrangementRoom> rooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (rooms == null || rooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        arrangement.setArrangedBy(operator.getOperatorId());
        arrangement.setArrangedAt(now);
        arrangement.setConfirmStatus(MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING);
        arrangement.setCreatedAt(now);
        lockRooms(arrangement.getCompanyId(), collectRoomIds(rooms, null));
        verifyRoomRows(arrangement, rooms, null, now);
        try {
            arrangementMapper.insert(arrangement);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议安排编号已存在");
        }
        insertRooms(arrangement, rooms, now);
        auditTrail.logStatus(arrangement.getCompanyId(), BIZ, arrangement.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING,
                MeetingBookingConstants.ACTION_CREATE, operator,
                MeetingBookingSupport.truncate(MeetingBookingSupport.firstNonBlank(
                                arrangement.getRemark(), "新建会议安排"),
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, arrangement.getId(),
                arrangement.getCompanyId(), operator.getOperatorId());
        return arrangement.getId();
    }

    // ------------------------------------------------------------ 编辑（仅待确认）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingArrangement current, MeetingArrangement patch,
                       List<MeetingArrangementRoom> existingRooms, List<MeetingArrangementRoom> newRooms,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (newRooms == null || newRooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        Set<Long> lockIds = collectRoomIds(newRooms, collectRoomIds(existingRooms, null));
        lockRooms(current.getCompanyId(), lockIds);
        patch.setArrangedBy(operator.getOperatorId());
        patch.setArrangedAt(now);
        verifyRoomRows(patch, newRooms, current.getId(), now);
        int rows = arrangementMapper.update(null, Wrappers.<MeetingArrangement>lambdaUpdate()
                .set(MeetingArrangement::getApplicationId, patch.getApplicationId())
                .set(MeetingArrangement::getBookingId, patch.getBookingId())
                .set(MeetingArrangement::getArrangementType, patch.getArrangementType())
                .set(MeetingArrangement::getArrangedBy, operator.getOperatorId())
                .set(MeetingArrangement::getArrangedAt, now)
                .set(MeetingArrangement::getRemark, patch.getRemark())
                .eq(MeetingArrangement::getId, current.getId())
                .eq(MeetingArrangement::getCompanyId, current.getCompanyId())
                .eq(MeetingArrangement::getConfirmStatus, MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING));
        OptimisticLockUtils.checkUpdated(rows, ARRANGEMENT_LABEL);
        arrangementRoomMapper.delete(Wrappers.<MeetingArrangementRoom>lambdaQuery()
                .eq(MeetingArrangementRoom::getArrangementId, current.getId()));
        insertRooms(current, newRooms, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING,
                MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING,
                MeetingBookingConstants.ACTION_UPDATE, operator, "编辑会议安排");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认

    @Transactional(rollbackFor = Exception.class)
    public void confirm(MeetingArrangement current, List<MeetingArrangementRoom> rooms,
                        MeetingBooking sourceBooking, MeetingApplication sourceApplication,
                        String reason, String reviewComment, Long attachmentRelationId,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (rooms == null || rooms.isEmpty()) {
            throw new ServiceException("安排会议室明细不能为空");
        }
        lockRooms(current.getCompanyId(), collectRoomIds(rooms, null));
        verifyRoomRows(current, rooms, current.getId(), now);
        for (MeetingArrangementRoom room : rooms) {
            int roomRows = arrangementRoomMapper.update(null, Wrappers.<MeetingArrangementRoom>lambdaUpdate()
                    .set(MeetingArrangementRoom::getStatus,
                            MeetingBookingConstants.ARRANGEMENT_ROOM_STATUS_CONFIRMED)
                    .eq(MeetingArrangementRoom::getId, room.getId())
                    .eq(MeetingArrangementRoom::getArrangementId, current.getId()));
            OptimisticLockUtils.checkUpdated(roomRows, ARRANGEMENT_ROOM_LABEL);
        }
        int rows = arrangementMapper.update(null, Wrappers.<MeetingArrangement>lambdaUpdate()
                .set(MeetingArrangement::getConfirmStatus, MeetingBookingConstants.ARRANGEMENT_STATUS_CONFIRMED)
                .set(MeetingArrangement::getConfirmedBy, operator.getOperatorId())
                .set(MeetingArrangement::getConfirmedAt, now)
                .eq(MeetingArrangement::getId, current.getId())
                .eq(MeetingArrangement::getCompanyId, current.getCompanyId())
                .eq(MeetingArrangement::getConfirmStatus, MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING));
        OptimisticLockUtils.checkUpdated(rows, ARRANGEMENT_LABEL);
        writeBackBooking(current, sourceBooking, reason, operator, now);
        writeBackApplication(current, sourceApplication, reason, operator, now);
        reviewHistoryRecorder.append(current.getCompanyId(),
                MeetingBookingConstants.REVIEW_BIZ_ARRANGEMENT, current.getId(),
                MeetingBookingConstants.REVIEW_RESULT_APPROVED, operator, reviewComment,
                attachmentRelationId, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING,
                MeetingBookingConstants.ARRANGEMENT_STATUS_CONFIRMED,
                MeetingBookingConstants.ACTION_CONFIRM, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 驳回

    @Transactional(rollbackFor = Exception.class)
    public void reject(MeetingArrangement current, List<MeetingArrangementRoom> rooms,
                       String reason, String reviewComment, Long attachmentRelationId,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        lockRooms(current.getCompanyId(), collectRoomIds(rooms, null));
        arrangementRoomMapper.update(null, Wrappers.<MeetingArrangementRoom>lambdaUpdate()
                .set(MeetingArrangementRoom::getStatus,
                        MeetingBookingConstants.ARRANGEMENT_ROOM_STATUS_CANCELLED)
                .eq(MeetingArrangementRoom::getArrangementId, current.getId()));
        int rows = arrangementMapper.update(null, Wrappers.<MeetingArrangement>lambdaUpdate()
                .set(MeetingArrangement::getConfirmStatus, MeetingBookingConstants.ARRANGEMENT_STATUS_REJECTED)
                .set(MeetingArrangement::getConfirmedBy, operator.getOperatorId())
                .set(MeetingArrangement::getConfirmedAt, now)
                .eq(MeetingArrangement::getId, current.getId())
                .eq(MeetingArrangement::getCompanyId, current.getCompanyId())
                .eq(MeetingArrangement::getConfirmStatus, MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING));
        OptimisticLockUtils.checkUpdated(rows, ARRANGEMENT_LABEL);
        reviewHistoryRecorder.append(current.getCompanyId(),
                MeetingBookingConstants.REVIEW_BIZ_ARRANGEMENT, current.getId(),
                MeetingBookingConstants.REVIEW_RESULT_REJECTED, operator, reviewComment,
                attachmentRelationId, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.ARRANGEMENT_STATUS_PENDING,
                MeetingBookingConstants.ARRANGEMENT_STATUS_REJECTED,
                MeetingBookingConstants.ACTION_REJECT, operator,
                MeetingBookingSupport.truncate(reason, MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 来源回写

    private void writeBackBooking(MeetingArrangement arrangement, MeetingBooking sourceBooking,
                                  String reason, OperatorContext operator, LocalDateTime now) {
        if (arrangement.getBookingId() == null) {
            return;
        }
        if (sourceBooking == null) {
            throw new ServiceException("来源会议预约不存在或无权访问");
        }
        if (MeetingBookingConstants.BOOKING_STATUS_CONFIRMED.equals(sourceBooking.getStatus())) {
            return;
        }
        if (!MeetingBookingConstants.BOOKING_STATUS_SUBMITTED.equals(sourceBooking.getStatus())) {
            throw new ServiceException("来源会议预约当前状态不允许安排确认：" + sourceBooking.getStatus(),
                    com.bory.common.constant.HttpStatus.CONFLICT);
        }
        int rows = bookingMapper.update(null, Wrappers.<MeetingBooking>lambdaUpdate()
                .set(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_CONFIRMED)
                .set(MeetingBooking::getConfirmedAt, now)
                .set(MeetingBooking::getUpdatedAt, now)
                .eq(MeetingBooking::getId, sourceBooking.getId())
                .eq(MeetingBooking::getCompanyId, arrangement.getCompanyId())
                .eq(MeetingBooking::getStatus, MeetingBookingConstants.BOOKING_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, "来源会议预约");
        bookingRoomMapper.update(null, Wrappers.<MeetingBookingRoom>lambdaUpdate()
                .set(MeetingBookingRoom::getStatus, MeetingBookingConstants.BOOKING_ROOM_STATUS_CONFIRMED)
                .eq(MeetingBookingRoom::getBookingId, sourceBooking.getId()));
        auditTrail.logStatus(arrangement.getCompanyId(), MeetingBookingConstants.BIZ_BOOKING,
                sourceBooking.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.BOOKING_STATUS_SUBMITTED,
                MeetingBookingConstants.BOOKING_STATUS_CONFIRMED,
                MeetingBookingConstants.ACTION_CONFIRM, operator,
                MeetingBookingSupport.truncate("会议安排确认回写：" + reason,
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
    }

    private void writeBackApplication(MeetingArrangement arrangement, MeetingApplication sourceApplication,
                                      String reason, OperatorContext operator, LocalDateTime now) {
        if (arrangement.getApplicationId() == null) {
            return;
        }
        if (sourceApplication == null) {
            throw new ServiceException("来源会议申请不存在或无权访问");
        }
        if (MeetingBookingConstants.APPLICATION_STATUS_ARRANGED.equals(sourceApplication.getStatus())) {
            return;
        }
        if (!MeetingBookingConstants.APPLICATION_STATUS_APPROVED.equals(sourceApplication.getStatus())) {
            throw new ServiceException("来源会议申请当前状态不允许安排确认：" + sourceApplication.getStatus(),
                    com.bory.common.constant.HttpStatus.CONFLICT);
        }
        int rows = applicationMapper.update(null, Wrappers.<MeetingApplication>lambdaUpdate()
                .set(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_ARRANGED)
                .set(MeetingApplication::getUpdatedAt, now)
                .eq(MeetingApplication::getId, sourceApplication.getId())
                .eq(MeetingApplication::getCompanyId, arrangement.getCompanyId())
                .eq(MeetingApplication::getStatus, MeetingBookingConstants.APPLICATION_STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, "来源会议申请");
        auditTrail.logStatus(arrangement.getCompanyId(), MeetingBookingConstants.BIZ_APPLICATION,
                sourceApplication.getId(), StatusLog.DIM_BUSINESS,
                MeetingBookingConstants.APPLICATION_STATUS_APPROVED,
                MeetingBookingConstants.APPLICATION_STATUS_ARRANGED,
                MeetingBookingConstants.ACTION_ARRANGE, operator,
                MeetingBookingSupport.truncate(
                        MeetingBookingConstants.DEFAULT_APPLICATION_ARRANGE_REASON + "：" + reason,
                        MeetingBookingConstants.STATUS_LOG_REASON_MAX_LEN));
    }

    // ------------------------------------------------------------ 内部

    private void lockRooms(Long companyId, Set<Long> roomIds) {
        if (roomIds == null || roomIds.isEmpty()) {
            return;
        }
        availabilityChecker.lockRoomsForUpdate(companyId, roomIds);
    }

    private static Set<Long> collectRoomIds(List<MeetingArrangementRoom> rooms, Set<Long> extra) {
        Set<Long> ids = new HashSet<>();
        if (extra != null) {
            ids.addAll(extra);
        }
        if (rooms != null) {
            for (MeetingArrangementRoom room : rooms) {
                if (room != null && room.getRoomId() != null) {
                    ids.add(room.getRoomId());
                }
            }
        }
        return ids;
    }

    /**
     * 逐会议室校验并写入会议室快照与冲突检查快照。调用前必须已按升序锁定全部涉及会议室。
     *
     * @param excludeArrangementId 排除的自身安排ID（编辑/确认时避免与自身旧明细冲突）；
     *                             冲突检查同时排除安排来源预约自身占用（arrangement.booking_id）
     */
    private void verifyRoomRows(MeetingArrangement arrangement, List<MeetingArrangementRoom> rooms,
                                Long excludeArrangementId, LocalDateTime now) {
        Long sourceBookingId = arrangement.getBookingId();
        for (MeetingArrangementRoom room : rooms) {
            if (room == null) {
                throw new ServiceException("安排会议室明细不能为空");
            }
            LocalDateTime startAt = room.getStartAt();
            LocalDateTime endAt = room.getEndAt();
            if (startAt == null || endAt == null || !startAt.isBefore(endAt)) {
                throw new ServiceException("安排会议室使用时间不合法：开始时间必须早于结束时间");
            }
            MeetingRoom realRoom = availabilityChecker.loadAndVerifyRoom(arrangement.getCompanyId(),
                    room.getRoomId(), room.getLayoutId(), null, startAt, endAt, "安排会议室");
            availabilityChecker.checkConflictsAndBuildSnapshot(arrangement.getCompanyId(),
                    realRoom.getId(), startAt, endAt, sourceBookingId, excludeArrangementId, now);
            room.setCapacitySnapshot(realRoom.getCapacity());
            room.setLocationSnapshot(realRoom.getLocationId());
            room.setRoomStatusSnapshot(realRoom.getRoomStatus());
        }
    }

    private void insertRooms(MeetingArrangement arrangement, List<MeetingArrangementRoom> rooms,
                             LocalDateTime now) {
        for (MeetingArrangementRoom room : rooms) {
            room.setId(null);
            room.setArrangementId(arrangement.getId());
            room.setStatus(MeetingBookingConstants.ARRANGEMENT_ROOM_STATUS_ARRANGED);
            room.setCreatedAt(now);
            try {
                arrangementRoomMapper.insert(room);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("同一会议室内存在重复时段的安排明细");
            }
        }
    }
}
