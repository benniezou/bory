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
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.mapper.DormCheckinHandoverMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 入住交接写事务：交接单号事务内发号、员工确认仅允许一次（CAS 条件 employee_confirmed = 0）。
 *
 * <p>交接属于入住分配下的履约动作：业务历史记入 BUSINESS_ALLOCATION（businessId = allocationId），
 * 状态审计记入 GAD_DORM_HANDOVER（PENDING → CONFIRMED）。
 */
@Service
public class DormHandoverTxService {

    private static final String BIZ = DormResidenceConstants.BIZ_HANDOVER;

    private static final String LABEL = "入住交接";

    private final DormCheckinHandoverMapper handoverMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormHandoverTxService(DormCheckinHandoverMapper handoverMapper,
                                 IDormBusinessHistoryService businessHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard,
                                 BusinessNumberGenerator numberGenerator) {
        this.handoverMapper = handoverMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormCheckinHandover handover, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        handover.setHandoverNo(numberGenerator.next(DormResidenceConstants.NUMBER_HANDOVER, null));
        handover.setEmployeeConfirmed(DormResidenceConstants.FLAG_NO);
        handover.setEmployeeConfirmedAt(null);
        handover.setReceivedBy(null);
        handover.setHandedOverBy(operator.getOperatorId());
        handover.setCreatedAt(now);
        try {
            handoverMapper.insert(handover);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("入住交接编号已存在");
        }
        businessHistoryService.record(handover.getCompanyId(), DormBaseConstants.BUSINESS_ALLOCATION,
                handover.getAllocationId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormResidenceSupport.handoverSnapshot(handover), reason, operator.getOperatorId());
        auditTrail.logStatus(handover.getCompanyId(), BIZ, handover.getId(), StatusLog.DIM_BUSINESS,
                null, DormResidenceConstants.HANDOVER_STATUS_PENDING,
                DormResidenceConstants.ACTION_CREATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, handover.getId(),
                handover.getCompanyId(), operator.getOperatorId());
        return handover.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormCheckinHandover current, Long receivedBy, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (DormResidenceConstants.FLAG_YES.equals(current.getEmployeeConfirmed())) {
            throw new ServiceException("入住交接已确认，不允许重复确认");
        }
        Long effectiveReceivedBy = receivedBy == null ? operator.getOperatorId() : receivedBy;
        int rows = handoverMapper.update(null, Wrappers.<DormCheckinHandover>lambdaUpdate()
                .set(DormCheckinHandover::getEmployeeConfirmed, DormResidenceConstants.FLAG_YES)
                .set(DormCheckinHandover::getEmployeeConfirmedAt, now)
                .set(DormCheckinHandover::getReceivedBy, effectiveReceivedBy)
                .eq(DormCheckinHandover::getId, current.getId())
                .eq(DormCheckinHandover::getCompanyId, current.getCompanyId())
                .eq(DormCheckinHandover::getEmployeeConfirmed, DormResidenceConstants.FLAG_NO));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_ALLOCATION,
                current.getAllocationId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormResidenceSupport.handoverSnapshot(current),
                DormResidenceSupport.handoverSnapshot(current, DormResidenceConstants.FLAG_YES, now,
                        effectiveReceivedBy),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                DormResidenceConstants.HANDOVER_STATUS_PENDING,
                DormResidenceConstants.HANDOVER_STATUS_CONFIRMED,
                DormResidenceConstants.ACTION_CONFIRM, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
