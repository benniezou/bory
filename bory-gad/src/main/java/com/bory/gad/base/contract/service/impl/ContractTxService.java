package com.bory.gad.base.contract.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.contract.constants.ContractConstants;
import com.bory.gad.base.contract.domain.Contract;
import com.bory.gad.base.contract.domain.ContractVersion;
import com.bory.gad.base.contract.mapper.ContractMapper;
import com.bory.gad.base.contract.mapper.ContractVersionMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政合同写事务。
 *
 * <p>合同主档、版本记录、状态日志与幂等键同事务落库：主档 CAS 失败或版本唯一键冲突时整体回滚，
 * 幂等键随之释放，允许重试。
 */
@Service
public class ContractTxService {

    static final String BIZ = ContractConstants.BIZ_TYPE;

    private static final String LABEL = "行政合同";

    private static final String LABEL_VERSION = "合同版本";

    /** gad_status_log.reason 为 VARCHAR(500)，超长原因截断后再落审计，避免严格模式写失败。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ContractMapper contractMapper;

    private final ContractVersionMapper versionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ContractTxService(ContractMapper contractMapper, ContractVersionMapper versionMapper,
                             AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.contractMapper = contractMapper;
        this.versionMapper = versionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Contract contract, ContractVersion version, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        contract.setCreatedAt(now);
        contract.setCreatedBy(operator.getOperatorId());
        contract.setUpdatedAt(now);
        contract.setUpdatedBy(operator.getOperatorId());
        contractMapper.insert(contract);
        version.setCompanyId(contract.getCompanyId());
        version.setContractId(contract.getId());
        if (version.getVersionNo() == null) {
            version.setVersionNo(1);
        }
        version.setCreatedAt(now);
        versionMapper.insert(version);
        auditTrail.logStatus(contract.getCompanyId(), BIZ, contract.getId(), StatusLog.DIM_BUSINESS,
                null, contract.getStatus(), ContractConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, contract.getId(),
                contract.getCompanyId(), operator.getOperatorId());
        return contract.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, Contract patch, ContractVersion version, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = contractMapper.update(patch, Wrappers.<Contract>lambdaUpdate()
                .eq(Contract::getId, patch.getId())
                .eq(Contract::getCompanyId, companyId)
                .eq(Contract::getStatus, ContractConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        version.setCompanyId(companyId);
        version.setContractId(patch.getId());
        version.setCreatedAt(now);
        versionMapper.insert(version);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 状态流转：主档 CAS（id + companyId + fromStatus）+ 可选版本追加 + 审核落版本行 + 状态/审核留痕 + 幂等。
     *
     * @param version 仅终止等需要追加版本的转换传入，其余为 null
     */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, Contract patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, ContractVersion version,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = contractMapper.update(patch, Wrappers.<Contract>lambdaUpdate()
                .eq(Contract::getId, id)
                .eq(Contract::getCompanyId, companyId)
                .eq(Contract::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        if (version != null) {
            version.setCompanyId(companyId);
            version.setContractId(id);
            version.setCreatedAt(now);
            versionMapper.insert(version);
        }
        String auditReason = truncate(reason, STATUS_REASON_MAX_LENGTH);
        if (reviewTo != null) {
            ContractVersion versionPatch = new ContractVersion();
            versionPatch.setReviewerId(operator.getOperatorId());
            versionPatch.setReviewedAt(now);
            versionPatch.setReviewResult(reviewTo);
            versionPatch.setReviewComment(reason);
            int versionRows = versionMapper.update(versionPatch, Wrappers.<ContractVersion>lambdaUpdate()
                    .eq(ContractVersion::getContractId, id)
                    .eq(ContractVersion::getCompanyId, companyId)
                    .isNull(ContractVersion::getReviewResult));
            OptimisticLockUtils.checkUpdated(versionRows, LABEL_VERSION);
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, auditReason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, auditReason);
            auditTrail.logReview(companyId, BIZ, id, patch.getContractCode(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public Contract selectInCompany(Long companyId, Long id) {
        return contractMapper.selectOne(Wrappers.<Contract>lambdaQuery()
                .eq(Contract::getId, id)
                .eq(Contract::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
