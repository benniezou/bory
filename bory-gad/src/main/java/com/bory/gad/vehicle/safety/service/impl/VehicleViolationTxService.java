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
import com.bory.gad.vehicle.safety.constants.VehicleViolationConstants;
import com.bory.gad.vehicle.safety.domain.VehicleViolation;
import com.bory.gad.vehicle.safety.mapper.VehicleViolationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆违章记录写事务（gad_vehicle_violation）。
 *
 * <p>状态机：UNPROCESSED/DISPUTED → PROCESSING → COMPLETED；UNPROCESSED/PROCESSING → DISPUTED；
 * UNPROCESSED/PROCESSING/DISPUTED → CANCELLED；CAS 以 handling_status 为条件（该表无 updated_at 列）。
 */
@Service
public class VehicleViolationTxService {

    static final String BIZ = VehicleViolationConstants.BIZ_VIOLATION;

    private static final String LABEL = "GAD车辆违章记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleViolationMapper violationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleViolationTxService(VehicleViolationMapper violationMapper, AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.violationMapper = violationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleViolation record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        record.setCreatedAt(LocalDateTime.now());
        try {
            violationMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("违章记录编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getHandlingStatus(), VehicleViolationConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEditable(Long companyId, VehicleViolation current, VehicleViolation patch,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = violationMapper.update(null, Wrappers.<VehicleViolation>lambdaUpdate()
                .set(VehicleViolation::getSiteId, patch.getSiteId())
                .set(VehicleViolation::getVehicleId, patch.getVehicleId())
                .set(VehicleViolation::getDriverId, patch.getDriverId())
                .set(VehicleViolation::getTripId, patch.getTripId())
                .set(VehicleViolation::getViolationAt, patch.getViolationAt())
                .set(VehicleViolation::getViolationLocation, patch.getViolationLocation())
                .set(VehicleViolation::getViolationType, patch.getViolationType())
                .set(VehicleViolation::getViolationDescription, patch.getViolationDescription())
                .set(VehicleViolation::getPenaltyAmount, patch.getPenaltyAmount())
                .set(VehicleViolation::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleViolation::getPenaltyPoints, patch.getPenaltyPoints())
                .set(VehicleViolation::getResponsibilityType, patch.getResponsibilityType())
                .set(VehicleViolation::getExpenseId, patch.getExpenseId())
                .set(VehicleViolation::getFileRelationId, patch.getFileRelationId())
                .set(VehicleViolation::getRemark, patch.getRemark())
                .eq(VehicleViolation::getId, current.getId())
                .eq(VehicleViolation::getCompanyId, companyId)
                .eq(VehicleViolation::getHandlingStatus, current.getHandlingStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getHandlingStatus(), current.getHandlingStatus(),
                VehicleViolationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleViolation patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = violationMapper.update(null, Wrappers.<VehicleViolation>lambdaUpdate()
                .set(VehicleViolation::getHandlingStatus, patch.getHandlingStatus())
                .set(patch.getHandledBy() != null, VehicleViolation::getHandledBy, patch.getHandledBy())
                .set(patch.getHandledAt() != null, VehicleViolation::getHandledAt, patch.getHandledAt())
                .eq(VehicleViolation::getId, id)
                .eq(VehicleViolation::getCompanyId, companyId)
                .eq(VehicleViolation::getHandlingStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getHandlingStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleViolation> selectPage(Page<VehicleViolation> page,
                                              LambdaQueryWrapper<VehicleViolation> wrapper) {
        return violationMapper.selectPage(page, wrapper);
    }

    public VehicleViolation selectInCompany(Long companyId, Long id) {
        return violationMapper.selectOne(Wrappers.<VehicleViolation>lambdaQuery()
                .eq(VehicleViolation::getId, id)
                .eq(VehicleViolation::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
