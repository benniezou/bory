package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationReviewMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 入住分配写事务。
 *
 * <p>并发控制：所有涉及房间/床位的动作都在事务内先按主键升序锁定房间、再锁定床位，随后重查
 * 房间状态/容量/床位状态/有效分配冲突并做 CAS 条件更新；入住/终止/取消同步维护房间
 * currentOccupancy 与房间状态（FULL/AVAILABLE，维修/停用/关闭状态不自动覆盖）、床位状态、
 * 档案变更历史与住宿人员关系历史（只追加，结束旧记录只写 effective_to）。
 *
 * <p>住宿申请分配联动：分配成功后将申请从 CONFIRMED CAS 更新为 ALLOCATED，追加一条审核记录
 * （APPROVED，备注入住分配单号）并写申请状态审计与业务历史。
 */
@Service
public class DormAllocationTxService {

    private static final String BIZ = DormResidenceConstants.BIZ_ALLOCATION;

    private static final String LABEL = "入住分配";

    private final DormAllocationMapper allocationMapper;

    private final DormApplicationMapper applicationMapper;

    private final DormApplicationReviewMapper reviewMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final DormResidentHistoryMapper historyMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormAllocationTxService(DormAllocationMapper allocationMapper,
                                   DormApplicationMapper applicationMapper,
                                   DormApplicationReviewMapper reviewMapper,
                                   DormRoomMapper roomMapper,
                                   DormBedMapper bedMapper,
                                   DormResidentHistoryMapper historyMapper,
                                   IDormMasterHistoryService masterHistoryService,
                                   IDormBusinessHistoryService businessHistoryService,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard,
                                   BusinessNumberGenerator numberGenerator) {
        this.allocationMapper = allocationMapper;
        this.applicationMapper = applicationMapper;
        this.reviewMapper = reviewMapper;
        this.roomMapper = roomMapper;
        this.bedMapper = bedMapper;
        this.historyMapper = historyMapper;
        this.masterHistoryService = masterHistoryService;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建分配（预占床位）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormAllocation allocation, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long companyId = allocation.getCompanyId();
        // 锁序：房间 → 床位（单条也遵循先房后床）
        DormRoom room = DormResidenceSupport.lockRoom(roomMapper, companyId, allocation.getRoomId());
        DormBed bed = DormResidenceSupport.lockBed(bedMapper, companyId, allocation.getBedId());
        if (!allocation.getRoomId().equals(bed.getRoomId())
                || !allocation.getBuildingId().equals(bed.getBuildingId())
                || !allocation.getBuildingId().equals(room.getBuildingId())) {
            throw new ServiceException("床位与房间/楼栋归属不一致");
        }
        if (!DormBaseConstants.ROOM_STATUS_AVAILABLE.equals(room.getStatus())) {
            throw new ServiceException("房间当前状态不允许分配入住：" + room.getStatus());
        }
        int capacity = room.getCapacity() == null ? 0 : room.getCapacity();
        int occupancy = room.getCurrentOccupancy() == null ? 0 : room.getCurrentOccupancy();
        if (occupancy >= capacity) {
            throw new ServiceException("房间已满，无法分配入住");
        }
        if (!DormBaseConstants.BED_STATUS_AVAILABLE.equals(bed.getStatus())) {
            throw new ServiceException("床位当前状态不允许分配入住：" + bed.getStatus());
        }
        Long activeByBed = allocationMapper.selectCount(Wrappers.<DormAllocation>lambdaQuery()
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getBedId, allocation.getBedId())
                .in(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_ACTIVE_STATUSES));
        if (activeByBed != null && activeByBed > 0L) {
            throw new ServiceException("床位已存在有效入住分配");
        }

