package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.dto.DormCheckoutActionRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckoutApplicationMapper;
import com.bory.gad.dorm.residence.service.IDormCheckoutService;
import com.bory.gad.dorm.residence.vo.DormCheckoutVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 退宿编排：草稿可编辑，提交后人工确认（仅 APPROVED/REJECTED），CONFIRMED 且满足退宿闭环守卫
 * （钥匙已还、门禁卡已还、个人物品已清空、房间检查 PASSED/WAIVED）后方可完成退宿。
 */
@Service
public class DormCheckoutServiceImpl implements IDormCheckoutService {

    private static final String BIZ = DormResidenceConstants.BIZ_CHECKOUT;

    private final DormCheckoutTxService txService;

    private final DormCheckoutApplicationMapper checkoutMapper;

    private final DormAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;


    public DormCheckoutServiceImpl(DormCheckoutTxService txService,
                                   DormCheckoutApplicationMapper checkoutMapper,
                                   DormAllocationMapper allocationMapper,
                                   IdempotencyGuard idempotencyGuard) {
        this.txService = txService;
        this.checkoutMapper = checkoutMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public IPage<DormCheckoutVO> page(DormCheckoutQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormCheckoutApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormCheckoutApplication>lambdaQuery()
                .eq(query.getAllocationId() != null, DormCheckoutApplication::getAllocationId,
                        query.getAllocationId())
                .eq(query.getEmployeeId() != null, DormCheckoutApplication::getEmployeeId,
                        query.getEmployeeId())
                .eq(StringUtils.hasText(query.getStatus()), DormCheckoutApplication::getStatus,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormResidenceConstants.CHECKOUT_STATUSES, "退宿状态"))
                .eq(StringUtils.hasText(query.getRoomInspectionStatus()),
                        DormCheckoutApplication::getRoomInspectionStatus,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getRoomInspectionStatus(),
                                DormResidenceConstants.ROOM_INSPECTION_STATUSES, "房间检查状态"))
                .orderByDesc(DormCheckoutApplication::getCreatedAt)
                .orderByDesc(DormCheckoutApplication::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormCheckoutApplication::getCheckoutNo, query.getKeyword().trim());
        }
        IPage<DormCheckoutApplication> source = checkoutMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormCheckoutVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormCheckoutApplication> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormCheckoutVO detail( Long id) {
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        return toVO(requireAccessible( checkoutId));
    }

    @Override
    public String create(DormCheckoutUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        DormResidenceSupport.rejectManualNumber(request.getCheckoutNo(), "退宿申请编号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_CREATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_CREATE, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormAllocation allocation = allocationMapper.selectById(fields.allocationId);
        if (allocation == null) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(allocation.getStatus())) {
            throw new ServiceException("入住分配不是已入住(CHECKED_IN)状态，不能创建退宿申请");
        }
        if (fields.employeeId != null && !fields.employeeId.equals(allocation.getEmployeeId())) {
            throw new ServiceException("退宿员工与入住分配不一致");
        }
        Long active = checkoutMapper.selectCount(Wrappers.<DormCheckoutApplication>lambdaQuery()
                .eq(DormCheckoutApplication::getAllocationId, allocation.getId())
                .in(DormCheckoutApplication::getStatus, DormResidenceConstants.CHECKOUT_ACTIVE_STATUSES));
        if (active != null && active > 0L) {
            throw new ServiceException("入住分配已存在进行中的退宿申请");
        }
        DormCheckoutApplication checkout = new DormCheckoutApplication();
        checkout.setAllocationId(allocation.getId());
        checkout.setEmployeeId(allocation.getEmployeeId());
        checkout.setPlannedCheckoutAt(fields.plannedCheckoutAt);
        checkout.setCheckoutReason(fields.checkoutReason);
        checkout.setKeyReturned(fields.keyReturned);
        checkout.setCardReturned(fields.cardReturned);
        checkout.setBelongingsRemoved(fields.belongingsRemoved);
        checkout.setRoomInspectionStatus(fields.roomInspectionStatus);
        checkout.setDamageDescription(fields.damageDescription);
        checkout.setDeductionAmount(fields.deductionAmount);
        Long id = txService.create(checkout, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormCheckoutUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        DormResidenceSupport.rejectManualNumber(request.getCheckoutNo(), "退宿申请编号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_UPDATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_UPDATE, checkoutId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutApplication current = requireAccessible( checkoutId);
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可修改");
        }
        if (!fields.allocationId.equals(current.getAllocationId())) {
            throw new ServiceException("退宿申请入住分配不允许修改");
        }
        if (fields.employeeId != null && !fields.employeeId.equals(current.getEmployeeId())) {
            throw new ServiceException("退宿申请员工不允许修改");
        }
        DormCheckoutApplication patch = DormResidenceSupport.copyCheckout(current);
        patch.setPlannedCheckoutAt(fields.plannedCheckoutAt);
        patch.setCheckoutReason(fields.checkoutReason);
        patch.setKeyReturned(fields.keyReturned);
        patch.setCardReturned(fields.cardReturned);
        patch.setBelongingsRemoved(fields.belongingsRemoved);
        patch.setRoomInspectionStatus(fields.roomInspectionStatus);
        patch.setDamageDescription(fields.damageDescription);
        patch.setDeductionAmount(fields.deductionAmount);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void submit( Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_SUBMIT_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_SUBMIT, DormResidenceSupport.str(checkoutId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutApplication current = requireAccessible( checkoutId);
        if (!DormResidenceConstants.canTransitCheckout(current.getStatus(),
                DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED)) {
            throw new ServiceException("当前状态不允许提交退宿申请");
        }
        txService.submit(current, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm( Long id, DormCheckoutConfirmRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        String confirmResult = DormResidenceSupport.normalizeRequired(
                DormResidenceSupport.firstNonBlank(request.getConfirmResult(), request.getReviewResult()),
                DormResidenceConstants.CHECKOUT_CONFIRM_RESULTS, "确认结果");
        String confirmComment = ValueFormats.trimToNull(
                DormResidenceSupport.firstNonBlank(request.getConfirmComment(), request.getReviewComment()),
                DormResidenceConstants.COMMENT_MAX_LEN, "确认备注");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_CONFIRM_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CONFIRM, DormResidenceSupport.str(checkoutId),
                confirmResult, confirmComment));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutApplication current = requireAccessible( checkoutId);
        if (!DormResidenceConstants.CHECKOUT_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的退宿申请可确认");
        }
        txService.confirm(current, confirmResult, confirmComment, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel( Long id, DormCheckoutActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_CHECKOUT_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CANCEL, DormResidenceSupport.str(checkoutId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutApplication current = requireAccessible( checkoutId);
        if (!DormResidenceConstants.canTransitCheckout(current.getStatus(),
                DormResidenceConstants.CHECKOUT_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消退宿申请");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete( Long id, DormCheckoutActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long checkoutId = ValueFormats.requireId(id, "退宿申请ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_CHECKOUT_COMPLETE_REASON);
        LocalDateTime actualCheckoutAt = request.getActualCheckoutAt();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_COMPLETE, DormResidenceSupport.str(checkoutId),
                DormResidenceSupport.dateTime(actualCheckoutAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckoutApplication current = requireAccessible( checkoutId);
        if (!DormResidenceConstants.CHECKOUT_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)的退宿申请可完成退宿");
        }
        DormResidenceSupport.assertCheckoutClosable(current);
        txService.complete(current, actualCheckoutAt, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormCheckoutApplication requireAccessible( Long checkoutId) {
        DormCheckoutApplication checkout = checkoutMapper.selectById(checkoutId);
        if (checkout == null) {
            throw new ServiceException("退宿申请不存在或无权访问");
        }
        return checkout;
    }

    private static Fields normalizeFields(DormCheckoutUpsertRequest request) {
        Fields fields = new Fields();
        fields.allocationId = ValueFormats.requireId(request.getAllocationId(), "入住分配ID");
        DormResidenceSupport.checkOptionalId(request.getEmployeeId(), "员工ID");
        fields.employeeId = request.getEmployeeId();
        fields.plannedCheckoutAt = request.getPlannedCheckoutAt();
        fields.checkoutReason = ValueFormats.trimToNull(request.getCheckoutReason(),
                DormResidenceConstants.REASON_MAX_LEN, "退宿原因");
        fields.keyReturned = DormResidenceSupport.flag(request.getKeyReturned(),
                DormResidenceConstants.FLAG_NO, "归还钥匙标识");
        fields.cardReturned = DormResidenceSupport.flag(request.getCardReturned(),
                DormResidenceConstants.FLAG_NO, "归还门禁卡标识");
        fields.belongingsRemoved = DormResidenceSupport.flag(request.getBelongingsRemoved(),
                DormResidenceConstants.FLAG_NO, "清空个人物品标识");
        String inspection = DormResidenceSupport.normalizeOptionalOrNull(request.getRoomInspectionStatus(),
                DormResidenceConstants.ROOM_INSPECTION_STATUSES, "房间检查状态");
        fields.roomInspectionStatus = inspection == null
                ? DormResidenceConstants.INSPECTION_PENDING : inspection;
        fields.damageDescription = ValueFormats.trimToNull(request.getDamageDescription(),
                DormResidenceConstants.DAMAGE_DESCRIPTION_MAX_LEN, "损坏说明");
        fields.deductionAmount = DormResidenceSupport.optionalNotNegative(request.getDeductionAmount(),
                "扣款金额");
        return fields;
    }

    private static String fingerprint(String action, Long checkoutId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action,
                DormResidenceSupport.str(checkoutId), DormResidenceSupport.str(fields.allocationId),
                DormResidenceSupport.str(fields.employeeId),
                DormResidenceSupport.dateTime(fields.plannedCheckoutAt), fields.checkoutReason,
                DormResidenceSupport.str(fields.keyReturned), DormResidenceSupport.str(fields.cardReturned),
                DormResidenceSupport.str(fields.belongingsRemoved), fields.roomInspectionStatus,
                fields.damageDescription, DormResidenceSupport.decimal(fields.deductionAmount), reason));
    }

    private DormCheckoutVO toVO(DormCheckoutApplication checkout) {
        DormCheckoutVO vo = new DormCheckoutVO();
        vo.setId(ValueFormats.id(checkout.getId()));
        vo.setCheckoutNo(checkout.getCheckoutNo());
        vo.setAllocationId(ValueFormats.id(checkout.getAllocationId()));
        vo.setEmployeeId(ValueFormats.id(checkout.getEmployeeId()));
        vo.setPlannedCheckoutAt(ValueFormats.dateTime(checkout.getPlannedCheckoutAt()));
        vo.setCheckoutReason(checkout.getCheckoutReason());
        vo.setKeyReturned(checkout.getKeyReturned());
        vo.setCardReturned(checkout.getCardReturned());
        vo.setBelongingsRemoved(checkout.getBelongingsRemoved());
        vo.setRoomInspectionStatus(checkout.getRoomInspectionStatus());
        vo.setDamageDescription(checkout.getDamageDescription());
        vo.setDeductionAmount(DormResidenceSupport.decimal(checkout.getDeductionAmount()));
        vo.setStatus(checkout.getStatus());
        vo.setConfirmedBy(ValueFormats.id(checkout.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(checkout.getConfirmedAt()));
        vo.setConfirmComment(checkout.getConfirmComment());
        vo.setActualCheckoutAt(ValueFormats.dateTime(checkout.getActualCheckoutAt()));
        vo.setCreatedBy(ValueFormats.id(checkout.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(checkout.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(checkout.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long allocationId;
        private Long employeeId;
        private LocalDateTime plannedCheckoutAt;
        private String checkoutReason;
        private Integer keyReturned;
        private Integer cardReturned;
        private Integer belongingsRemoved;
        private String roomInspectionStatus;
        private String damageDescription;
        private BigDecimal deductionAmount;
    }
}
