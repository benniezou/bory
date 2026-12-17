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
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.mapper.DormTransferMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;

/**
 * 调宿写事务。
 *
 * <p>完成调宿的锁序固定为：房间（源/目标按主键升序）→ 床位（源/目标按主键升序）→ 入住分配行锁。
 * 完成后源床位 OCCUPIED→AVAILABLE、目标床位 AVAILABLE→OCCUPIED，源/目标房间在住人数与状态同步
 * （同房间调宿人数不变、不写房间变更历史）；入住分配的房间/床位更新；住宿人员关系历史先结束旧记录
 * （只写 effective_to）再追加 TRANSFER 新记录；源/目标床位与房间均写档案变更历史。
 */
@Service
public class DormTransferTxService {

    private static final String BIZ = DormResidenceConstants.BIZ_TRANSFER;

    private static final String LABEL = "调宿申请";

    private final DormTransferMapper transferMapper;

    private final DormAllocationMapper allocationMapper;

    private final DormApplicationMapper applicationMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final DormResidentHistoryMapper historyMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormTransferTxService(DormTransferMapper transferMapper,
                                 DormAllocationMapper allocationMapper,
                                 DormApplicationMapper applicationMapper,
                                 DormRoomMapper roomMapper,
                                 DormBedMapper bedMapper,
                                 DormResidentHistoryMapper historyMapper,
                                 IDormMasterHistoryService masterHistoryService,
                                 IDormBusinessHistoryService businessHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard,
                                 BusinessNumberGenerator numberGenerator) {
        this.transferMapper = transferMapper;
        this.allocationMapper = allocationMapper;
        this.applicationMapper = applicationMapper;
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
    public Long create(DormTransfer transfer, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        transfer.setTransferNo(numberGenerator.next(DormResidenceConstants.NUMBER_TRANSFER, null));
        transfer.setStatus(DormResidenceConstants.TRANSFER_STATUS_DRAFT);
        transfer.setCreatedBy(operator.getOperatorId());
        transfer.setCreatedAt(now);
        transfer.setUpdatedAt(now);
        try {
            transferMapper.insert(transfer);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("调宿单号已存在");
        }
        businessHistoryService.record(transfer.getCompanyId(), DormBaseConstants.BUSINESS_TRANSFER,
                transfer.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormResidenceSupport.transferSnapshot(transfer), reason, operator.getOperatorId());
        auditTrail.logStatus(transfer.getCompanyId(), BIZ, transfer.getId(), StatusLog.DIM_BUSINESS,
                null, DormResidenceConstants.TRANSFER_STATUS_DRAFT,
                DormResidenceConstants.ACTION_CREATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, transfer.getId(),
                transfer.getCompanyId(), operator.getOperatorId());
        return transfer.getId();
    }

    // ------------------------------------------------------------ 编辑（仅草稿）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormTransfer current, DormTransfer patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        if (!DormResidenceConstants.TRANSFER_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的调宿申请可修改");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = transferMapper.update(null, Wrappers.<DormTransfer>lambdaUpdate()
                .set(DormTransfer::getTargetBuildingId, patch.getTargetBuildingId())
                .set(DormTransfer::getTargetRoomId, patch.getTargetRoomId())
                .set(DormTransfer::getTargetBedId, patch.getTargetBedId())
                .set(DormTransfer::getPlannedTransferAt, patch.getPlannedTransferAt())
                .set(DormTransfer::getTransferReason, patch.getTransferReason())
                .set(DormTransfer::getUpdatedAt, now)
                .eq(DormTransfer::getId, current.getId())
                .eq(DormTransfer::getCompanyId, current.getCompanyId())
                .eq(DormTransfer::getStatus, DormResidenceConstants.TRANSFER_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_TRANSFER,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.transferSnapshot(current),
                DormResidenceSupport.transferSnapshot(patch, current.getStatus(), null, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormResidenceConstants.ACTION_UPDATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交

    @Transactional(rollbackFor = Exception.class)
    public void submit(DormTransfer current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = transferMapper.update(null, Wrappers.<DormTransfer>lambdaUpdate()
                .set(DormTransfer::getStatus, DormResidenceConstants.TRANSFER_STATUS_SUBMITTED)
                .set(DormTransfer::getUpdatedAt, now)
                .eq(DormTransfer::getId, current.getId())
                .eq(DormTransfer::getCompanyId, current.getCompanyId())
                .eq(DormTransfer::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_TRANSFER,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.transferSnapshot(current),
                DormResidenceSupport.transferSnapshot(current,
                        DormResidenceConstants.TRANSFER_STATUS_SUBMITTED, null, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.TRANSFER_STATUS_SUBMITTED,
                DormResidenceConstants.ACTION_SUBMIT, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（人工审核）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormTransfer current, String confirmResult, String confirmComment, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (!DormResidenceConstants.TRANSFER_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的调宿申请可确认");
        }
        String nextStatus = statusForConfirmResult(confirmResult);
        if (nextStatus == null) {
            throw new ServiceException("确认结果不正确：" + confirmResult);
        }
        int rows = transferMapper.update(null, Wrappers.<DormTransfer>lambdaUpdate()
                .set(DormTransfer::getStatus, nextStatus)
                .set(DormTransfer::getConfirmedBy, operator.getOperatorId())
                .set(DormTransfer::getConfirmedAt, now)
                .set(DormTransfer::getConfirmResult, confirmResult)
                .set(DormTransfer::getConfirmComment, confirmComment)
                .set(DormTransfer::getUpdatedAt, now)
                .eq(DormTransfer::getId, current.getId())
                .eq(DormTransfer::getCompanyId, current.getCompanyId())
                .eq(DormTransfer::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_TRANSFER,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormResidenceSupport.transferSnapshot(current),
                DormResidenceSupport.transferSnapshot(current, nextStatus, confirmResult, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), nextStatus, DormResidenceConstants.ACTION_CONFIRM, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormTransfer current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (!DormResidenceConstants.canTransitTransfer(current.getStatus(),
                DormResidenceConstants.TRANSFER_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消调宿申请");
        }
        int rows = transferMapper.update(null, Wrappers.<DormTransfer>lambdaUpdate()
                .set(DormTransfer::getStatus, DormResidenceConstants.TRANSFER_STATUS_CANCELLED)
                .set(DormTransfer::getUpdatedAt, now)
                .eq(DormTransfer::getId, current.getId())
                .eq(DormTransfer::getCompanyId, current.getCompanyId())
                .eq(DormTransfer::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_TRANSFER,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormResidenceSupport.transferSnapshot(current),
                DormResidenceSupport.transferSnapshot(current,
                        DormResidenceConstants.TRANSFER_STATUS_CANCELLED, null, null),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.TRANSFER_STATUS_CANCELLED,
                DormResidenceConstants.ACTION_CANCEL, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成调宿（CONFIRMED→COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormTransfer current, String reason, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long companyId = current.getCompanyId();
        if (!DormResidenceConstants.TRANSFER_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)的调宿申请可完成调宿");
        }
        Long sourceRoomId = current.getSourceRoomId();
        Long targetRoomId = current.getTargetRoomId();
        Long sourceBedId = current.getSourceBedId();
        Long targetBedId = current.getTargetBedId();
        if (sourceBedId.equals(targetBedId)) {
            throw new ServiceException("目标床位不能与源床位相同");
        }
        // 锁序：房间升序 → 床位升序
        Map<Long, DormRoom> rooms = DormResidenceSupport.lockRooms(roomMapper, companyId,
                Arrays.asList(sourceRoomId, targetRoomId));
        Map<Long, DormBed> beds = DormResidenceSupport.lockBeds(bedMapper, companyId,
                Arrays.asList(sourceBedId, targetBedId));
        DormRoom sourceRoom = rooms.get(sourceRoomId);
        DormRoom targetRoom = rooms.get(targetRoomId);
        DormBed sourceBed = beds.get(sourceBedId);
        DormBed targetBed = beds.get(targetBedId);
        boolean sameRoom = sourceRoomId.equals(targetRoomId);

        DormAllocation allocation = allocationMapper.lockById(current.getAllocationId());
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(allocation.getStatus())) {
            throw new ServiceException("入住分配不是已入住(CHECKED_IN)状态，无法完成调宿");
        }
        if (!allocation.getEmployeeId().equals(current.getEmployeeId())) {
            throw new ServiceException("调宿员工与入住分配不一致");
        }
        if (!sourceBedId.equals(allocation.getBedId()) || !sourceRoomId.equals(allocation.getRoomId())) {
            throw new ServiceException("入住分配当前床位已变更，请刷新后重试");
        }
        if (!sourceRoomId.equals(sourceBed.getRoomId()) || !sourceBedId.equals(sourceBed.getId())
                || !sourceBuildingIdMatches(current, sourceBed, sourceRoom)) {
            throw new ServiceException("源床位与调宿申请不一致");
        }
        if (!targetRoomId.equals(targetBed.getRoomId())
                || !current.getTargetBuildingId().equals(targetBed.getBuildingId())
                || !current.getTargetBuildingId().equals(targetRoom.getBuildingId())) {
            throw new ServiceException("目标床位与目标房间/楼栋归属不一致");
        }
        if (!DormBaseConstants.BED_STATUS_OCCUPIED.equals(sourceBed.getStatus())) {
            throw new ServiceException("源床位当前状态不是已占用(OCCUPIED)，无法完成调宿");
        }
        if (!DormBaseConstants.BED_STATUS_AVAILABLE.equals(targetBed.getStatus())) {
            throw new ServiceException("目标床位当前状态不允许调入：" + targetBed.getStatus());
        }
        if (DormResidenceSupport.isRoomBlockedStatus(targetRoom.getStatus())) {
            throw new ServiceException("目标房间当前状态不允许调入：" + targetRoom.getStatus());
        }
        int sourceCapacity = sourceRoom.getCapacity() == null ? 0 : sourceRoom.getCapacity();
        int sourceOccupancy = sourceRoom.getCurrentOccupancy() == null ? 0 : sourceRoom.getCurrentOccupancy();
        if (sourceOccupancy <= 0) {
            throw new ServiceException("源房间在住人数为 0，无法完成调宿");
        }
        if (!sameRoom) {
            if (!DormBaseConstants.ROOM_STATUS_AVAILABLE.equals(targetRoom.getStatus())) {
                throw new ServiceException("目标房间当前状态不允许调入：" + targetRoom.getStatus());
            }
            int targetCapacity = targetRoom.getCapacity() == null ? 0 : targetRoom.getCapacity();
            int targetOccupancy = targetRoom.getCurrentOccupancy() == null ? 0 : targetRoom.getCurrentOccupancy();
            if (targetOccupancy >= targetCapacity) {
                throw new ServiceException("目标房间已满，无法调入");
            }
        }
        String employeeGender = null;
        if (allocation.getApplicationId() != null) {
            DormApplication application = applicationMapper.selectById(allocation.getApplicationId());
            if (application != null && companyId.equals(application.getCompanyId())) {
                employeeGender = application.getGender();
            }
        }
        DormResidenceSupport.assertGenderCompatible(employeeGender, targetRoom.getGenderPolicy());
        Long activeTarget = allocationMapper.selectCount(Wrappers.<DormAllocation>lambdaQuery()
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getBedId, targetBedId)
                .in(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_ACTIVE_STATUSES));
        if (activeTarget != null && activeTarget > 0L) {
            throw new ServiceException("目标床位已存在有效入住分配");
        }

        // 1. 调宿单 CAS 完成
        int rows = transferMapper.update(null, Wrappers.<DormTransfer>lambdaUpdate()
                .set(DormTransfer::getStatus, DormResidenceConstants.TRANSFER_STATUS_COMPLETED)
                .set(DormTransfer::getCompletedAt, now)
                .set(DormTransfer::getUpdatedAt, now)
                .eq(DormTransfer::getId, current.getId())
                .eq(DormTransfer::getCompanyId, companyId)
                .eq(DormTransfer::getStatus, DormResidenceConstants.TRANSFER_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        // 2. 入住分配换房换床 CAS
        int allocationRows = allocationMapper.update(null, Wrappers.<DormAllocation>lambdaUpdate()
                .set(DormAllocation::getBuildingId, current.getTargetBuildingId())
                .set(DormAllocation::getRoomId, targetRoomId)
                .set(DormAllocation::getBedId, targetBedId)
                .set(DormAllocation::getUpdatedAt, now)
                .eq(DormAllocation::getId, allocation.getId())
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));
        OptimisticLockUtils.checkUpdated(allocationRows, "入住分配");
        // 3. 源床位释放 OCCUPIED→AVAILABLE
        int sourceBedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, sourceBedId)
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_OCCUPIED));
        OptimisticLockUtils.checkUpdated(sourceBedRows, "宿舍床位");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, sourceBedId,
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(sourceBed),
                DormResidenceSupport.bedSnapshot(sourceBed, DormBaseConstants.BED_STATUS_AVAILABLE),
                reason, operator.getOperatorId());
        // 4. 目标床位占用 AVAILABLE→OCCUPIED
        int targetBedRows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, DormBaseConstants.BED_STATUS_OCCUPIED)
                .set(DormBed::getUpdatedAt, now)
                .eq(DormBed::getId, targetBedId)
                .eq(DormBed::getCompanyId, companyId)
                .eq(DormBed::getStatus, DormBaseConstants.BED_STATUS_AVAILABLE));
        OptimisticLockUtils.checkUpdated(targetBedRows, "宿舍床位");
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_BED, targetBedId,
                DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.bedSnapshot(targetBed),
                DormResidenceSupport.bedSnapshot(targetBed, DormBaseConstants.BED_STATUS_OCCUPIED),
                reason, operator.getOperatorId());
        // 5. 房间在住人数与状态（同房间调宿不变）
        if (!sameRoom) {
            int newSourceOccupancy = sourceOccupancy - 1;
            String newSourceStatus = DormResidenceSupport.resolveRoomStatusAfterOccupancy(
                    sourceRoom.getStatus(), newSourceOccupancy, sourceCapacity);
            int sourceRoomRows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                    .set(DormRoom::getCurrentOccupancy, newSourceOccupancy)
                    .set(DormRoom::getStatus, newSourceStatus)
                    .set(DormRoom::getUpdatedAt, now)
                    .eq(DormRoom::getId, sourceRoomId)
                    .eq(DormRoom::getCompanyId, companyId)
                    .eq(DormRoom::getCurrentOccupancy, sourceOccupancy)
                    .eq(DormRoom::getStatus, sourceRoom.getStatus()));
            OptimisticLockUtils.checkUpdated(sourceRoomRows, "宿舍房间");
            masterHistoryService.record(companyId, DormBaseConstants.OBJECT_ROOM, sourceRoomId,
                    DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.roomSnapshot(sourceRoom),
                    DormResidenceSupport.roomSnapshot(sourceRoom, newSourceOccupancy, newSourceStatus),
                    reason, operator.getOperatorId());

            int targetCapacity = targetRoom.getCapacity() == null ? 0 : targetRoom.getCapacity();
            int targetOccupancy = targetRoom.getCurrentOccupancy() == null
                    ? 0 : targetRoom.getCurrentOccupancy();
            int newTargetOccupancy = targetOccupancy + 1;
            String newTargetStatus = DormResidenceSupport.resolveRoomStatusAfterOccupancy(
                    targetRoom.getStatus(), newTargetOccupancy, targetCapacity);
            int targetRoomRows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                    .set(DormRoom::getCurrentOccupancy, newTargetOccupancy)
                    .set(DormRoom::getStatus, newTargetStatus)
                    .set(DormRoom::getUpdatedAt, now)
                    .eq(DormRoom::getId, targetRoomId)
                    .eq(DormRoom::getCompanyId, companyId)
                    .eq(DormRoom::getCurrentOccupancy, targetOccupancy)
                    .eq(DormRoom::getStatus, targetRoom.getStatus()));
            OptimisticLockUtils.checkUpdated(targetRoomRows, "宿舍房间");
            masterHistoryService.record(companyId, DormBaseConstants.OBJECT_ROOM, targetRoomId,
                    DormBaseConstants.CHANGE_STATUS, DormResidenceSupport.roomSnapshot(targetRoom),
                    DormResidenceSupport.roomSnapshot(targetRoom, newTargetOccupancy, newTargetStatus),
                    reason, operator.getOperatorId());
        }
        // 6. 关系历史：先结束旧记录，再追加 TRANSFER 新记录（不覆盖旧记录）
        int ended = historyMapper.update(null, Wrappers.<DormResidentHistory>lambdaUpdate()
                .set(DormResidentHistory::getEffectiveTo, now)
                .eq(DormResidentHistory::getCompanyId, companyId)
                .eq(DormResidentHistory::getAllocationId, allocation.getId())
                .isNull(DormResidentHistory::getEffectiveTo));
        if (ended <= 0) {
            throw new ServiceException("当前入住关系历史不存在或已结束，无法完成调宿");
        }
        DormResidentHistory history = new DormResidentHistory();
        history.setCompanyId(companyId);
        history.setAllocationId(allocation.getId());
        history.setEmployeeId(allocation.getEmployeeId());
        history.setBuildingId(current.getTargetBuildingId());
        history.setRoomId(targetRoomId);
        history.setBedId(targetBedId);
        history.setRelationType(DormResidenceConstants.RELATION_TRANSFER);
        history.setEffectiveFrom(now);
        history.setEffectiveTo(null);
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);

