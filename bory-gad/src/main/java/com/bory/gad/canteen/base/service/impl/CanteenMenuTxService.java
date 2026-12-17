package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅菜单写事务（含发布/失效/作废状态流转与版本快照留痕）。 */
@Service
public class CanteenMenuTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MENU;

    private static final String LABEL = "菜单";

    private final CanteenMenuMapper menuMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenMenuTxService(CanteenMenuMapper menuMapper,
                                ICanteenBusinessHistoryService businessHistoryService,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.menuMapper = menuMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenMenu menu, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        menu.setCreatedAt(now);
        menu.setUpdatedAt(now);
        try {
            menuMapper.insert(menu);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("菜单编码已存在");
        }
        businessHistoryService.record(menu.getCompanyId(), CanteenBaseConstants.HISTORY_MENU,
                menu.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(menu.getCompanyId(), BIZ, menu.getId(), StatusLog.DIM_BUSINESS,
                null, menu.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, menu.getId(),
                menu.getCompanyId(), operator.getOperatorId());
        return menu.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenMenu current, CanteenMenu patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = menuMapper.update(null, Wrappers.<CanteenMenu>lambdaUpdate()
                .set(CanteenMenu::getMenuName, patch.getMenuName())
                .set(CanteenMenu::getMenuType, patch.getMenuType())
                .set(CanteenMenu::getEffectiveFrom, patch.getEffectiveFrom())
                .set(CanteenMenu::getEffectiveTo, patch.getEffectiveTo())
                .set(CanteenMenu::getRemark, patch.getRemark())
                .set(CanteenMenu::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMenu::getId, current.getId())
                .eq(CanteenMenu::getCompanyId, current.getCompanyId())
                .eq(CanteenMenu::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_MENU,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), CanteenBaseConstants.ACTION_UPDATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenMenu current, String targetStatus, Long publishedBy, String changeType,
                           String auditAction, String beforeJson, String afterJson, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = menuMapper.update(null, Wrappers.<CanteenMenu>lambdaUpdate()
                .set(CanteenMenu::getStatus, targetStatus)
                .set(publishedBy != null, CanteenMenu::getPublishedBy, publishedBy)
                .set(publishedBy != null, CanteenMenu::getPublishedAt, now)
                .set(CanteenMenu::getUpdatedAt, now)
                .eq(CanteenMenu::getId, current.getId())
                .eq(CanteenMenu::getCompanyId, current.getCompanyId())
                .eq(CanteenMenu::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_MENU,
                current.getId(), changeType, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, auditAction, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
