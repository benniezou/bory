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
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckoutApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 退宿写事务。
 *
 * <p>完成退宿的闭环守卫：钥匙已还、门禁卡已还、个人物品已清空、房间检查 PASSED/WAIVED；
 * 服务层与事务内各校验一次。锁序固定为：房间 → 床位 → 入住分配行锁（SELECT ... FOR UPDATE）。
 * 完成后退宿单 CONFIRMED→COMPLETED（写 actual_checkout_at）、入住分配 CHECKED_IN→CHECKED_OUT、
 * 床位 OCCUPIED→AVAILABLE、房间在住人数 -1 并同步状态、结束当前有效关系历史并追加
 * CHECK_OUT 记录（生效区间为闭合区间 effective_from = effective_to = 退宿时间）。
 */
@Service
public class DormCheckoutTxService {

    private static final String BIZ = DormResidenceConstants.BIZ_CHECKOUT;

    private static final String LABEL = "退宿申请";

    private final DormCheckoutApplicationMapper checkoutMapper;

    private final DormAllocationMapper allocationMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final DormResidentHistoryMapper historyMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormCheckoutTxService(DormCheckoutApplicationMapper checkoutMapper,
                                 DormAllocationMapper allocationMapper,
                                 DormRoomMapper roomMapper,
                                 DormBedMapper bedMapper,
                                 DormResidentHistoryMapper historyMapper,
                                 IDormMasterHistoryService masterHistoryService,
                                 IDormBusinessHistoryService businessHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard,
                                 BusinessNumberGenerator numberGenerator) {
        this.checkoutMapper = checkoutMapper;
        this.allocationMapper = allocationMapper;
        this.roomMapper = roomMapper;
        this.bedMapper = bedMapper;
        this.historyMapper = historyMapper;
        this.masterHistoryService = masterHistoryService;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormCheckoutApplication checkout, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        checkout.setCheckoutNo(numberGenerator.next(DormResidenceConstants.NUMBER_CHECKOUT, null));
        checkout.setStatus(DormResidenceConstants.CHECKOUT_STATUS_DRAFT);
        checkout.setCreatedBy(operator.getOperatorId());
        checkout.setCreatedAt(now);
        checkout.setUpdatedAt(now);
        try {
            checkoutMapper.insert(checkout);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("退宿申请编号已存在");
        }
        businessHistoryService.record(checkout.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                checkout.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormResidenceSupport.checkoutSnapshot(checkout), reason, operator.getOperatorId());
        auditTrail.logStatus(checkout.getCompanyId(), BIZ, checkout.getId(), StatusLog.DIM_BUSINESS,
                null, DormResidenceConstants.CHECKOUT_STATUS_DRAFT,
                DormResidenceConstants.ACTION_CREATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, checkout.getId(),
                checkout.getCompanyId(), operator.getOperatorId());
        return checkout.getId();
    }

