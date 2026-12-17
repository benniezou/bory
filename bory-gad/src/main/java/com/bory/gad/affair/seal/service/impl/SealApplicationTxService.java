package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用印申请与实际用印写事务。
 *
 * <p>申请主档状态流转、审核留痕、实际用印记录落库与幂等键同事务；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class SealApplicationTxService {

    static final String BIZ_APP = SealApplicationConstants.BIZ_APPLICATION;

    static final String BIZ_USAGE = SealApplicationConstants.BIZ_USAGE;

    private static final String LABEL = "GAD用印申请";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final SealApplicationMapper applicationMapper;

    private final SealUsageRecordMapper usageMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SealApplicationTxService(SealApplicationMapper applicationMapper, SealUsageRecordMapper usageMapper,
                                    AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.applicationMapper = applicationMapper;
        this.usageMapper = usageMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SealApplication application, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        try {
            applicationMapper.insert(application);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("用印申请编号已存在");
        }
        auditTrail.logStatus(application.getCompanyId(), BIZ_APP, application.getId(), StatusLog.DIM_BUSINESS,
                null, application.getApplicationStatus(), SealApplicationConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ_APP, idempotencyKey, fingerprint, application.getId(),
                application.getCompanyId(), operator.getOperatorId());
        return application.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, SealApplication current, SealApplication patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getSealId, patch.getSealId())
                .set(SealApplication::getDepartmentId, patch.getDepartmentId())
                .set(SealApplication::getDocumentTitle, patch.getDocumentTitle())
                .set(SealApplication::getDocumentType, patch.getDocumentType())
                .set(SealApplication::getDocumentCount, patch.getDocumentCount())
                .set(SealApplication::getSealCount, patch.getSealCount())
                .set(SealApplication::getUsagePurpose, patch.getUsagePurpose())
                .set(SealApplication::getExternalParty, patch.getExternalParty())
                .set(SealApplication::getExpectedUseAt, patch.getExpectedUseAt())
                .set(SealApplication::getRemark, patch.getRemark())
                .set(SealApplication::getUpdatedAt, now)
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getCompanyId, companyId)
                .eq(SealApplication::getApplicationStatus, current.getApplicationStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ_APP, current.getId(), StatusLog.DIM_BUSINESS,
                current.getApplicationStatus(), current.getApplicationStatus(),
                SealApplicationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ_APP, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, SealApplication patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = applicationMapper.update(patch, Wrappers.<SealApplication>lambdaUpdate()
                .eq(SealApplication::getId, id)
                .eq(SealApplication::getCompanyId, companyId)
                .eq(SealApplication::getApplicationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ_APP, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getApplicationStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ_APP, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 审核：主档 CAS + 业务/审核维度状态留痕 + 审核记录 + 幂等。 */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long companyId, Long id, String applicationNo, String fromStatus,
                       SealApplication patch, String reviewFrom, String reviewTo, String reviewComment,
                       String actionCode, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = applicationMapper.update(patch, Wrappers.<SealApplication>lambdaUpdate()
                .eq(SealApplication::getId, id)
                .eq(SealApplication::getCompanyId, companyId)
                .eq(SealApplication::getApplicationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        String auditReason = truncate(reviewComment);
        auditTrail.logStatus(companyId, BIZ_APP, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getApplicationStatus(), actionCode, operator, auditReason);
        auditTrail.logStatus(companyId, BIZ_APP, id, StatusLog.DIM_REVIEW,
                reviewFrom, reviewTo, actionCode, operator, auditReason);
        auditTrail.logReview(companyId, BIZ_APP, id, applicationNo, actionCode, fromStatus,
                patch.getApplicationStatus(), operator, reviewComment, null);
        idempotencyGuard.record(BIZ_APP, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 实际用印：用印记录落库 + 申请 APPROVED → USED 同事务。 */
    @Transactional(rollbackFor = Exception.class)
    public Long use(Long companyId, SealApplication current, SealApplication appPatch, SealUsageRecord usage,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        usage.setCompanyId(companyId);
        usage.setCreatedAt(now);
        try {
            usageMapper.insert(usage);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("用印记录编号已存在");
        }
        int rows = applicationMapper.update(appPatch, Wrappers.<SealApplication>lambdaUpdate()
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getCompanyId, companyId)
                .eq(SealApplication::getApplicationStatus, SealApplicationConstants.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ_APP, current.getId(), StatusLog.DIM_BUSINESS,
                SealApplicationConstants.STATUS_APPROVED, appPatch.getApplicationStatus(),
                SealApplicationConstants.ACTION_USE, operator, null);
        auditTrail.logStatus(companyId, BIZ_USAGE, usage.getId(), StatusLog.DIM_BUSINESS,
                null, usage.getUsageResult(), SealApplicationConstants.ACTION_USE, operator, null);
        idempotencyGuard.record(BIZ_APP, idempotencyKey, fingerprint, usage.getId(), companyId,
                operator.getOperatorId());
        return usage.getId();
    }

    public SealApplication selectInCompany(Long companyId, Long id) {
        return applicationMapper.selectOne(Wrappers.<SealApplication>lambdaQuery()
                .eq(SealApplication::getId, id)
                .eq(SealApplication::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<SealUsageRecord> listUsages(Long applicationId) {
        return usageMapper.selectList(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getApplicationId, applicationId)
                .orderByAsc(SealUsageRecord::getUsedAt)
                .orderByAsc(SealUsageRecord::getId));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
