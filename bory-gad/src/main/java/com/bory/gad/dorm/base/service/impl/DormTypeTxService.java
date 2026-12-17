package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍类型档案写事务：主档、状态审计与幂等键同事务；类型不在档案变更历史对象枚举内，仅写状态日志。 */
@Service
public class DormTypeTxService {

    private static final String BIZ = DormBaseConstants.BIZ_TYPE;

    private static final String LABEL = "宿舍类型档案";

    private final DormTypeMapper typeMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormTypeTxService(DormTypeMapper typeMapper, AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.typeMapper = typeMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormType type, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        type.setCreatedAt(now);
        type.setUpdatedAt(now);
        try {
            typeMapper.insert(type);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("宿舍类型编码已存在");
        }
        auditTrail.logStatus(type.getCompanyId(), BIZ, type.getId(), StatusLog.DIM_BUSINESS,
                null, type.getStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, type.getId(),
                type.getCompanyId(), operator.getOperatorId());
        return type.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormType current, DormType patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows;
        try {
            rows = typeMapper.update(null, Wrappers.<DormType>lambdaUpdate()
                    .set(DormType::getTypeCode, patch.getTypeCode())
                    .set(DormType::getTypeName, patch.getTypeName())
                    .set(DormType::getTypeDescription, patch.getTypeDescription())
                    .set(DormType::getGenderPolicy, patch.getGenderPolicy())
                    .set(DormType::getDefaultCapacity, patch.getDefaultCapacity())
                    .set(DormType::getApplicableEmployeeType, patch.getApplicableEmployeeType())
                    .set(DormType::getSortOrder, patch.getSortOrder())
                    .set(DormType::getUpdatedAt, LocalDateTime.now())
                    .eq(DormType::getId, current.getId())
                    .eq(DormType::getCompanyId, current.getCompanyId())
                    .eq(DormType::getStatus, current.getStatus()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("宿舍类型编码已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormBaseConstants.ACTION_UPDATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormType current, String targetStatus, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = typeMapper.update(null, Wrappers.<DormType>lambdaUpdate()
                .set(DormType::getStatus, targetStatus)
                .set(DormType::getUpdatedAt, LocalDateTime.now())
                .eq(DormType::getId, current.getId())
                .eq(DormType::getCompanyId, current.getCompanyId())
                .eq(DormType::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