    // ------------------------------------------------------------ 编辑（仅草稿）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormCheckoutApplication current, DormCheckoutApplication patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可修改");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = checkoutMapper.update(null, Wrappers.<DormCheckoutApplication>lambdaUpdate()
                .set(DormCheckoutApplication::getPlannedCheckoutAt, patch.getPlannedCheckoutAt())
                .set(DormCheckoutApplication::getCheckoutReason, patch.getCheckoutReason())
                .set(DormCheckoutApplication::getKeyReturned, patch.getKeyReturned())
                .set(DormCheckoutApplication::getCardReturned, patch.getCardReturned())
                .set(DormCheckoutApplication::getBelongingsRemoved, patch.getBelongingsRemoved())
                .set(DormCheckoutApplication::getRoomInspectionStatus, patch.getRoomInspectionStatus())
                .set(DormCheckoutApplication::getDamageDescription, patch.getDamageDescription())
                .set(DormCheckoutApplication::getDeductionAmount, patch.getDeductionAmount())
                .set(DormCheckoutApplication::getUpdatedAt, now)
                .eq(DormCheckoutApplication::getId, current.getId())
                .eq(DormCheckoutApplication::getCompanyId, current.getCompanyId())
                .eq(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.checkoutSnapshot(current),
                DormResidenceSupport.checkoutSnapshot(patch, current.getStatus(), null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormResidenceConstants.ACTION_UPDATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交

    @Transactional(rollbackFor = Exception.class)
    public void submit(DormCheckoutApplication current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = checkoutMapper.update(null, Wrappers.<DormCheckoutApplication>lambdaUpdate()
                .set(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED)
                .set(DormCheckoutApplication::getUpdatedAt, now)
                .eq(DormCheckoutApplication::getId, current.getId())
                .eq(DormCheckoutApplication::getCompanyId, current.getCompanyId())
                .eq(DormCheckoutApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.checkoutSnapshot(current),
                DormResidenceSupport.checkoutSnapshot(current,
                        DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED,
                DormResidenceConstants.ACTION_SUBMIT, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（人工审核，仅 APPROVED/REJECTED）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormCheckoutApplication current, String confirmResult, String confirmComment,
                        String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (!DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的退宿申请可确认");
        }
        if (!DormResidenceConstants.CHECKOUT_CONFIRM_RESULTS.contains(confirmResult)) {
            throw new ServiceException("确认结果不正确：" + confirmResult);
        }
        String nextStatus = DormResidenceConstants.REVIEW_RESULT_APPROVED.equals(confirmResult)
                ? DormResidenceConstants.CHECKOUT_STATUS_CONFIRMED
                : DormResidenceConstants.CHECKOUT_STATUS_REJECTED;
        int rows = checkoutMapper.update(null, Wrappers.<DormCheckoutApplication>lambdaUpdate()
                .set(DormCheckoutApplication::getStatus, nextStatus)
                .set(DormCheckoutApplication::getConfirmedBy, operator.getOperatorId())
                .set(DormCheckoutApplication::getConfirmedAt, now)
                .set(DormCheckoutApplication::getConfirmComment, confirmComment)
                .set(DormCheckoutApplication::getUpdatedAt, now)
                .eq(DormCheckoutApplication::getId, current.getId())
                .eq(DormCheckoutApplication::getCompanyId, current.getCompanyId())
                .eq(DormCheckoutApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormResidenceSupport.checkoutSnapshot(current),
                DormResidenceSupport.checkoutSnapshot(current, nextStatus, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), nextStatus, DormResidenceConstants.ACTION_CONFIRM, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormCheckoutApplication current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (!DormResidenceConstants.canTransitCheckout(current.getStatus(),
                DormResidenceConstants.CHECKOUT_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消退宿申请");
        }
        int rows = checkoutMapper.update(null, Wrappers.<DormCheckoutApplication>lambdaUpdate()
                .set(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_STATUS_CANCELLED)
                .set(DormCheckoutApplication::getUpdatedAt, now)
                .eq(DormCheckoutApplication::getId, current.getId())
                .eq(DormCheckoutApplication::getCompanyId, current.getCompanyId())
                .eq(DormCheckoutApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormResidenceSupport.checkoutSnapshot(current),
                DormResidenceSupport.checkoutSnapshot(current,
                        DormResidenceConstants.CHECKOUT_STATUS_CANCELLED, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.CHECKOUT_STATUS_CANCELLED,
                DormResidenceConstants.ACTION_CANCEL, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成退宿（CONFIRMED→COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormCheckoutApplication current, LocalDateTime actualCheckoutAt, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime eventTime = actualCheckoutAt == null ? now : actualCheckoutAt;
        Long companyId = current.getCompanyId();
        if (!DormResidenceConstants.CHECKOUT_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)的退宿申请可完成退宿");
        }
        // 事务内再次校验退宿闭环守卫
        DormResidenceSupport.assertCheckoutClosable(current);

        DormAllocation allocation = allocationMapper.selectById(current.getAllocationId());
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        // 锁序：房间 → 床位 → 入住分配行锁
        DormRoom room = DormResidenceSupport.lockRoom(roomMapper, companyId, allocation.getRoomId());
        DormBed bed = DormResidenceSupport.lockBed(bedMapper, companyId, allocation.getBedId());
        DormAllocation lockedAllocation = allocationMapper.lockById(allocation.getId());
        if (lockedAllocation == null || !companyId.equals(lockedAllocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(lockedAllocation.getStatus())) {
            throw new ServiceException("入住分配不是已入住(CHECKED_IN)状态，无法完成退宿");
        }
        if (!lockedAllocation.getEmployeeId().equals(current.getEmployeeId())) {
            throw new ServiceException("退宿员工与入住分配不一致");
        }
        if (!room.getId().equals(lockedAllocation.getRoomId())
                || !bed.getId().equals(lockedAllocation.getBedId())) {
            throw new ServiceException("入住分配当前床位已变更，请刷新后重试");
        }
        if (!room.getId().equals(bed.getRoomId())) {
            throw new ServiceException("床位与房间归属不一致");
        }
        if (!DormBaseConstants.BED_STATUS_OCCUPIED.equals(bed.getStatus())) {
            throw new ServiceException("床位当前状态不是已占用(OCCUPIED)，无法完成退宿");
        }
        int occupancy = room.getCurrentOccupancy() == null ? 0 : room.getCurrentOccupancy();
        if (occupancy <= 0) {
            throw new ServiceException("房间在住人数为 0，无法完成退宿");
        }
        int capacity = room.getCapacity() == null ? 0 : room.getCapacity();
        int newOccupancy = occupancy - 1;
        String newRoomStatus = DormResidenceSupport.resolveRoomStatusAfterOccupancy(
                room.getStatus(), newOccupancy, capacity);

        // 1. 退宿单 CAS 完成
        int rows = checkoutMapper.update(null, Wrappers.<DormCheckoutApplication>lambdaUpdate()
                .set(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_STATUS_COMPLETED)
                .set(DormCheckoutApplication::getActualCheckoutAt, eventTime)
                .set(DormCheckoutApplication::getUpdatedAt, now)
                .eq(DormCheckoutApplication::getId, current.getId())
                .eq(DormCheckoutApplication::getCompanyId, companyId)
                .eq(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        // 2. 入住分配 CAS 退宿 CHECKED_IN→CHECKED_OUT
        int allocationRows = allocationMapper.update(null, Wrappers.<DormAllocation>lambdaUpdate()
                .set(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_OUT)
                .set(DormAllocation::getActualCheckoutAt, eventTime)
                .set(DormAllocation::getUpdatedAt, now)
                .eq(DormAllocation::getId, lockedAllocation.getId())
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));
        OptimisticLockUtils.checkUpdated(allocationRows, "入住分配");
        // 3. 床位释放 OCCUPIED→AVAILABLE
        int bedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, bed.getId())
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_OCCUPIED));
        OptimisticLockUtils.checkUpdated(bedRows, "宿舍床位");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(bed),
                DormResidenceSupport.bedSnapshot(bed, DormBaseConstants.BED_STATUS_AVAILABLE),
                reason, operator.getOperatorId());
        // 4. 房间在住人数 -1 并同步状态
        int roomRows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                .set(DormRoom::getCurrentOccupancy, newOccupancy)
                .set(DormRoom::getStatus, newRoomStatus)
                .set(DormRoom::getUpdatedAt, now)
                .eq(DormRoom::getId, room.getId())
                .eq(DormRoom::getCompanyId, companyId)
                .eq(DormRoom::getCurrentOccupancy, occupancy)
                .eq(DormRoom::getStatus, room.getStatus()));
        OptimisticLockUtils.checkUpdated(roomRows, "宿舍房间");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_ROOM, room.getId(),
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.roomSnapshot(room),
                DormResidenceSupport.roomSnapshot(room, newOccupancy, newRoomStatus),
                reason, operator.getOperatorId());
        // 5. 关系历史：结束旧记录，追加闭合的 CHECK_OUT 记录
        int ended = historyMapper.update(null, Wrappers.<DormResidentHistory>lambdaUpdate()
                .set(DormResidentHistory::getEffectiveTo, eventTime)
                .eq(DormResidentHistory::getCompanyId, companyId)
                .eq(DormResidentHistory::getAllocationId, lockedAllocation.getId())
                .isNull(DormResidentHistory::getEffectiveTo));
        if (ended <= 0) {
            throw new ServiceException("当前入住关系历史不存在或已结束，无法完成退宿");
        }
        DormResidentHistory history = new DormResidentHistory();
        history.setCompanyId(companyId);
        history.setAllocationId(lockedAllocation.getId());
        history.setEmployeeId(lockedAllocation.getEmployeeId());
        history.setBuildingId(lockedAllocation.getBuildingId());
        history.setRoomId(lockedAllocation.getRoomId());
        history.setBedId(lockedAllocation.getBedId());
        history.setRelationType(DormResidenceConstants.RELATION_CHECK_OUT);
        history.setEffectiveFrom(eventTime);
        history.setEffectiveTo(eventTime);
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);

        // 6. 业务历史与状态审计
        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_CHECKOUT, current.getId(),
                DormBaseConstants.BIZ_CHANGE_COMPLETE,
                DormResidenceSupport.checkoutSnapshot(current),
                DormResidenceSupport.checkoutSnapshot(current,
                        DormResidenceConstants.CHECKOUT_STATUS_COMPLETED, eventTime),
                reason, operator.getOperatorId());
        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION,
                lockedAllocation.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.allocationSnapshot(lockedAllocation),
                DormResidenceSupport.allocationSnapshot(lockedAllocation,
                        DormResidenceConstants.ALLOCATION_STATUS_CHECKED_OUT),
                reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.CHECKOUT_STATUS_COMPLETED,
                DormResidenceConstants.ACTION_COMPLETE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(companyId, DormResidenceConstants.BIZ_ALLOCATION, lockedAllocation.getId(),
                StatusLog.DIM_BUSINESS, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
                DormResidenceConstants.ALLOCATION_STATUS_CHECKED_OUT,
                DormResidenceConstants.ACTION_COMPLETE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }
}
