package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅菜品分类写事务。 */
@Service
public class CanteenDishCategoryTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_DISH_CATEGORY;

    private static final String LABEL = "菜品分类";

    private final CanteenDishCategoryMapper categoryMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenDishCategoryTxService(CanteenDishCategoryMapper categoryMapper,
                                        ICanteenBusinessHistoryService businessHistoryService,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenDishCategory category, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        businessHistoryService.record(category.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                category.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(category.getCompanyId(), BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                null, category.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(),
                category.getCompanyId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenDishCategory current, CanteenDishCategory patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = categoryMapper.update(null, Wrappers.<CanteenDishCategory>lambdaUpdate()
                .set(CanteenDishCategory::getCategoryName, patch.getCategoryName())
                .set(CanteenDishCategory::getParentId, patch.getParentId())
                .set(CanteenDishCategory::getCategoryPath, patch.getCategoryPath())
                .set(CanteenDishCategory::getSortOrder, patch.getSortOrder())
                .set(CanteenDishCategory::getRemark, patch.getRemark())
                .set(CanteenDishCategory::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenDishCategory::getId, current.getId())
                .eq(CanteenDishCategory::getCompanyId, current.getCompanyId())
                .eq(CanteenDishCategory::getStatus, current.getStatus()));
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
    public void transition(CanteenDishCategory current, String targetStatus, String beforeJson,
                           String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = categoryMapper.update(null, Wrappers.<CanteenDishCategory>lambdaUpdate()
                .set(CanteenDishCategory::getStatus, targetStatus)
                .set(CanteenDishCategory::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenDishCategory::getId, current.getId())
                .eq(CanteenDishCategory::getCompanyId, current.getCompanyId())
                .eq(CanteenDishCategory::getStatus, current.getStatus()));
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
