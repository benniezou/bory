package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleInspectionConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInspection;
import com.bory.gad.vehicle.archive.mapper.VehicleInspectionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆年检记录写事务。
 *
 * <p>检验记录落库、整改状态流转、状态留痕与幂等键同事务；CAS 失败整体回滚并释放幂等键。
 */
@Service
public class VehicleInspectionTxService {

    static final String BIZ = VehicleInspectionConstants.BIZ_TYPE;

    private static final String LABEL = "GAD车辆年检记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleInspectionMapper inspectionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleInspectionTxService(VehicleInspectionMapper inspectionMapper, AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.inspectionMapper = inspectionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleInspection inspection, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        inspection.setCreatedAt(LocalDateTime.now());
        inspectionMapper.insert(inspection);
        auditTrail.logStatus(inspection.getCompanyId(), BIZ, inspection.getId(), StatusLog.DIM_BUSINESS,
                null, inspection.getRectificationStatus(), VehicleInspectionConstants.ACTION_CREATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, inspection.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
        return inspection.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void rectify(Long companyId, Long id, String remark, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        VehicleInspection patch = new VehicleInspection();
        patch.setRectificationStatus(VehicleInspectionConstants.RECTIFICATION_COMPLETED);
        int rows = inspectionMapper.update(patch, Wrappers.<VehicleInspection>lambdaUpdate()
                .eq(VehicleInspection::getId, id)
                .eq(VehicleInspection::getCompanyId, companyId)
                .eq(VehicleInspection::getRectificationStatus, VehicleInspectionConstants.RECTIFICATION_PENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                VehicleInspectionConstants.RECTIFICATION_PENDING, VehicleInspectionConstants.RECTIFICATION_COMPLETED,
                VehicleInspectionConstants.ACTION_RECTIFY, operator, truncate(remark));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public VehicleInspection selectInCompany(Long companyId, Long id) {
        return inspectionMapper.selectOne(Wrappers.<VehicleInspection>lambdaQuery()
                .eq(VehicleInspection::getId, id)
                .eq(VehicleInspection::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