        // 7. 业务历史与状态审计
        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_TRANSFER, current.getId(),
                DormBaseConstants.BIZ_CHANGE_COMPLETE,
                DormResidenceSupport.transferSnapshot(current),
                DormResidenceSupport.transferSnapshot(current,
                        DormResidenceConstants.TRANSFER_STATUS_COMPLETED, null, now),
                reason, operator.getOperatorId());
        businessHistoryService.record(companyId, DormBaseConstants.BUSINESS_ALLOCATION, allocation.getId(),
                DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.allocationSnapshot(allocation),
                DormResidenceSupport.allocationSnapshot(allocation,
                        DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
                        current.getTargetBuildingId(), targetRoomId, targetBedId),
                reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.TRANSFER_STATUS_COMPLETED,
                DormResidenceConstants.ACTION_COMPLETE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(companyId, DormResidenceConstants.BIZ_ALLOCATION, allocation.getId(),
                StatusLog.DIM_BUSINESS, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
                DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
                DormResidenceConstants.ACTION_UPDATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    private static boolean sourceBuildingIdMatches(DormTransfer transfer, DormBed sourceBed,
                                                   DormRoom sourceRoom) {
        return transfer.getSourceBuildingId().equals(sourceBed.getBuildingId())
                && transfer.getSourceBuildingId().equals(sourceRoom.getBuildingId());
    }

    private static String statusForConfirmResult(String confirmResult) {
        if (DormResidenceConstants.REVIEW_RESULT_APPROVED.equals(confirmResult)) {
            return DormResidenceConstants.TRANSFER_STATUS_CONFIRMED;
        }
        if (DormResidenceConstants.REVIEW_RESULT_REJECTED.equals(confirmResult)) {
            return DormResidenceConstants.TRANSFER_STATUS_REJECTED;
        }
        if (DormResidenceConstants.REVIEW_RESULT_RETURNED.equals(confirmResult)) {
            return DormResidenceConstants.TRANSFER_STATUS_DRAFT;
        }
        return null;
    }
}
