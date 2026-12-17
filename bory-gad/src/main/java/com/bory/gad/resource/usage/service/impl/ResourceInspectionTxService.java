package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceInspection;
import com.bory.gad.resource.usage.mapper.ResourceInspectionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 办公资源检查记录写事务：创建/修改/取消、审计与幂等键同事务；
 * 任意 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceInspectionTxService {

    static final String BIZ = UsageConstants.BIZ_INSPECTION;

    private static final String INSPECTION_LABEL = "GAD办公资源检查记录";

    private final ResourceInspectionMapper inspectionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceInspectionTxService(ResourceInspectionMapper inspectionMapper, AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.inspectionMapper = inspectionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceInspection inspection, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        inspection.setStatus(UsageConstants.INSPECTION_STATUS_COMPLETED);
        inspection.setCreatedAt(LocalDateTime.now());
        try {
            inspectionMapper.insert(inspection);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查单号已存在");
        }
        auditTrail.logStatus(inspection.getCompanyId(), BIZ, inspection.getId(), StatusLog.DIM_BUSINESS,
                null, UsageConstants.INSPECTION_STATUS_COMPLETED, UsageConstants.ACTION_CREATE, operator,
                null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, inspection.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
        return inspection.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceInspection current, ResourceInspection patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = inspectionMapper.update(null, Wrappers.<ResourceInspection>lambdaUpdate()
                .set(ResourceInspection::getInspectionType, patch.getInspectionType())
                .set(ResourceInspection::getPlannedAt, patch.getPlannedAt())
                .set(ResourceInspection::getInspectedAt, patch.getInspectedAt())
                .set(ResourceInspection::getInspectorId, patch.getInspectorId())
                .set(ResourceInspection::getResultStatus, patch.getResultStatus())
                .set(ResourceInspection::getFindingDescription, patch.getFindingDescription())
                .set(ResourceInspection::getCorrectiveAction, patch.getCorrectiveAction())
                .set(ResourceInspection::getNextInspectionAt, patch.getNextInspectionAt())
                .set(ResourceInspection::getRuleVersion, patch.getRuleVersion())
                .eq(ResourceInspection::getId, current.getId())
                .eq(ResourceInspection::getCompanyId, current.getCompanyId())
                .eq(ResourceInspection::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, INSPECTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceInspection current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = inspectionMapper.update(null, Wrappers.<ResourceInspection>lambdaUpdate()
                .set(ResourceInspection::getStatus, UsageConstants.INSPECTION_STATUS_CANCELLED)
                .eq(ResourceInspection::getId, current.getId())
                .eq(ResourceInspection::getCompanyId, current.getCompanyId())
                .eq(ResourceInspection::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, INSPECTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), UsageConstants.INSPECTION_STATUS_CANCELLED,
                UsageConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= UsageConstants.AUDIT_REASON_MAX_LEN
                ? value : value.substring(0, UsageConstants.AUDIT_REASON_MAX_LEN);
    }
}
