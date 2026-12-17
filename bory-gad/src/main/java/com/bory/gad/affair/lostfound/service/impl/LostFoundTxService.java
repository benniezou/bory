package com.bory.gad.affair.lostfound.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.lostfound.constants.LostFoundConstants;
import com.bory.gad.affair.lostfound.domain.LostFoundClaim;
import com.bory.gad.affair.lostfound.domain.LostFoundRecord;
import com.bory.gad.affair.lostfound.mapper.LostFoundClaimMapper;
import com.bory.gad.affair.lostfound.mapper.LostFoundRecordMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 失物招领写事务。
 *
 * <p>失物记录/认领申请状态流转、双表联动（认领提交/驳回/交付/取消）、状态与审核留痕、幂等键同事务落库；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class LostFoundTxService {

    static final String BIZ_RECORD = LostFoundConstants.BIZ_RECORD;

    static final String BIZ_CLAIM = LostFoundConstants.BIZ_CLAIM;

    private static final String RECORD_LABEL = "GAD失物招领记录";

    private static final String CLAIM_LABEL = "GAD失物认领申请";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final LostFoundRecordMapper recordMapper;

    private final LostFoundClaimMapper claimMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public LostFoundTxService(LostFoundRecordMapper recordMapper, LostFoundClaimMapper claimMapper,
                              AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.recordMapper = recordMapper;
        this.claimMapper = claimMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(LostFoundRecord record, OperatorContext operator, String idempotencyKey,
                             String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("失物招领记录编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ_RECORD, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getItemStatus(), LostFoundConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRecord(Long companyId, LostFoundRecord current, LostFoundRecord patch,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = recordMapper.update(null, Wrappers.<LostFoundRecord>lambdaUpdate()
                .set(LostFoundRecord::getSiteId, patch.getSiteId())
                .set(LostFoundRecord::getRecordType, patch.getRecordType())
                .set(LostFoundRecord::getItemCategory, patch.getItemCategory())
                .set(LostFoundRecord::getItemName, patch.getItemName())
                .set(LostFoundRecord::getItemDescription, patch.getItemDescription())
                .set(LostFoundRecord::getFoundLocationId, patch.getFoundLocationId())
                .set(LostFoundRecord::getFoundLocationSnapshot, patch.getFoundLocationSnapshot())
                .set(LostFoundRecord::getFoundAt, patch.getFoundAt())
                .set(LostFoundRecord::getOwnerEmployeeId, patch.getOwnerEmployeeId())
                .set(LostFoundRecord::getOwnerName, patch.getOwnerName())
                .set(LostFoundRecord::getRetentionUntil, patch.getRetentionUntil())
                .set(LostFoundRecord::getFileRelationId, patch.getFileRelationId())
                .set(LostFoundRecord::getRemark, patch.getRemark())
                .set(LostFoundRecord::getUpdatedAt, now)
                .eq(LostFoundRecord::getId, current.getId())
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(LostFoundRecord::getItemStatus, LostFoundConstants.ITEM_STATUS_REGISTERED));
        OptimisticLockUtils.checkUpdated(rows, RECORD_LABEL);
        auditTrail.logStatus(companyId, BIZ_RECORD, current.getId(), StatusLog.DIM_BUSINESS,
                current.getItemStatus(), current.getItemStatus(), LostFoundConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transitionRecord(Long companyId, Long id, String fromStatus, LostFoundRecord patch,
                                 String actionCode, String reason, OperatorContext operator,
                                 String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(patch, Wrappers.<LostFoundRecord>lambdaUpdate()
                .eq(LostFoundRecord::getId, id)
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(LostFoundRecord::getItemStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, RECORD_LABEL);
        auditTrail.logStatus(companyId, BIZ_RECORD, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getItemStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, id, companyId,
                operator.getOperatorId());
    }

    /** 提交认领：失物记录 STORED → CLAIM_PENDING 与认领申请落库同事务。 */
    @Transactional(rollbackFor = Exception.class)
    public Long submitClaim(Long companyId, LostFoundRecord recordPatch, LostFoundClaim claim,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = recordMapper.update(recordPatch, Wrappers.<LostFoundRecord>lambdaUpdate()
                .eq(LostFoundRecord::getId, recordPatch.getId())
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(LostFoundRecord::getItemStatus, LostFoundConstants.ITEM_STATUS_STORED));
        OptimisticLockUtils.checkUpdated(rows, RECORD_LABEL);
        claim.setCompanyId(companyId);
        claim.setCreatedAt(now);
        claim.setUpdatedAt(now);
        try {
            claimMapper.insert(claim);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("失物认领申请编号已存在");
        }
        auditTrail.logStatus(companyId, BIZ_RECORD, recordPatch.getId(), StatusLog.DIM_BUSINESS,
                LostFoundConstants.ITEM_STATUS_STORED, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING,
                LostFoundConstants.ACTION_CLAIM_SUBMIT, operator, null);
        auditTrail.logStatus(companyId, BIZ_CLAIM, claim.getId(), StatusLog.DIM_BUSINESS,
                null, claim.getClaimStatus(), LostFoundConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ_CLAIM, idempotencyKey, fingerprint, claim.getId(), companyId,
                operator.getOperatorId());
        return claim.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void transitionClaim(Long companyId, Long claimId, String fromStatus, LostFoundClaim patch,
                                String actionCode, String reason, OperatorContext operator,
                                String idempotencyKey, String fingerprint) {
        int rows = claimMapper.update(patch, Wrappers.<LostFoundClaim>lambdaUpdate()
                .eq(LostFoundClaim::getId, claimId)
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getClaimStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, CLAIM_LABEL);
        auditTrail.logStatus(companyId, BIZ_CLAIM, claimId, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getClaimStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ_CLAIM, idempotencyKey, fingerprint, claimId, companyId,
                operator.getOperatorId());
    }

    /**
     * 认领审批：APPROVED 仅更新认领申请并留审核痕迹；REJECTED 同步把失物记录从 CLAIM_PENDING 回退到 STORED。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reviewClaim(Long companyId, Long claimId, String claimNo, String fromStatus,
                            LostFoundClaim patch, String reviewFrom, String reviewTo, String reviewComment,
                            String actionCode, Long revertRecordId, LostFoundRecord revertRecordPatch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = claimMapper.update(patch, Wrappers.<LostFoundClaim>lambdaUpdate()
                .eq(LostFoundClaim::getId, claimId)
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getClaimStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, CLAIM_LABEL);
        String auditReason = truncate(reviewComment);
        if (revertRecordId != null && revertRecordPatch != null) {
            int recordRows = recordMapper.update(revertRecordPatch, Wrappers.<LostFoundRecord>lambdaUpdate()
                    .eq(LostFoundRecord::getId, revertRecordId)
                    .eq(LostFoundRecord::getCompanyId, companyId)
                    .eq(LostFoundRecord::getItemStatus, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));
            OptimisticLockUtils.checkUpdated(recordRows, RECORD_LABEL);
            auditTrail.logStatus(companyId, BIZ_RECORD, revertRecordId, StatusLog.DIM_BUSINESS,
                    LostFoundConstants.ITEM_STATUS_CLAIM_PENDING, revertRecordPatch.getItemStatus(),
                    LostFoundConstants.ACTION_CLAIM_REJECT, operator, auditReason);
        }
        auditTrail.logStatus(companyId, BIZ_CLAIM, claimId, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getClaimStatus(), actionCode, operator, auditReason);
        auditTrail.logStatus(companyId, BIZ_CLAIM, claimId, StatusLog.DIM_REVIEW,
                reviewFrom, reviewTo, actionCode, operator, auditReason);
        auditTrail.logReview(companyId, BIZ_CLAIM, claimId, claimNo, actionCode, fromStatus,
                patch.getClaimStatus(), operator, reviewComment, null);
        idempotencyGuard.record(BIZ_CLAIM, idempotencyKey, fingerprint, claimId, companyId,
                operator.getOperatorId());
    }

    /** 交付：认领申请 APPROVED → DELIVERED 与失物记录 CLAIM_PENDING → CLAIMED / RETURNED 同事务。 */
    @Transactional(rollbackFor = Exception.class)
    public void deliverClaim(Long companyId, Long claimId, LostFoundClaim claimPatch, Long recordId,
                             LostFoundRecord recordPatch, String actionCode, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = claimMapper.update(claimPatch, Wrappers.<LostFoundClaim>lambdaUpdate()
                .eq(LostFoundClaim::getId, claimId)
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getClaimStatus, LostFoundConstants.CLAIM_STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, CLAIM_LABEL);
        int recordRows = recordMapper.update(recordPatch, Wrappers.<LostFoundRecord>lambdaUpdate()
                .eq(LostFoundRecord::getId, recordId)
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(LostFoundRecord::getItemStatus, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));
        OptimisticLockUtils.checkUpdated(recordRows, RECORD_LABEL);
        String auditReason = truncate(reason);
        auditTrail.logStatus(companyId, BIZ_CLAIM, claimId, StatusLog.DIM_BUSINESS,
                LostFoundConstants.CLAIM_STATUS_APPROVED, claimPatch.getClaimStatus(), actionCode, operator,
                auditReason);
        auditTrail.logStatus(companyId, BIZ_RECORD, recordId, StatusLog.DIM_BUSINESS,
                LostFoundConstants.ITEM_STATUS_CLAIM_PENDING, recordPatch.getItemStatus(),
                LostFoundConstants.ACTION_CLAIM_DELIVER, operator, auditReason);
        idempotencyGuard.record(BIZ_CLAIM, idempotencyKey, fingerprint, claimId, companyId,
                operator.getOperatorId());
    }

    /** 取消认领：认领申请 SUBMITTED/VERIFIED → CANCELLED 与失物记录 CLAIM_PENDING → STORED 同事务。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancelClaim(Long companyId, Long claimId, String fromStatus, LostFoundClaim claimPatch,
                            Long recordId, LostFoundRecord recordPatch, String reason, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        int rows = claimMapper.update(claimPatch, Wrappers.<LostFoundClaim>lambdaUpdate()
                .eq(LostFoundClaim::getId, claimId)
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getClaimStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, CLAIM_LABEL);
        int recordRows = recordMapper.update(recordPatch, Wrappers.<LostFoundRecord>lambdaUpdate()
                .eq(LostFoundRecord::getId, recordId)
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(LostFoundRecord::getItemStatus, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));
        OptimisticLockUtils.checkUpdated(recordRows, RECORD_LABEL);
        String auditReason = truncate(reason);
        auditTrail.logStatus(companyId, BIZ_CLAIM, claimId, StatusLog.DIM_BUSINESS,
                fromStatus, claimPatch.getClaimStatus(), LostFoundConstants.ACTION_CANCEL, operator, auditReason);
        auditTrail.logStatus(companyId, BIZ_RECORD, recordId, StatusLog.DIM_BUSINESS,
                LostFoundConstants.ITEM_STATUS_CLAIM_PENDING, recordPatch.getItemStatus(),
                LostFoundConstants.ACTION_CLAIM_CANCEL, operator, auditReason);
        idempotencyGuard.record(BIZ_CLAIM, idempotencyKey, fingerprint, claimId, companyId,
                operator.getOperatorId());
    }

    public LostFoundRecord selectRecordInCompany(Long companyId, Long id) {
        return recordMapper.selectOne(Wrappers.<LostFoundRecord>lambdaQuery()
                .eq(LostFoundRecord::getId, id)
                .eq(LostFoundRecord::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public LostFoundClaim selectClaimInCompany(Long companyId, Long id) {
        return claimMapper.selectOne(Wrappers.<LostFoundClaim>lambdaQuery()
                .eq(LostFoundClaim::getId, id)
                .eq(LostFoundClaim::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
