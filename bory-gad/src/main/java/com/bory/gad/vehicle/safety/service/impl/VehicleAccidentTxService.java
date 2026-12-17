package com.bory.gad.vehicle.safety.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.safety.constants.VehicleAccidentConstants;
import com.bory.gad.vehicle.safety.domain.VehicleAccident;
import com.bory.gad.vehicle.safety.mapper.VehicleAccidentMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆事故记录写事务（gad_vehicle_accident）。
 *
 * <p>状态机：REPORTED → INVESTIGATING → PROCESSING → RESOLVED → CLOSED；
 * CAS 以 handling_status 为条件，CLOSED 为终态。
 */
@Service
public class VehicleAccidentTxService {

    static final String BIZ = VehicleAccidentConstants.BIZ_ACCIDENT;

    private static final String LABEL = "GAD车辆事故记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleAccidentMapper accidentMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleAccidentTxService(VehicleAccidentMapper accidentMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.accidentMapper = accidentMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleAccident record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            accidentMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("事故记录编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getHandlingStatus(), VehicleAccidentConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEditable(Long companyId, VehicleAccident current, VehicleAccident patch,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = accidentMapper.update(null, Wrappers.<VehicleAccident>lambdaUpdate()
                .set(VehicleAccident::getSiteId, patch.getSiteId())
                .set(VehicleAccident::getVehicleId, patch.getVehicleId())
                .set(VehicleAccident::getDriverId, patch.getDriverId())
                .set(VehicleAccident::getTripId, patch.getTripId())
                .set(VehicleAccident::getAccidentAt, patch.getAccidentAt())
                .set(VehicleAccident::getAccidentLocation, patch.getAccidentLocation())
                .set(VehicleAccident::getAccidentType, patch.getAccidentType())
                .set(VehicleAccident::getSeverityLevel, patch.getSeverityLevel())
                .set(VehicleAccident::getAccidentDescription, patch.getAccidentDescription())
                .set(VehicleAccident::getInjuryDescription, patch.getInjuryDescription())
                .set(VehicleAccident::getPropertyLossAmount, patch.getPropertyLossAmount())
                .set(VehicleAccident::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleAccident::getResponsibilityType, patch.getResponsibilityType())
                .set(VehicleAccident::getFileRelationId, patch.getFileRelationId())
                .set(VehicleAccident::getRemark, patch.getRemark())
                .set(VehicleAccident::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleAccident::getId, current.getId())
                .eq(VehicleAccident::getCompanyId, companyId)
                .eq(VehicleAccident::getHandlingStatus, current.getHandlingStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getHandlingStatus(), current.getHandlingStatus(),
                VehicleAccidentConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleAccident patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = accidentMapper.update(null, Wrappers.<VehicleAccident>lambdaUpdate()
                .set(VehicleAccident::getHandlingStatus, patch.getHandlingStatus())
                .set(patch.getInvestigationResult() != null, VehicleAccident::getInvestigationResult,
                        patch.getInvestigationResult())
                .set(patch.getCorrectiveAction() != null, VehicleAccident::getCorrectiveAction,
                        patch.getCorrectiveAction())
                .set(patch.getHandledBy() != null, VehicleAccident::getHandledBy, patch.getHandledBy())
                .set(patch.getClosedAt() != null, VehicleAccident::getClosedAt, patch.getClosedAt())
                .set(VehicleAccident::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleAccident::getId, id)
                .eq(VehicleAccident::getCompanyId, companyId)
                .eq(VehicleAccident::getHandlingStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getHandlingStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleAccident> selectPage(Page<VehicleAccident> page,
                                             LambdaQueryWrapper<VehicleAccident> wrapper) {
        return accidentMapper.selectPage(page, wrapper);
    }

    public VehicleAccident selectInCompany(Long companyId, Long id) {
        return accidentMapper.selectOne(Wrappers.<VehicleAccident>lambdaQuery()
                .eq(VehicleAccident::getId, id)
                .eq(VehicleAccident::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
