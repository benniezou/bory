package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 印章档案写事务。
 *
 * <p>新建、档案修改、状态流转均带 CAS、状态留痕与幂等键同事务落库；失败整体回滚并释放幂等键。
 */
@Service
public class SealTxService {

    static final String BIZ = SealConstants.BIZ_SEAL;

    private static final String LABEL = "GAD印章档案";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final SealMapper sealMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SealTxService(SealMapper sealMapper, AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.sealMapper = sealMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Seal seal, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        seal.setCreatedAt(now);
        seal.setUpdatedAt(now);
        try {
            sealMapper.insert(seal);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("印章编码已存在");
        }
        auditTrail.logStatus(seal.getCompanyId(), BIZ, seal.getId(), StatusLog.DIM_BUSINESS,
                null, seal.getSealStatus(), SealConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, seal.getId(), seal.getCompanyId(),
                operator.getOperatorId());
        return seal.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, Seal current, Seal patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = sealMapper.update(null, Wrappers.<Seal>lambdaUpdate()
                .set(Seal::getSealCode, patch.getSealCode())
                .set(Seal::getSealName, patch.getSealName())
                .set(Seal::getSealType, patch.getSealType())
                .set(Seal::getSealNumber, patch.getSealNumber())
                .set(Seal::getApplicableScope, patch.getApplicableScope())
                .set(Seal::getCustodianEmployeeId, patch.getCustodianEmployeeId())
                .set(Seal::getCustodianName, patch.getCustodianName())
                .set(Seal::getStorageLocationId, patch.getStorageLocationId())
                .set(Seal::getImageFileRelationId, patch.getImageFileRelationId())
                .set(Seal::getRemark, patch.getRemark())
                .set(Seal::getUpdatedAt, now)
                .eq(Seal::getId, current.getId())
                .eq(Seal::getCompanyId, companyId)
                .eq(Seal::getSealStatus, current.getSealStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSealStatus(), current.getSealStatus(), SealConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, Seal patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = sealMapper.update(patch, Wrappers.<Seal>lambdaUpdate()
                .eq(Seal::getId, id)
                .eq(Seal::getCompanyId, companyId)
                .eq(Seal::getSealStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getSealStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public Seal selectInCompany(Long companyId, Long id) {
        return sealMapper.selectOne(Wrappers.<Seal>lambdaQuery()
                .eq(Seal::getId, id)
                .eq(Seal::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
