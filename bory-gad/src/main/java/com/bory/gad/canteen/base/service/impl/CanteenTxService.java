package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅基础档案写事务：主档、状态审计、业务变更历史与幂等键同事务。 */
@Service
public class CanteenTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_CANTEEN;

    private static final String LABEL = "餐厅档案";

    private final CanteenMapper canteenMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenTxService(CanteenMapper canteenMapper,
                            ICanteenBusinessHistoryService businessHistoryService,
                            AuditTrail auditTrail,
                            IdempotencyGuard idempotencyGuard) {
        this.canteenMapper = canteenMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Canteen canteen, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        canteen.setCreatedAt(now);
        canteen.setUpdatedAt(now);
        try {
            canteenMapper.insert(canteen);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("餐厅编码已存在");
        }
        businessHistoryService.record(canteen.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                canteen.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(canteen.getCompanyId(), BIZ, canteen.getId(), StatusLog.DIM_BUSINESS,
                null, canteen.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, canteen.getId(),
                canteen.getCompanyId(), operator.getOperatorId());
        return canteen.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Canteen current, Canteen patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = canteenMapper.update(null, Wrappers.<Canteen>lambdaUpdate()
                .set(Canteen::getCanteenName, patch.getCanteenName())
                .set(Canteen::getLocationId, patch.getLocationId())
                .set(Canteen::getAddressSnapshot, patch.getAddressSnapshot())
                .set(Canteen::getContactPerson, patch.getContactPerson())
                .set(Canteen::getContactMobile, patch.getContactMobile())
                .set(Canteen::getCapacity, patch.getCapacity())
                .set(Canteen::getServiceMode, patch.getServiceMode())
                .set(Canteen::getOpeningDate, patch.getOpeningDate())
                .set(Canteen::getClosingDate, patch.getClosingDate())
                .set(Canteen::getRemark, patch.getRemark())
                .set(Canteen::getUpdatedAt, LocalDateTime.now())
                .eq(Canteen::getId, current.getId())
                .eq(Canteen::getCompanyId, current.getCompanyId())
                .eq(Canteen::getStatus, current.getStatus()));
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
    public void transition(Canteen current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = canteenMapper.update(null, Wrappers.<Canteen>lambdaUpdate()
                .set(Canteen::getStatus, targetStatus)
                .set(Canteen::getUpdatedAt, LocalDateTime.now())
                .eq(Canteen::getId, current.getId())
                .eq(Canteen::getCompanyId, current.getCompanyId())
                .eq(Canteen::getStatus, current.getStatus()));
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
