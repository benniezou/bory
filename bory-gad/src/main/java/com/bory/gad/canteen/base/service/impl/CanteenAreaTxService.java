package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.mapper.CanteenAreaMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅区域写事务。 */
@Service
public class CanteenAreaTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_AREA;

    private static final String LABEL = "餐厅区域";

    private final CanteenAreaMapper areaMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenAreaTxService(CanteenAreaMapper areaMapper,
                                ICanteenBusinessHistoryService businessHistoryService,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.areaMapper = areaMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenArea area, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        area.setCreatedAt(now);
        area.setUpdatedAt(now);
        try {
            areaMapper.insert(area);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("区域编码已存在");
        }
        businessHistoryService.record(area.getCompanyId(), CanteenBaseConstants.HISTORY_CANTEEN,
                area.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(area.getCompanyId(), BIZ, area.getId(), StatusLog.DIM_BUSINESS,
                null, area.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, area.getId(),
                area.getCompanyId(), operator.getOperatorId());
        return area.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenArea current, CanteenArea patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = areaMapper.update(null, Wrappers.<CanteenArea>lambdaUpdate()
                .set(CanteenArea::getAreaName, patch.getAreaName())
                .set(CanteenArea::getAreaType, patch.getAreaType())
                .set(CanteenArea::getLocationId, patch.getLocationId())
                .set(CanteenArea::getSeatingCapacity, patch.getSeatingCapacity())
                .set(CanteenArea::getRemark, patch.getRemark())
                .set(CanteenArea::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenArea::getId, current.getId())
                .eq(CanteenArea::getCompanyId, current.getCompanyId())
                .eq(CanteenArea::getStatus, current.getStatus()));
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
    public void transition(CanteenArea current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = areaMapper.update(null, Wrappers.<CanteenArea>lambdaUpdate()
                .set(CanteenArea::getStatus, targetStatus)
                .set(CanteenArea::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenArea::getId, current.getId())
                .eq(CanteenArea::getCompanyId, current.getCompanyId())
                .eq(CanteenArea::getStatus, current.getStatus()));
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
