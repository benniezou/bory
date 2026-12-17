package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleDocumentConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDocument;
import com.bory.gad.vehicle.archive.mapper.VehicleDocumentMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆证照档案写事务。
 *
 * <p>主档状态流转、状态留痕与幂等键同事务；所有 CAS 失败整体回滚并释放幂等键。
 */
@Service
public class VehicleDocumentTxService {

    static final String BIZ = VehicleDocumentConstants.BIZ_TYPE;

    private static final String LABEL = "GAD车辆证照";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleDocumentMapper documentMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleDocumentTxService(VehicleDocumentMapper documentMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.documentMapper = documentMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleDocument document, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        documentMapper.insert(document);
        auditTrail.logStatus(document.getCompanyId(), BIZ, document.getId(), StatusLog.DIM_BUSINESS,
                null, document.getDocumentStatus(), VehicleDocumentConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, document.getId(),
                document.getCompanyId(), operator.getOperatorId());
        return document.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateNotRevoked(Long companyId, VehicleDocument current, VehicleDocument patch,
                                 OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = documentMapper.update(null, Wrappers.<VehicleDocument>lambdaUpdate()
                .set(VehicleDocument::getDocumentType, patch.getDocumentType())
                .set(VehicleDocument::getDocumentNo, patch.getDocumentNo())
                .set(VehicleDocument::getDocumentName, patch.getDocumentName())
                .set(VehicleDocument::getIssuingAuthority, patch.getIssuingAuthority())
                .set(VehicleDocument::getIssueDate, patch.getIssueDate())
                .set(VehicleDocument::getExpiryDate, patch.getExpiryDate())
                .set(VehicleDocument::getFileRelationId, patch.getFileRelationId())
                .set(VehicleDocument::getRemark, patch.getRemark())
                .set(VehicleDocument::getUpdatedAt, now)
                .eq(VehicleDocument::getId, current.getId())
                .eq(VehicleDocument::getCompanyId, companyId)
                .ne(VehicleDocument::getDocumentStatus, VehicleDocumentConstants.STATUS_REVOKED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getDocumentStatus(), current.getDocumentStatus(),
                VehicleDocumentConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleDocument patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = documentMapper.update(patch, Wrappers.<VehicleDocument>lambdaUpdate()
                .eq(VehicleDocument::getId, id)
                .eq(VehicleDocument::getCompanyId, companyId)
                .eq(VehicleDocument::getDocumentStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getDocumentStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public VehicleDocument selectInCompany(Long companyId, Long id) {
        return documentMapper.selectOne(Wrappers.<VehicleDocument>lambdaQuery()
                .eq(VehicleDocument::getId, id)
                .eq(VehicleDocument::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
