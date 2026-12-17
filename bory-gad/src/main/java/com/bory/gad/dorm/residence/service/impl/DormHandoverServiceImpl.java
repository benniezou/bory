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
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.dto.DormHandoverConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverCreateRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverQuery;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckinHandoverMapper;
import com.bory.gad.dorm.residence.service.IDormHandoverService;
import com.bory.gad.dorm.residence.vo.DormHandoverVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 入住交接编排：仅已入住(CHECKED_IN)的入住分配可创建交接；交接单号系统生成；
 * 员工确认仅允许一次（校验与 CAS 双重保证），接收人默认当前操作人。
 */
@Service
public class DormHandoverServiceImpl implements IDormHandoverService {

    private static final String BIZ = DormResidenceConstants.BIZ_HANDOVER;

    private final DormHandoverTxService txService;

    private final DormCheckinHandoverMapper handoverMapper;

    private final DormAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormHandoverServiceImpl(DormHandoverTxService txService,
                                   DormCheckinHandoverMapper handoverMapper,
                                   DormAllocationMapper allocationMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.handoverMapper = handoverMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormHandoverVO> page(DormHandoverQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormCheckinHandover> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormCheckinHandover>lambdaQuery()
                .eq(DormCheckinHandover::getCompanyId, companyId)
                .eq(query.getAllocationId() != null, DormCheckinHandover::getAllocationId,
                        query.getAllocationId())
                .eq(query.getEmployeeId() != null, DormCheckinHandover::getEmployeeId, query.getEmployeeId())
                .eq(query.getEmployeeConfirmed() != null, DormCheckinHandover::getEmployeeConfirmed,
                        DormResidenceSupport.flag(query.getEmployeeConfirmed(), null, "员工确认标识"))
                .orderByDesc(DormCheckinHandover::getCreatedAt)
                .orderByDesc(DormCheckinHandover::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormCheckinHandover::getHandoverNo, query.getKeyword().trim());
        }
        IPage<DormCheckinHandover> source = handoverMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormHandoverVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormCheckinHandover> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormHandoverVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long handoverId = ValueFormats.requireId(id, "入住交接ID");
        return toVO(requireAccessible(resolvedCompanyId, handoverId));
    }

    @Override
    public String create(DormHandoverCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormResidenceSupport.rejectManualNumber(request.getHandoverNo(), "入住交接编号");
        Long allocationId = ValueFormats.requireId(request.getAllocationId(), "入住分配ID");
        DormResidenceSupport.checkOptionalId(request.getEmployeeId(), "员工ID");
        int keyCount = DormResidenceSupport.integerNotNegative(request.getKeyCount(), 0, "钥匙数量");
        int cardCount = DormResidenceSupport.integerNotNegative(request.getCardCount(), 0, "门禁卡数量");
        String facilitySnapshot = DormResidenceSupport.normalizeJsonOrNull(request.getFacilitySnapshot(),
                "设施设备快照");
        String roomCondition = ValueFormats.trimToNull(request.getRoomCondition(),
                DormResidenceConstants.ROOM_CONDITION_MAX_LEN, "房间状况");
        String remark = ValueFormats.trimToNull(request.getRemark(),
                DormResidenceConstants.REMARK_MAX_LEN, "备注");
        LocalDateTime handoverAt = request.getHandoverAt() == null ? LocalDateTime.now()
                : request.getHandoverAt();
        String reason = DormResidenceConstants.DEFAULT_HANDOVER_CREATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CREATE,
                DormResidenceSupport.str(companyId), DormResidenceSupport.str(allocationId),
                DormResidenceSupport.str(request.getEmployeeId()), DormResidenceSupport.dateTime(handoverAt),
                DormResidenceSupport.str(keyCount), DormResidenceSupport.str(cardCount), facilitySnapshot,
                roomCondition, remark, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(allocation.getStatus())) {
            throw new ServiceException("入住分配不是已入住(CHECKED_IN)状态，不能创建入住交接");
        }
        if (request.getEmployeeId() != null && !request.getEmployeeId().equals(allocation.getEmployeeId())) {
            throw new ServiceException("交接员工与入住分配不一致");
        }
        DormCheckinHandover handover = new DormCheckinHandover();
        handover.setCompanyId(companyId);
        handover.setAllocationId(allocationId);
        handover.setEmployeeId(allocation.getEmployeeId());
        handover.setHandoverAt(handoverAt);
        handover.setKeyCount(keyCount);
        handover.setCardCount(cardCount);
        handover.setFacilitySnapshot(facilitySnapshot);
        handover.setRoomCondition(roomCondition);
        handover.setRemark(remark);
        Long id = txService.create(handover, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void confirm(Long companyId, Long id, DormHandoverConfirmRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long handoverId = ValueFormats.requireId(id, "入住交接ID");
        DormResidenceSupport.checkOptionalId(request.getReceivedBy(), "接收人ID");
        String remark = ValueFormats.trimToNull(request.getRemark(),
                DormResidenceConstants.REMARK_MAX_LEN, "备注");
        String reason = DormResidenceConstants.DEFAULT_HANDOVER_CONFIRM_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CONFIRM,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(handoverId),
                DormResidenceSupport.str(request.getReceivedBy()), remark, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCheckinHandover current = requireAccessible(resolvedCompanyId, handoverId);
        if (DormResidenceConstants.FLAG_YES.equals(current.getEmployeeConfirmed())) {
            throw new ServiceException("入住交接已确认，不允许重复确认");
        }
        txService.confirm(current, request.getReceivedBy(), reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormCheckinHandover requireAccessible(Long companyId, Long handoverId) {
        DormCheckinHandover handover = handoverMapper.selectById(handoverId);
        if (handover == null || !companyId.equals(handover.getCompanyId())) {
            throw new ServiceException("入住交接不存在或无权访问");
        }
        return handover;
    }

    private DormHandoverVO toVO(DormCheckinHandover handover) {
        DormHandoverVO vo = new DormHandoverVO();
        vo.setId(ValueFormats.id(handover.getId()));
        vo.setCompanyId(ValueFormats.id(handover.getCompanyId()));
        vo.setHandoverNo(handover.getHandoverNo());
        vo.setAllocationId(ValueFormats.id(handover.getAllocationId()));
        vo.setEmployeeId(ValueFormats.id(handover.getEmployeeId()));
        vo.setHandoverAt(ValueFormats.dateTime(handover.getHandoverAt()));
        vo.setKeyCount(handover.getKeyCount());
        vo.setCardCount(handover.getCardCount());
        vo.setFacilitySnapshot(handover.getFacilitySnapshot());
        vo.setRoomCondition(handover.getRoomCondition());
        vo.setEmployeeConfirmed(handover.getEmployeeConfirmed());
        vo.setEmployeeConfirmedAt(ValueFormats.dateTime(handover.getEmployeeConfirmedAt()));
        vo.setHandedOverBy(ValueFormats.id(handover.getHandedOverBy()));
        vo.setReceivedBy(ValueFormats.id(handover.getReceivedBy()));
        vo.setRemark(handover.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(handover.getCreatedAt()));
        return vo;
    }
}