        DormApplication application = null;
        if (allocation.getApplicationId() != null) {
            application = applicationMapper.selectById(allocation.getApplicationId());
            if (application == null || !companyId.equals(application.getCompanyId())) {
                throw new ServiceException("住宿申请不存在或无权访问");
            }
            if (!application.getEmployeeId().equals(allocation.getEmployeeId())) {
                throw new ServiceException("员工与住宿申请不一致");
            }
            if (!DormResidenceConstants.APPLICATION_STATUS_CONFIRMED.equals(application.getStatus())) {
                throw new ServiceException("住宿申请未处于已确认(CONFIRMED)状态，不能分配入住");
            }
            Long activeByApp = allocationMapper.selectCount(Wrappers.<DormAllocation>lambdaQuery()
                    .eq(DormAllocation::getCompanyId, companyId)
                    .eq(DormAllocation::getApplicationId, application.getId())
                    .in(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_ACTIVE_STATUSES));
            if (activeByApp != null && activeByApp > 0L) {
                throw new ServiceException("住宿申请已存在有效入住分配");
            }
            int appRows = applicationMapper.update(null, Wrappers.<DormApplication>lambdaUpdate()
                    .set(DormApplication::getStatus, DormResidenceConstants.APPLICATION_STATUS_ALLOCATED)
                    .set(DormApplication::getUpdatedAt, now)
                    .eq(DormApplication::getId, application.getId())
                    .eq(DormApplication::getCompanyId, companyId)
                    .eq(DormApplication::getStatus,
                            DormResidenceConstants.APPLICATION_STATUS_CONFIRMED));
            OptimisticLockUtils.checkUpdated(appRows, "住宿申请");
        }

        String allocationNo = numberGenerator.next(DormResidenceConstants.NUMBER_ALLOCATION, null);
        allocation.setAllocationNo(allocationNo);
        allocation.setStatus(DormResidenceConstants.ALLOCATION_STATUS_RESERVED);
        allocation.setAllocatedBy(operator.getOperatorId());
        allocation.setAllocatedAt(now);
        allocation.setCreatedAt(now);
        allocation.setUpdatedAt(now);
        try {
            allocationMapper.insert(allocation);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("入住分配编号已存在");
        }

