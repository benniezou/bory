package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍床位档案写事务：主档、状态审计、档案变更历史与幂等键同事务。 */
@Service
public class DormBedTxService {

    private static final String BIZ = DormBaseConstants.BIZ_BED;

    private static final String LABEL = "宿舍床位档案";

    private final DormBedMapper bedMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormBedTxService(DormBedMapper bedMapper,
                            IDormMasterHistoryService masterHistoryService,
                            AuditTrail auditTrail,
                            IdempotencyGuard idempotencyGuard) {
        this.bedMapper = bedMapper;
        this.masterHistoryService = masterHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormBed bed, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        bed.setCreatedAt(now);
        bed.setUpdatedAt(now);
        try {
            bedMapper.insert(bed);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("床位编码或序号已存在");
        }
        masterHistoryService.record(bed.getCompanyId(), DormBaseConstants.OBJECT_BED, bed.getId(),
                DormBaseConstants.CHANGE_CREATE, null, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(bed.getCompanyId(), BIZ, bed.getId(), StatusLog.DIM_BUSINESS,
                null, bed.getStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, bed.getId(),
                bed.getCompanyId(), operator.getOperatorId());
        return bed.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormBed current, DormBed patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows;
        try {
            rows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                    .set(DormBed::getBedCode, patch.getBedCode())
                    .set(DormBed::getBedName, patch.getBedName())
                    .set(DormBed::getBedSequence, patch.getBedSequence())
                    .set(DormBed::getMonthlyRent, patch.getMonthlyRent())
                    .set(DormBed::getMonthlyServiceFee, patch.getMonthlyServiceFee())
                    .set(DormBed::getRemark, patch.getRemark())
                    .set(DormBed::getUpdatedAt, LocalDateTime.now())
                    .eq(DormBed::getId, current.getId())
                    .eq(DormBed::getCompanyId, current.getCompanyId())
                    .eq(DormBed::getStatus, current.getStatus()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("床位编码或序号已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_BED, current.getId(),
                DormBaseConstants.CHANGE_UPDATE, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormBaseConstants.ACTION_UPDATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormBed current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = bedMapper.update(null, Wrappers.<DormBed>lambdaUpdate()
                .set(DormBed::getStatus, targetStatus)
                .set(DormBed::getUpdatedAt, LocalDateTime.now())
                .eq(DormBed::getId, current.getId())
                .eq(DormBed::getCompanyId, current.getCompanyId())
                .eq(DormBed::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_BED, current.getId(),
                DormBaseConstants.CHANGE_STATUS, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
