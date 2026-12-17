package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import com.bory.gad.dorm.residence.dto.DormTransferActionRequest;
import com.bory.gad.dorm.residence.dto.DormTransferConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormTransferQuery;
import com.bory.gad.dorm.residence.dto.DormTransferUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormTransferMapper;
import com.bory.gad.dorm.residence.service.IDormTransferService;
import com.bory.gad.dorm.residence.vo.DormTransferVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 调宿编排：草稿可编辑，提交后人工确认（APPROVED→CONFIRMED / REJECTED→REJECTED / RETURNED→DRAFT），
 * CONFIRMED 可完成或取消。源楼栋/房间/床位与员工来自已入住(CHECKED_IN)的入住分配；
 * 目标房间性别策略与申请人性别受限时在创建/修改/完成阶段均校验。
 */
@Service
public class DormTransferServiceImpl implements IDormTransferService {

    private static final String BIZ = DormResidenceConstants.BIZ_TRANSFER;

    private final DormTransferTxService txService;

    private final DormTransferMapper transferMapper;

    private final DormAllocationMapper allocationMapper;

    private final DormApplicationMapper applicationMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormTransferServiceImpl(DormTransferTxService txService,
                                   DormTransferMapper transferMapper,
                                   DormAllocationMapper allocationMapper,
                                   DormApplicationMapper applicationMapper,
                                   DormRoomMapper roomMapper,
                                   DormBedMapper bedMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.transferMapper = transferMapper;
        this.allocationMapper = allocationMapper;
        this.applicationMapper = applicationMapper;
        this.roomMapper = roomMapper;
        this.bedMapper = bedMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormTransferVO> page(DormTransferQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormTransfer> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormTransfer>lambdaQuery()
                .eq(DormTransfer::getCompanyId, companyId)
                .eq(query.getAllocationId() != null, DormTransfer::getAllocationId,
                        query.getAllocationId())
                .eq(query.getEmployeeId() != null, DormTransfer::getEmployeeId, query.getEmployeeId())
                .eq(StringUtils.hasText(query.getStatus()), DormTransfer::getStatus,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormResidenceConstants.TRANSFER_STATUSES, "调宿状态"))
                .eq(query.getTargetBuildingId() != null, DormTransfer::getTargetBuildingId,
                        query.getTargetBuildingId())
                .orderByDesc(DormTransfer::getCreatedAt)
                .orderByDesc(DormTransfer::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormTransfer::getTransferNo, query.getKeyword().trim());
        }
        IPage<DormTransfer> source = transferMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormTransferVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormTransfer> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormTransferVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        return toVO(requireAccessible(resolvedCompanyId, transferId));
    }

    @Override
    public String create(DormTransferUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormResidenceSupport.rejectManualNumber(request.getTransferNo(), "调宿单号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_CREATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormAllocation allocation = requireCheckedInAllocation(companyId, fields.allocationId,
                "入住分配不存在或无权访问");
        if (fields.employeeId != null && !fields.employeeId.equals(allocation.getEmployeeId())) {
            throw new ServiceException("调宿员工与入住分配不一致");
        }
        if ((fields.sourceBuildingId != null && !fields.sourceBuildingId.equals(allocation.getBuildingId()))
                || (fields.sourceRoomId != null && !fields.sourceRoomId.equals(allocation.getRoomId()))
                || (fields.sourceBedId != null && !fields.sourceBedId.equals(allocation.getBedId()))) {
            throw new ServiceException("调宿源床位与入住分配不一致");
        }
        if (allocation.getBedId().equals(fields.targetBedId)) {
            throw new ServiceException("目标床位不能与源床位相同");
        }
        DormRoom targetRoom = requireTargetRoom(companyId, fields.targetBuildingId, fields.targetRoomId,
                fields.targetBedId);
        assertGenderCompatible(companyId, allocation, targetRoom);

        DormTransfer transfer = new DormTransfer();
        transfer.setCompanyId(companyId);
        transfer.setAllocationId(allocation.getId());
        transfer.setEmployeeId(allocation.getEmployeeId());
        transfer.setSourceBuildingId(allocation.getBuildingId());
        transfer.setSourceRoomId(allocation.getRoomId());
        transfer.setSourceBedId(allocation.getBedId());
        transfer.setTargetBuildingId(fields.targetBuildingId);
        transfer.setTargetRoomId(fields.targetRoomId);
        transfer.setTargetBedId(fields.targetBedId);
        transfer.setPlannedTransferAt(fields.plannedTransferAt);
        transfer.setTransferReason(fields.transferReason);
        Long id = txService.create(transfer, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormTransferUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        DormResidenceSupport.rejectManualNumber(request.getTransferNo(), "调宿单号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_UPDATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_UPDATE, companyId, transferId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormTransfer current = requireAccessible(companyId, transferId);
        if (!DormResidenceConstants.TRANSFER_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的调宿申请可修改");
        }
        if (!fields.allocationId.equals(current.getAllocationId())) {
            throw new ServiceException("调宿申请入住分配不允许修改");
        }
        if (fields.employeeId != null && !fields.employeeId.equals(current.getEmployeeId())) {
            throw new ServiceException("调宿申请员工不允许修改");
        }
        if ((fields.sourceBuildingId != null && !fields.sourceBuildingId.equals(current.getSourceBuildingId()))
                || (fields.sourceRoomId != null && !fields.sourceRoomId.equals(current.getSourceRoomId()))
                || (fields.sourceBedId != null && !fields.sourceBedId.equals(current.getSourceBedId()))) {
            throw new ServiceException("调宿源床位不允许修改");
        }
        if (current.getSourceBedId().equals(fields.targetBedId)) {
            throw new ServiceException("目标床位不能与源床位相同");
        }
        DormAllocation allocation = requireCheckedInAllocation(companyId, current.getAllocationId(),
                "入住分配不存在或无权访问");
        DormRoom targetRoom = requireTargetRoom(companyId, fields.targetBuildingId, fields.targetRoomId,
                fields.targetBedId);
        assertGenderCompatible(companyId, allocation, targetRoom);

        DormTransfer patch = DormResidenceSupport.copyTransfer(current);
        patch.setTargetBuildingId(fields.targetBuildingId);
        patch.setTargetRoomId(fields.targetRoomId);
        patch.setTargetBedId(fields.targetBedId);
        patch.setPlannedTransferAt(fields.plannedTransferAt);
        patch.setTransferReason(fields.transferReason);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_SUBMIT_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_SUBMIT,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(transferId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormTransfer current = requireAccessible(resolvedCompanyId, transferId);
        if (!DormResidenceConstants.canTransitTransfer(current.getStatus(),
                DormResidenceConstants.TRANSFER_STATUS_SUBMITTED)) {
            throw new ServiceException("当前状态不允许提交调宿申请");
        }
        txService.submit(current, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, DormTransferConfirmRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        String confirmResult = DormResidenceSupport.normalizeRequired(
                DormResidenceSupport.firstNonBlank(request.getConfirmResult(), request.getReviewResult()),
                DormResidenceConstants.REVIEW_RESULTS, "确认结果");
        String confirmComment = ValueFormats.trimToNull(
                DormResidenceSupport.firstNonBlank(request.getConfirmComment(), request.getReviewComment()),
                DormResidenceConstants.COMMENT_MAX_LEN, "确认备注");
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_CONFIRM_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CONFIRM,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(transferId),
                confirmResult, confirmComment));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormTransfer current = requireAccessible(resolvedCompanyId, transferId);
        if (!DormResidenceConstants.TRANSFER_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的调宿申请可确认");
        }
        txService.confirm(current, confirmResult, confirmComment, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormTransferActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_TRANSFER_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CANCEL,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(transferId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormTransfer current = requireAccessible(resolvedCompanyId, transferId);
        if (!DormResidenceConstants.canTransitTransfer(current.getStatus(),
                DormResidenceConstants.TRANSFER_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消调宿申请");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, DormTransferActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long transferId = ValueFormats.requireId(id, "调宿申请ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_TRANSFER_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_COMPLETE,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(transferId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormTransfer current = requireAccessible(resolvedCompanyId, transferId);
        if (!DormResidenceConstants.TRANSFER_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)的调宿申请可完成调宿");
        }
        txService.complete(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormTransfer requireAccessible(Long companyId, Long transferId) {
        DormTransfer transfer = transferMapper.selectById(transferId);
        if (transfer == null || !companyId.equals(transfer.getCompanyId())) {
            throw new ServiceException("调宿申请不存在或无权访问");
        }
        return transfer;
    }

    private DormAllocation requireCheckedInAllocation(Long companyId, Long allocationId, String missingMessage) {
        DormAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException(missingMessage);
        }
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(allocation.getStatus())) {
            throw new ServiceException("入住分配不是已入住(CHECKED_IN)状态，不能调宿");
        }
        return allocation;
    }

    private DormRoom requireTargetRoom(Long companyId, Long targetBuildingId, Long targetRoomId,
                                       Long targetBedId) {
        DormRoom room = roomMapper.selectById(targetRoomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("目标房间不存在或无权访问");
        }
        DormBed bed = bedMapper.selectById(targetBedId);
        if (bed == null || !companyId.equals(bed.getCompanyId())) {
            throw new ServiceException("目标床位不存在或无权访问");
        }
        if (!targetRoomId.equals(bed.getRoomId()) || !targetBuildingId.equals(bed.getBuildingId())
                || !targetBuildingId.equals(room.getBuildingId())) {
            throw new ServiceException("目标床位与目标房间/楼栋归属不一致");
        }
        return room;
    }

    private void assertGenderCompatible(Long companyId, DormAllocation allocation, DormRoom targetRoom) {
        String employeeGender = null;
        if (allocation.getApplicationId() != null) {
            DormApplication application = applicationMapper.selectById(allocation.getApplicationId());
            if (application != null && companyId.equals(application.getCompanyId())) {
                employeeGender = application.getGender();
            }
        }
        DormResidenceSupport.assertGenderCompatible(employeeGender, targetRoom.getGenderPolicy());
    }

    private static Fields normalizeFields(DormTransferUpsertRequest request) {
        Fields fields = new Fields();
        fields.allocationId = ValueFormats.requireId(request.getAllocationId(), "入住分配ID");
        DormResidenceSupport.checkOptionalId(request.getEmployeeId(), "员工ID");
        fields.employeeId = request.getEmployeeId();
        DormResidenceSupport.checkOptionalId(request.getSourceBuildingId(), "源楼栋ID");
        fields.sourceBuildingId = request.getSourceBuildingId();
        DormResidenceSupport.checkOptionalId(request.getSourceRoomId(), "源房间ID");
        fields.sourceRoomId = request.getSourceRoomId();
        DormResidenceSupport.checkOptionalId(request.getSourceBedId(), "源床位ID");
        fields.sourceBedId = request.getSourceBedId();
        fields.targetBuildingId = ValueFormats.requireId(request.getTargetBuildingId(), "目标楼栋ID");
        fields.targetRoomId = ValueFormats.requireId(request.getTargetRoomId(), "目标房间ID");
        fields.targetBedId = ValueFormats.requireId(request.getTargetBedId(), "目标床位ID");
        fields.plannedTransferAt = request.getPlannedTransferAt();
        fields.transferReason = ValueFormats.trimToNull(request.getTransferReason(),
                DormResidenceConstants.REASON_MAX_LEN, "调宿原因");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long transferId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormResidenceSupport.str(companyId),
                DormResidenceSupport.str(transferId), DormResidenceSupport.str(fields.allocationId),
                DormResidenceSupport.str(fields.employeeId),
                DormResidenceSupport.str(fields.sourceBuildingId),
                DormResidenceSupport.str(fields.sourceRoomId),
                DormResidenceSupport.str(fields.sourceBedId),
                DormResidenceSupport.str(fields.targetBuildingId),
                DormResidenceSupport.str(fields.targetRoomId),
                DormResidenceSupport.str(fields.targetBedId),
                DormResidenceSupport.dateTime(fields.plannedTransferAt), fields.transferReason, reason));
    }

    private DormTransferVO toVO(DormTransfer transfer) {
        DormTransferVO vo = new DormTransferVO();
        vo.setId(ValueFormats.id(transfer.getId()));
        vo.setCompanyId(ValueFormats.id(transfer.getCompanyId()));
        vo.setTransferNo(transfer.getTransferNo());
        vo.setAllocationId(ValueFormats.id(transfer.getAllocationId()));
        vo.setEmployeeId(ValueFormats.id(transfer.getEmployeeId()));
        vo.setSourceBuildingId(ValueFormats.id(transfer.getSourceBuildingId()));
        vo.setSourceRoomId(ValueFormats.id(transfer.getSourceRoomId()));
        vo.setSourceBedId(ValueFormats.id(transfer.getSourceBedId()));
        vo.setTargetBuildingId(ValueFormats.id(transfer.getTargetBuildingId()));
        vo.setTargetRoomId(ValueFormats.id(transfer.getTargetRoomId()));
        vo.setTargetBedId(ValueFormats.id(transfer.getTargetBedId()));
        vo.setPlannedTransferAt(ValueFormats.dateTime(transfer.getPlannedTransferAt()));
        vo.setTransferReason(transfer.getTransferReason());
        vo.setStatus(transfer.getStatus());
        vo.setConfirmedBy(ValueFormats.id(transfer.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(transfer.getConfirmedAt()));
        vo.setConfirmResult(transfer.getConfirmResult());
        vo.setConfirmComment(transfer.getConfirmComment());
        vo.setCompletedAt(ValueFormats.dateTime(transfer.getCompletedAt()));
        vo.setCreatedBy(ValueFormats.id(transfer.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(transfer.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(transfer.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long allocationId;
        private Long employeeId;
        private Long sourceBuildingId;
        private Long sourceRoomId;
        private Long sourceBedId;
        private Long targetBuildingId;
        private Long targetRoomId;
        private Long targetBedId;
        private LocalDateTime plannedTransferAt;
        private String transferReason;
    }
}
