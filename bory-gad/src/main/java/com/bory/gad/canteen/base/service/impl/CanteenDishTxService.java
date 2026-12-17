package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅菜品档案写事务。 */
@Service
public class CanteenDishTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_DISH;

    private static final String LABEL = "菜品档案";

    private final CanteenDishMapper dishMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenDishTxService(CanteenDishMapper dishMapper,
                                ICanteenBusinessHistoryService businessHistoryService,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.dishMapper = dishMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenDish dish, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        dish.setCreatedAt(now);
        dish.setUpdatedAt(now);
        try {
            dishMapper.insert(dish);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("菜品编码已存在");
        }
        businessHistoryService.record(dish.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                dish.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(dish.getCompanyId(), BIZ, dish.getId(), StatusLog.DIM_BUSINESS,
                null, dish.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dish.getId(),
                dish.getCompanyId(), operator.getOperatorId());
        return dish.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenDish current, CanteenDish patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = dishMapper.update(null, Wrappers.<CanteenDish>lambdaUpdate()
                .set(CanteenDish::getDishName, patch.getDishName())
                .set(CanteenDish::getCategoryId, patch.getCategoryId())
                .set(CanteenDish::getDishType, patch.getDishType())
                .set(CanteenDish::getSpecification, patch.getSpecification())
                .set(CanteenDish::getUnitCode, patch.getUnitCode())
                .set(CanteenDish::getStandardPrice, patch.getStandardPrice())
                .set(CanteenDish::getCostReference, patch.getCostReference())
                .set(CanteenDish::getCurrencyCode, patch.getCurrencyCode())
                .set(CanteenDish::getAllergenInfo, patch.getAllergenInfo())
                .set(CanteenDish::getNutritionInfo, patch.getNutritionInfo())
                .set(CanteenDish::getImageFileRelationId, patch.getImageFileRelationId())
                .set(CanteenDish::getRemark, patch.getRemark())
                .set(CanteenDish::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenDish::getId, current.getId())
                .eq(CanteenDish::getCompanyId, current.getCompanyId())
                .eq(CanteenDish::getStatus, current.getStatus()));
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
    public void transition(CanteenDish current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = dishMapper.update(null, Wrappers.<CanteenDish>lambdaUpdate()
                .set(CanteenDish::getStatus, targetStatus)
                .set(CanteenDish::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenDish::getId, current.getId())
                .eq(CanteenDish::getCompanyId, current.getCompanyId())
                .eq(CanteenDish::getStatus, current.getStatus()));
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