        int bedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_RESERVED)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, bed.getId())
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE));
        OptimisticLockUtils.checkUpdated(bedRows, "宿舍床位");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(bed),
                DormResidenceSupport.bedSnapshot(bed, DormBaseConstants.BED_STATUS_RESERVED),
                reason, operator.getOperatorId());

        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION, allocation.getId(),
                DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormResidenceSupport.allocationSnapshot(allocation), reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, allocation.getId(), StatusLog.DIM_BUSINESS,
                null, DormResidenceConstants.ALLOCATION_STATUS_RESERVED,
                DormResidenceConstants.ACTION_CREATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));

        if (application != null) {
            businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_APPLICATION,
                    application.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                    DormResidenceSupport.applicationSnapshot(application),
                    DormResidenceSupport.applicationSnapshot(application,
                            DormResidenceConstants.APPLICATION_STATUS_ALLOCATED),
                    reason, operator.getOperatorId());
            auditTrail.logStatus(companyId, DormResidenceConstants.BIZ_APPLICATION, application.getId(),
                    StatusLog.DIM_BUSINESS, DormResidenceConstants.APPLICATION_STATUS_CONFIRMED,
                    DormResidenceConstants.APPLICATION_STATUS_ALLOCATED,
                    DormResidenceConstants.ACTION_ALLOCATE, operator,
                    DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
            DormApplicationReview review = new DormApplicationReview();
            review.setCompanyId(companyId);
            review.setApplicationId(application.getId());
            review.setReviewResult(DormResidenceConstants.REVIEW_RESULT_APPROVED);
            review.setReviewerId(operator.getOperatorId());
            review.setReviewComment("入住分配确认：" + allocationNo);
            review.setReviewedAt(now);
            review.setCreatedAt(now);
            reviewMapper.insert(review);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, allocation.getId(), companyId,
                operator.getOperatorId());
        return allocation.getId();
    }

    // ------------------------------------------------------------ 取消预占（RESERVED→CANCELLED，释放床位）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormAllocation current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long companyId = current.getCompanyId();
        if (!DormResidenceConstants.ALLOCATION_STATUS_RESERVED.equals(current.getStatus())) {
            throw new ServiceException("仅预占(RESERVED)的入住分配可取消");
        }
        DormBed bed = DormResidenceSupport.lockBed(bedMapper, companyId, current.getBedId());
        if (!DormBaseConstants.BED_STATUS_RESERVED.equals(bed.getStatus())) {
            throw new ServiceException("床位当前状态不是预占(RESERVED)，无法取消入住分配");
        }
        int rows = allocationMapper.update(null, Wrappers.<DormAllocation>lambdaUpdate()
                .set(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CANCELLED)
                .set(DormAllocation::getUpdatedAt, now)
                .eq(DormAllocation::getId, current.getId())
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_RESERVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        int bedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, bed.getId())
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_RESERVED));
        OptimisticLockUtils.checkUpdated(bedRows, "宿舍床位");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(bed),
                DormResidenceSupport.bedSnapshot(bed, DormBaseConstants.BED_STATUS_AVAILABLE),
                reason, operator.getOperatorId());
        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION, current.getId(),
                DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormResidenceSupport.allocationSnapshot(current),
                DormResidenceSupport.allocationSnapshot(current,
                        DormResidenceConstants.ALLOCATION_STATUS_CANCELLED),
                reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.ALLOCATION_STATUS_CANCELLED,
                DormResidenceConstants.ACTION_CANCEL, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    // ------------------------------------------------------------ 办理入住（RESERVED→CHECKED_IN）

    @Transactional(rollbackFor = Exception.class)
    public void checkin(DormAllocation current, LocalDateTime actualCheckinAt, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime eventTime = actualCheckinAt == null ? now : actualCheckinAt;
        Long companyId = current.getCompanyId();
        if (!DormResidenceConstants.ALLOCATION_STATUS_RESERVED.equals(current.getStatus())) {
            throw new ServiceException("仅预占(RESERVED)的入住分配可办理入住");
        }
        DormRoom room = DormResidenceSupport.lockRoom(roomMapper, companyId, current.getRoomId());
        DormBed bed = DormResidenceSupport.lockBed(bedMapper, companyId, current.getBedId());
        if (!current.getRoomId().equals(bed.getRoomId())) {
            throw new ServiceException("床位与入住分配房间不一致");
        }
        if (!DormBaseConstants.BED_STATUS_RESERVED.equals(bed.getStatus())) {
            throw new ServiceException("床位当前状态不是预占(RESERVED)，无法办理入住");
        }
        if (DormResidenceSupport.isRoomBlockedStatus(room.getStatus())) {
            throw new ServiceException("房间当前状态不允许办理入住：" + room.getStatus());
        }
        int capacity = room.getCapacity() == null ? 0 : room.getCapacity();
        int occupancy = room.getCurrentOccupancy() == null ? 0 : room.getCurrentOccupancy();
        if (occupancy >= capacity) {
            throw new ServiceException("房间已满，无法办理入住");
        }
        int newOccupancy = occupancy + 1;
        String newRoomStatus = DormResidenceSupport.resolveRoomStatusAfterOccupancy(room.getStatus(),
                newOccupancy, capacity);
        int rows = allocationMapper.update(null, Wrappers.<DormAllocation>lambdaUpdate()
                .set(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN)
                .set(DormAllocation::getActualCheckinAt, eventTime)
                .set(DormAllocation::getConfirmedBy, operator.getOperatorId())
                .set(DormAllocation::getConfirmedAt, now)
                .set(DormAllocation::getUpdatedAt, now)
                .eq(DormAllocation::getId, current.getId())
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_RESERVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        int bedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_OCCUPIED)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, bed.getId())
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_RESERVED));
        OptimisticLockUtils.checkUpdated(bedRows, "宿舍床位");
        int roomRows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                .set(DormRoom::getCurrentOccupancy, newOccupancy)
                .set(DormRoom::getStatus, newRoomStatus)
                .set(DormRoom::getUpdatedAt, now)
                .eq(DormRoom::getId, room.getId())
                .eq(DormRoom::getCompanyId, companyId)
                .eq(DormRoom::getCurrentOccupancy, occupancy)
                .eq(DormRoom::getStatus, room.getStatus()));
        OptimisticLockUtils.checkUpdated(roomRows, "宿舍房间");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(bed),
                DormResidenceSupport.bedSnapshot(bed, DormBaseConstants.BED_STATUS_OCCUPIED),
                reason, operator.getOperatorId());
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_ROOM, room.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.roomSnapshot(room),
                DormResidenceSupport.roomSnapshot(room, newOccupancy, newRoomStatus),
                reason, operator.getOperatorId());

        DormResidentHistory history = new DormResidentHistory();
        history.setCompanyId(companyId);
        history.setAllocationId(current.getId());
        history.setEmployeeId(current.getEmployeeId());
        history.setBuildingId(current.getBuildingId());
        history.setRoomId(current.getRoomId());
        history.setBedId(current.getBedId());
        history.setRelationType(DormResidenceConstants.RELATION_CHECK_IN);
        history.setEffectiveFrom(eventTime);
        history.setEffectiveTo(null);
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);

        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION, current.getId(),
                DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.allocationSnapshot(current),
                DormResidenceSupport.allocationSnapshot(current,
                        DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN),
                reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
                DormResidenceConstants.ACTION_CHECKIN, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    // ------------------------------------------------------------ 终止入住（CHECKED_IN→TERMINATED）

    @Transactional(rollbackFor = Exception.class)
    public void terminate(DormAllocation current, LocalDateTime actualCheckoutAt, String reason,
                          OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime eventTime = actualCheckoutAt == null ? now : actualCheckoutAt;
        Long companyId = current.getCompanyId();
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(current.getStatus())) {
            throw new ServiceException("仅已入住(CHECKED_IN)的入住分配可终止");
        }
        DormRoom room = DormResidenceSupport.lockRoom(roomMapper, companyId, current.getRoomId());
        DormBed bed = DormResidenceSupport.lockBed(bedMapper, companyId, current.getBedId());
        if (!current.getRoomId().equals(bed.getRoomId())) {
            throw new ServiceException("床位与入住分配房间不一致");
        }
        if (!DormBaseConstants.BED_STATUS_OCCUPIED.equals(bed.getStatus())) {
            throw new ServiceException("床位当前状态不是已占用(OCCUPIED)，无法终止入住");
        }
        int capacity = room.getCapacity() == null ? 0 : room.getCapacity();
        int occupancy = room.getCurrentOccupancy() == null ? 0 : room.getCurrentOccupancy();
        if (occupancy <= 0) {
            throw new ServiceException("房间在住人数为 0，无法终止入住");
        }
        int newOccupancy = occupancy - 1;
        String newRoomStatus = DormResidenceSupport.resolveRoomStatusAfterOccupancy(room.getStatus(),
                newOccupancy, capacity);
        int rows = allocationMapper.update(null, Wrappers.<DormAllocation>lambdaUpdate()
                .set(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_TERMINATED)
                .set(DormAllocation::getActualCheckoutAt, eventTime)
                .set(DormAllocation::getUpdatedAt, now)
                .eq(DormAllocation::getId, current.getId())
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        int bedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, bed.getId())
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_OCCUPIED));
        OptimisticLockUtils.checkUpdated(bedRows, "宿舍床位");
        int roomRows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                .set(DormRoom::getCurrentOccupancy, newOccupancy)
                .set(DormRoom::getStatus, newRoomStatus)
                .set(DormRoom::getUpdatedAt, now)
                .eq(DormRoom::getId, room.getId())
                .eq(DormRoom::getCompanyId, companyId)
                .eq(DormRoom::getCurrentOccupancy, occupancy)
                .eq(DormRoom::getStatus, room.getStatus()));
        OptimisticLockUtils.checkUpdated(roomRows, "宿舍房间");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(bed),
                DormResidenceSupport.bedSnapshot(bed, DormBaseConstants.BED_STATUS_AVAILABLE),
                reason, operator.getOperatorId());
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_ROOM, room.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.roomSnapshot(room),
                DormResidenceSupport.roomSnapshot(room, newOccupancy, newRoomStatus),
                reason, operator.getOperatorId());

        int ended = historyMapper.update(null, Wrappers.<DormResidentHistory>lambdaUpdate()
                .set(DormResidentHistory::getEffectiveTo, eventTime)
                .eq(DormResidentHistory::getCompanyId, companyId)
                .eq(DormResidentHistory::getAllocationId, current.getId())
                .isNull(DormResidentHistory::getEffectiveTo));
        if (ended <= 0) {
            throw new ServiceException("当前入住关系历史不存在或已结束，无法终止入住");
        }
        DormResidentHistory history = new DormResidentHistory();
        history.setCompanyId(companyId);
        history.setAllocationId(current.getId());
        history.setEmployeeId(current.getEmployeeId());
        history.setBuildingId(current.getBuildingId());
        history.setRoomId(current.getRoomId());
        history.setBedId(current.getBedId());
        history.setRelationType(DormResidenceConstants.RELATION_CHECK_OUT);
        history.setEffectiveFrom(eventTime);
        history.setEffectiveTo(eventTime);
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);

        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION, current.getId(),
                DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.allocationSnapshot(current),
                DormResidenceSupport.allocationSnapshot(current,
                        DormResidenceConstants.ALLOCATION_STATUS_TERMINATED),
                reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.ALLOCATION_STATUS_TERMINATED,
                DormResidenceConstants.ACTION_TERMINATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }
}
