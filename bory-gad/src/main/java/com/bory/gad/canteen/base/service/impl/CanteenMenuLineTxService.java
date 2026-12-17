package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅菜单明细写事务（变更历史挂在所属菜单下，状态审计按明细记录）。 */
@Service
public class CanteenMenuLineTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MENU_LINE;

    private static final String LABEL = "菜单明细";

    private final CanteenMenuLineMapper lineMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenMenuLineTxService(CanteenMenuLineMapper lineMapper,
                                    ICanteenBusinessHistoryService businessHistoryService,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long companyId, CanteenMenuLine line, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        line.setCreatedAt(now);
        line.setUpdatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("同一菜单同餐次同日期菜品明细已存在");
        }
        businessHistoryService.record(companyId, CanteenBaseConstants.HISTORY_MENU,
                line.getMenuId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, line.getId(), StatusLog.DIM_BUSINESS,
                null, line.getLineStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, line.getId(), companyId,
                operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, CanteenMenuLine current, CanteenMenuLine patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = lineMapper.update(null, Wrappers.<CanteenMenuLine>lambdaUpdate()
                .set(CanteenMenuLine::getMealPeriodId, patch.getMealPeriodId())
                .set(CanteenMenuLine::getDishId, patch.getDishId())
                .set(CanteenMenuLine::getServiceDate, patch.getServiceDate())
                .set(CanteenMenuLine::getPlannedQuantity, patch.getPlannedQuantity())
                .set(CanteenMenuLine::getSalePrice, patch.getSalePrice())
                .set(CanteenMenuLine::getCurrencyCode, patch.getCurrencyCode())
                .set(CanteenMenuLine::getAvailableQuantity, patch.getAvailableQuantity())
                .set(CanteenMenuLine::getSortOrder, patch.getSortOrder())
                .set(CanteenMenuLine::getRemark, patch.getRemark())
                .set(CanteenMenuLine::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMenuLine::getId, current.getId())
                .eq(CanteenMenuLine::getMenuId, current.getMenuId())
                .eq(CanteenMenuLine::getLineStatus, current.getLineStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(companyId, CanteenBaseConstants.HISTORY_MENU, current.getMenuId(),
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getLineStatus(), current.getLineStatus(), CanteenBaseConstants.ACTION_UPDATE,
                operator, CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, CanteenMenuLine current, String targetStatus, String changeType,
                           String beforeJson, String afterJson, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = lineMapper.update(null, Wrappers.<CanteenMenuLine>lambdaUpdate()
                .set(CanteenMenuLine::getLineStatus, targetStatus)
                .set(CanteenMenuLine::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMenuLine::getId, current.getId())
                .eq(CanteenMenuLine::getMenuId, current.getMenuId())
                .eq(CanteenMenuLine::getLineStatus, current.getLineStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(companyId, CanteenBaseConstants.HISTORY_MENU, current.getMenuId(),
                changeType, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getLineStatus(), targetStatus, CanteenBaseConstants.ACTION_STATUS, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }
}
