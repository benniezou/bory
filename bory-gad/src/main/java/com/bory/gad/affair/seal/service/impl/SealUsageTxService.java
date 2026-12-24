package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 实际用印记录写事务：编号生成、附件绑定、CAS 状态流转、状态日志与幂等同事务。
 */
@Service
public class SealUsageTxService {

    static final String BIZ = SealApplicationConstants.BIZ_USAGE;

    private static final String LABEL = "实际用印记录";

    private static final int REASON_MAX_LENGTH = 500;

    private final SealUsageRecordMapper usageMapper;

    private final SealFileSupport fileSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SealUsageTxService(SealUsageRecordMapper usageMapper, SealFileSupport fileSupport,
                              BusinessNumberGenerator numberGenerator, AuditTrail auditTrail,
                              IdempotencyGuard idempotencyGuard) {
        this.usageMapper = usageMapper;
        this.fileSupport = fileSupport;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long applicationId, Long sealId, SealUsageRecord usage,
                       OperatorContext operator, String key, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        usage.setId(IdWorker.getId());
        usage.setUsageNo(numberGenerator.next(SealApplicationConstants.NUMBER_RULE_USAGE, null));
        usage.setApplicationId(applicationId);
        usage.setSealId(sealId);
        usage.setUsageStatus(SealApplicationConstants.USAGE_PENDING);
        if (!StringUtils.hasText(usage.getUsageResult())) {
            usage.setUsageResult(SealApplicationConstants.RESULT_SUCCESS);
        }
        if (usage.getActualDocumentCount() == null) {
            usage.setActualDocumentCount(1);
        }
        usage.setCreatedBy(operator.getOperatorId());
        usage.setUpdatedBy(operator.getOperatorId());
        usage.setCreatedAt(now);
        usage.setUpdatedAt(now);
        usage.setUsageFileRelationId(null);
        try {
            usageMapper.insert(usage);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("实际用印记录编号生成冲突，请重试");
        }
        if (usage.getUsageFileId() != null) {
            Long relationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_USAGE,
                    usage.getId(), SealApplicationConstants.ATTACH_SEAL_USAGE_FILE,
                    usage.getUsageFileId(), operator);
            usageMapper.update(null, Wrappers.<SealUsageRecord>lambdaUpdate()
                    .set(SealUsageRecord::getUsageFileRelationId, relationId)
                    .eq(SealUsageRecord::getId, usage.getId()));
            usage.setUsageFileRelationId(relationId);
        }
        auditTrail.logStatus(BIZ, usage.getId(), StatusLog.DIM_BUSINESS,
                null, SealApplicationConstants.USAGE_PENDING,
                SealApplicationConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, usage.getId(), operator.getOperatorId());
        return usage.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(SealUsageRecord existing, String targetStatus, String actionCode,
                           SealUsageRecord patch, String reason, OperatorContext operator,
                           String key, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long finalRelationId;
        if (patch.getUsageFileId() != null) {
            finalRelationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_USAGE,
                    existing.getId(), SealApplicationConstants.ATTACH_SEAL_USAGE_FILE,
                    patch.getUsageFileId(), operator);
        } else if (Boolean.TRUE.equals(patch.getRemoveUsageFile())) {
            fileSupport.unbindByAttachmentType(SealApplicationConstants.FILE_BIZ_USAGE, existing.getId(),
                    SealApplicationConstants.ATTACH_SEAL_USAGE_FILE, operator);
            finalRelationId = null;
        } else {
            finalRelationId = existing.getUsageFileRelationId();
        }
        LocalDateTime usageTime = patch.getUsageTime() != null ? patch.getUsageTime()
                : (existing.getUsageTime() != null ? existing.getUsageTime()
                : (SealApplicationConstants.USAGE_COMPLETED.equals(targetStatus)
                || SealApplicationConstants.USAGE_IN_PROGRESS.equals(targetStatus) ? now : null));
        Long operatorEmployeeId = patch.getOperatorEmployeeId() != null ? patch.getOperatorEmployeeId()
                : existing.getOperatorEmployeeId();
        Long witnessEmployeeId = patch.getWitnessEmployeeId() != null ? patch.getWitnessEmployeeId()
                : existing.getWitnessEmployeeId();
        Integer actualCount = patch.getActualDocumentCount() != null ? patch.getActualDocumentCount()
                : existing.getActualDocumentCount();
        String usageResult;
        if (StringUtils.hasText(patch.getUsageResult())) {
            usageResult = patch.getUsageResult();
        } else if (SealApplicationConstants.USAGE_COMPLETED.equals(targetStatus)) {
            usageResult = StringUtils.hasText(existing.getUsageResult())
                    ? existing.getUsageResult() : SealApplicationConstants.RESULT_SUCCESS;
        } else {
            usageResult = StringUtils.hasText(existing.getUsageResult())
                    ? existing.getUsageResult() : SealApplicationConstants.RESULT_SUCCESS;
        }
        String remark = patch.getRemark() != null ? patch.getRemark() : existing.getRemark();
        int rows = usageMapper.update(null, Wrappers.<SealUsageRecord>lambdaUpdate()
                .set(SealUsageRecord::getUsageTime, usageTime)
                .set(SealUsageRecord::getOperatorEmployeeId, operatorEmployeeId)
                .set(SealUsageRecord::getWitnessEmployeeId, witnessEmployeeId)
                .set(SealUsageRecord::getActualDocumentCount, actualCount)
                .set(SealUsageRecord::getUsageResult, usageResult)
                .set(SealUsageRecord::getUsageStatus, targetStatus)
                .set(SealUsageRecord::getUsageFileRelationId, finalRelationId)
                .set(SealUsageRecord::getRemark, remark)
                .set(SealUsageRecord::getUpdatedBy, operator.getOperatorId())
                .set(SealUsageRecord::getUpdatedAt, now)
                .eq(SealUsageRecord::getId, existing.getId())
                .eq(SealUsageRecord::getUsageStatus, existing.getUsageStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, existing.getId(), StatusLog.DIM_BUSINESS,
                existing.getUsageStatus(), targetStatus, actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, key, fingerprint, existing.getId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, REASON_MAX_LENGTH);
    }
}
