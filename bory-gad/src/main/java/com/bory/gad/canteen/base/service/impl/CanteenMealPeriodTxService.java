package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅餐次定义写事务。 */
@Service
public class CanteenMealPeriodTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MEAL_PERIOD;

    private static final String LABEL = "餐次定义";

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenMealPeriodTxService(CanteenMealPeriodMapper mealPeriodMapper,
                                      ICanteenBusinessHistoryService businessHistoryService,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.mealPeriodMapper = mealPeriodMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenMealPeriod period, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        period.setCreatedAt(now);
        period.setUpdatedAt(now);
        try {
            mealPeriodMapper.insert(period);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("餐次编码已存在");
        }
        businessHistoryService.record(period.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                period.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(period.getCompanyId(), BIZ, period.getId(), StatusLog.DIM_BUSINESS,
                null, period.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, period.getId(),
                period.getCompanyId(), operator.getOperatorId());
        return period.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenMealPeriod current, CanteenMealPeriod patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = mealPeriodMapper.update(null, Wrappers.<CanteenMealPeriod>lambdaUpdate()
                .set(CanteenMealPeriod::getMealName, patch.getMealName())
                .set(CanteenMealPeriod::getMealType, patch.getMealType())
                .set(CanteenMealPeriod::getServiceStartTime, patch.getServiceStartTime())
                .set(CanteenMealPeriod::getServiceEndTime, patch.getServiceEndTime())
                .set(CanteenMealPeriod::getBookingRequired, patch.getBookingRequired())
                .set(CanteenMealPeriod::getBookingCutoffMinutes, patch.getBookingCutoffMinutes())
                .set(CanteenMealPeriod::getDefaultPrice, patch.getDefaultPrice())
                .set(CanteenMealPeriod::getCurrencyCode, patch.getCurrencyCode())
                .set(CanteenMealPeriod::getSortOrder, patch.getSortOrder())
                .set(CanteenMealPeriod::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMealPeriod::getId, current.getId())
                .eq(CanteenMealPeriod::getCompanyId, current.getCompanyId())
                .eq(CanteenMealPeriod::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), CanteenBaseConstants.ACTION_UPDATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenMealPeriod current, String targetStatus, String beforeJson,
                           String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = mealPeriodMapper.update(null, Wrappers.<CanteenMealPeriod>lambdaUpdate()
                .set(CanteenMealPeriod::getStatus, targetStatus)
                .set(CanteenMealPeriod::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMealPeriod::getId, current.getId())
                .eq(CanteenMealPeriod::getCompanyId, current.getCompanyId())
                .eq(CanteenMealPeriod::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_STATUS, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, CanteenBaseConstants.ACTION_STATUS, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
