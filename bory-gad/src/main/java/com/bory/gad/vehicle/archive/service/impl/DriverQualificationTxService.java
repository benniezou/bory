package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.DriverQualificationConstants;
import com.bory.gad.vehicle.archive.domain.DriverQualification;
import com.bory.gad.vehicle.archive.mapper.DriverQualificationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 驾驶员资格证照写事务。
 *
 * <p>主档状态流转、核验落痕与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class DriverQualificationTxService {

    static final String BIZ = DriverQualificationConstants.BIZ_TYPE;

    private static final String LABEL = "GAD驾驶员资格证照";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final DriverQualificationMapper qualificationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DriverQualificationTxService(DriverQualificationMapper qualificationMapper, AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.qualificationMapper = qualificationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DriverQualification qualification, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        qualification.setCreatedAt(now);
        qualification.setUpdatedAt(now);
        try {
            qualificationMapper.insert(qualification);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("证照编号已存在");
        }
        auditTrail.logStatus(qualification.getCompanyId(), BIZ, qualification.getId(), StatusLog.DIM_BUSINESS,
                null, qualification.getQualificationStatus(), DriverQualificationConstants.ACTION_CREATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, qualification.getId(),
                qualification.getCompanyId(), operator.getOperatorId());
        return qualification.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateNotRevoked(Long companyId, DriverQualification current, DriverQualification patch,
                                 OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = qualificationMapper.update(null, Wrappers.<DriverQualification>lambdaUpdate()
                .set(DriverQualification::getQualificationType, patch.getQualificationType())
                .set(DriverQualification::getQualificationNo, patch.getQualificationNo())
                .set(DriverQualification::getQualificationLevel, patch.getQualificationLevel())
                .set(DriverQualification::getIssuingAuthority, patch.getIssuingAuthority())
                .set(DriverQualification::getIssueDate, patch.getIssueDate())
                .set(DriverQualification::getExpiryDate, patch.getExpiryDate())
                .set(DriverQualification::getFileRelationId, patch.getFileRelationId())
                .set(DriverQualification::getRemark, patch.getRemark())
                .set(DriverQualification::getUpdatedAt, now)
                .eq(DriverQualification::getId, current.getId())
                .eq(DriverQualification::getCompanyId, companyId)
                .ne(DriverQualification::getQualificationStatus, DriverQualificationConstants.STATUS_REVOKED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getQualificationStatus(), current.getQualificationStatus(),
                DriverQualificationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, DriverQualification patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = qualificationMapper.update(patch, Wrappers.<DriverQualification>lambdaUpdate()
                .eq(DriverQualification::getId, id)
                .eq(DriverQualification::getCompanyId, companyId)
                .eq(DriverQualification::getQualificationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getQualificationStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void verify(Long companyId, DriverQualification current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = qualificationMapper.update(null, Wrappers.<DriverQualification>lambdaUpdate()
                .set(DriverQualification::getVerifiedBy, operator.getOperatorId())
                .set(DriverQualification::getVerifiedAt, now)
                .set(DriverQualification::getUpdatedAt, now)
                .eq(DriverQualification::getId, current.getId())
                .eq(DriverQualification::getCompanyId, companyId)
                .isNull(DriverQualification::getVerifiedBy));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getQualificationStatus(), current.getQualificationStatus(),
                DriverQualificationConstants.ACTION_VERIFY, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    public DriverQualification selectInCompany(Long companyId, Long id) {
        return qualificationMapper.selectOne(Wrappers.<DriverQualification>lambdaQuery()
                .eq(DriverQualification::getId, id)
                .eq(DriverQualification::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
