package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 印章档案写事务。
 *
 * <p>编号生成、图片关系绑定、CAS 更新、状态留痕与幂等键同事务落库；失败整体回滚并释放幂等键。
 */
@Service
public class SealTxService {

    static final String BIZ = SealConstants.BIZ_SEAL;

    private static final String LABEL = "GAD印章档案";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final SealMapper sealMapper;

    private final SealFileSupport fileSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SealTxService(SealMapper sealMapper, SealFileSupport fileSupport,
                         BusinessNumberGenerator numberGenerator, AuditTrail auditTrail,
                         IdempotencyGuard idempotencyGuard) {
        this.sealMapper = sealMapper;
        this.fileSupport = fileSupport;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Seal seal, Long imageFileId, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        seal.setSealCode(numberGenerator.next(SealConstants.NUMBER_RULE_SEAL, null));
        seal.setSealStatus(SealConstants.STATUS_ACTIVE);
        seal.setImageFileRelationId(null);
        seal.setCreatedBy(operator.getOperatorId());
        seal.setUpdatedBy(operator.getOperatorId());
        seal.setCreatedAt(now);
        seal.setUpdatedAt(now);
        try {
            sealMapper.insert(seal);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("印章编码已存在，请重试");
        }
        if (imageFileId != null) {
            Long relationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_SEAL, seal.getId(),
                    SealApplicationConstants.ATTACH_SEAL_PHOTO, imageFileId, operator);
            sealMapper.update(null, Wrappers.<Seal>lambdaUpdate()
                    .set(Seal::getImageFileRelationId, relationId)
                    .eq(Seal::getId, seal.getId()));
            seal.setImageFileRelationId(relationId);
        }
        auditTrail.logStatus(BIZ, seal.getId(), StatusLog.DIM_BUSINESS,
                null, SealConstants.STATUS_ACTIVE, SealConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, seal.getId(), operator.getOperatorId());
        return seal.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Seal current, Seal patch, Long imageFileId, Long keepImageRelationId,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long finalImageRelationId;
        if (imageFileId != null) {
            finalImageRelationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_SEAL,
                    current.getId(), SealApplicationConstants.ATTACH_SEAL_PHOTO, imageFileId, operator);
        } else if (keepImageRelationId != null) {
            if (!keepImageRelationId.equals(current.getImageFileRelationId())) {
                throw new ServiceException("印章图片关系已变化，请刷新后重试");
            }
            finalImageRelationId = current.getImageFileRelationId();
        } else {
            fileSupport.unbindByAttachmentType(SealApplicationConstants.FILE_BIZ_SEAL, current.getId(),
                    SealApplicationConstants.ATTACH_SEAL_PHOTO, operator);
            finalImageRelationId = null;
        }
        int rows = sealMapper.update(null, Wrappers.<Seal>lambdaUpdate()
                .set(Seal::getSealName, patch.getSealName())
                .set(Seal::getSealType, patch.getSealType())
                .set(Seal::getCustodianEmployeeId, patch.getCustodianEmployeeId())
                .set(Seal::getLocationId, patch.getLocationId())
                .set(Seal::getImageFileRelationId, finalImageRelationId)
                .set(Seal::getRemark, patch.getRemark())
                .set(Seal::getUpdatedBy, operator.getOperatorId())
                .set(Seal::getUpdatedAt, now)
                .eq(Seal::getId, current.getId())
                .eq(Seal::getSealStatus, current.getSealStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSealStatus(), current.getSealStatus(), SealConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long id, String fromStatus, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = sealMapper.update(null, Wrappers.<Seal>lambdaUpdate()
                .set(Seal::getSealStatus, targetStatus)
                .set(Seal::getUpdatedBy, operator.getOperatorId())
                .set(Seal::getUpdatedAt, LocalDateTime.now())
                .eq(Seal::getId, id)
                .eq(Seal::getSealStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, targetStatus, SealConstants.ACTION_STATUS, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, operator.getOperatorId());
    }

    public Seal selectById(Long id) {
        return sealMapper.selectOne(Wrappers.<Seal>lambdaQuery()
                .eq(Seal::getId, id)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
