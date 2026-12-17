package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工就餐资格记录写事务（只保留历史不覆盖，确认与状态流转均留痕）。 */
@Service
public class CanteenEmployeeEligibilityTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY;

    private static final String LABEL = "就餐资格";

    private final CanteenEmployeeEligibilityMapper eligibilityMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenEmployeeEligibilityTxService(CanteenEmployeeEligibilityMapper eligibilityMapper,
                                               ICanteenBusinessHistoryService businessHistoryService,
                                               AuditTrail auditTrail,
                                               IdempotencyGuard idempotencyGuard) {
        this.eligibilityMapper = eligibilityMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenEmployeeEligibility eligibility, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        eligibility.setCreatedAt(now);
        eligibility.setUpdatedAt(now);
        try {
            eligibilityMapper.insert(eligibility);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("就餐资格记录已存在");
        }
        businessHistoryService.record(eligibility.getCompanyId(),
                CanteenBaseConstants.HISTORY_ELIGIBILITY, eligibility.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(eligibility.getCompanyId(), BIZ, eligibility.getId(),
                StatusLog.DIM_BUSINESS, null, eligibility.getEligibilityStatus(),
                CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, eligibility.getId(),
                eligibility.getCompanyId(), operator.getOperatorId());
        return eligibility.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenEmployeeEligibility current, CanteenEmployeeEligibility patch,
                       String beforeJson, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = eligibilityMapper.update(null, Wrappers.<CanteenEmployeeEligibility>lambdaUpdate()
                .set(CanteenEmployeeEligibility::getEmployeeId, patch.getEmployeeId())
                .set(CanteenEmployeeEligibility::getEmployeeName, patch.getEmployeeName())
                .set(CanteenEmployeeEligibility::getDepartmentId, patch.getDepartmentId())
                .set(CanteenEmployeeEligibility::getDepartmentName, patch.getDepartmentName())
                .set(CanteenEmployeeEligibility::getEligibilityRuleId, patch.getEligibilityRuleId())
                .set(CanteenEmployeeEligibility::getCanteenId, patch.getCanteenId())
                .set(CanteenEmployeeEligibility::getMealPeriodId, patch.getMealPeriodId())
                .set(CanteenEmployeeEligibility::getValidFrom, patch.getValidFrom())
                .set(CanteenEmployeeEligibility::getValidTo, patch.getValidTo())
                .set(CanteenEmployeeEligibility::getSourceType, patch.getSourceType())
                .set(CanteenEmployeeEligibility::getSourceReference, patch.getSourceReference())
                .set(CanteenEmployeeEligibility::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenEmployeeEligibility::getId, current.getId())
                .eq(CanteenEmployeeEligibility::getCompanyId, current.getCompanyId())
                .eq(CanteenEmployeeEligibility::getEligibilityStatus, current.getEligibilityStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson,
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getEligibilityStatus(), current.getEligibilityStatus(),
                CanteenBaseConstants.ACTION_UPDATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(CanteenEmployeeEligibility current, String beforeJson, String afterJson,
                        String reason, OperatorContext operator, String idempotencyKey,
                        String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = eligibilityMapper.update(null, Wrappers.<CanteenEmployeeEligibility>lambdaUpdate()
                .set(CanteenEmployeeEligibility::getEligibilityStatus,
                        CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE)
                .set(CanteenEmployeeEligibility::getConfirmedBy, operator.getOperatorId())
                .set(CanteenEmployeeEligibility::getConfirmedAt, now)
                .set(CanteenEmployeeEligibility::getUpdatedAt, now)
                .eq(CanteenEmployeeEligibility::getId, current.getId())
                .eq(CanteenEmployeeEligibility::getCompanyId, current.getCompanyId())
                .eq(CanteenEmployeeEligibility::getEligibilityStatus, current.getEligibilityStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_CONFIRM, beforeJson, afterJson,
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getEligibilityStatus(), CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE,
                CanteenBaseConstants.ACTION_CONFIRM, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenEmployeeEligibility current, String targetStatus, String beforeJson,
                           String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = eligibilityMapper.update(null, Wrappers.<CanteenEmployeeEligibility>lambdaUpdate()
                .set(CanteenEmployeeEligibility::getEligibilityStatus, targetStatus)
                .set(CanteenEmployeeEligibility::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenEmployeeEligibility::getId, current.getId())
                .eq(CanteenEmployeeEligibility::getCompanyId, current.getCompanyId())
                .eq(CanteenEmployeeEligibility::getEligibilityStatus, current.getEligibilityStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_STATUS, beforeJson, afterJson,
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getEligibilityStatus(), targetStatus, CanteenBaseConstants.ACTION_STATUS,
                operator, CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
