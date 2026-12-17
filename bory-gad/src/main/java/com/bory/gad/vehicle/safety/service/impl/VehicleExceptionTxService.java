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
import com.bory.gad.vehicle.safety.constants.VehicleExceptionConstants;
import com.bory.gad.vehicle.safety.domain.VehicleException;
import com.bory.gad.vehicle.safety.mapper.VehicleExceptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆异常写事务（gad_vehicle_exception）。
 *
 * <p>状态机：OPEN → PROCESSING → RESOLVED → CLOSED；CAS 以 handling_status 为条件，
 * CLOSED 为终态。表无 remark 列。
 */
@Service
public class VehicleExceptionTxService {

    static final String BIZ = VehicleExceptionConstants.BIZ_EXCEPTION;

    private static final String LABEL = "GAD车辆异常记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleExceptionMapper exceptionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleExceptionTxService(VehicleExceptionMapper exceptionMapper, AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.exceptionMapper = exceptionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleException record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            exceptionMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("异常记录编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getHandlingStatus(), VehicleExceptionConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEditable(Long companyId, VehicleException current, VehicleException patch,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<VehicleException>lambdaUpdate()
                .set(VehicleException::getSiteId, patch.getSiteId())
                .set(VehicleException::getVehicleId, patch.getVehicleId())
                .set(VehicleException::getTripId, patch.getTripId())
                .set(VehicleException::getCheckRecordId, patch.getCheckRecordId())
                .set(VehicleException::getExceptionType, patch.getExceptionType())
                .set(VehicleException::getSeverityLevel, patch.getSeverityLevel())
                .set(VehicleException::getExceptionAt, patch.getExceptionAt())
                .set(VehicleException::getExceptionDescription, patch.getExceptionDescription())
                .set(VehicleException::getStopVehicle, patch.getStopVehicle())
                .set(VehicleException::getMaintenanceId, patch.getMaintenanceId())
                .set(VehicleException::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleException::getId, current.getId())
                .eq(VehicleException::getCompanyId, companyId)
                .eq(VehicleException::getHandlingStatus, current.getHandlingStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getHandlingStatus(), current.getHandlingStatus(),
                VehicleExceptionConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleException patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<VehicleException>lambdaUpdate()
                .set(VehicleException::getHandlingStatus, patch.getHandlingStatus())
                .set(patch.getResponsibleId() != null, VehicleException::getResponsibleId,
                        patch.getResponsibleId())
                .set(patch.getResolvedAt() != null, VehicleException::getResolvedAt, patch.getResolvedAt())
                .set(patch.getResolution() != null, VehicleException::getResolution, patch.getResolution())
                .set(VehicleException::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleException::getId, id)
                .eq(VehicleException::getCompanyId, companyId)
                .eq(VehicleException::getHandlingStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getHandlingStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleException> selectPage(Page<VehicleException> page,
                                              LambdaQueryWrapper<VehicleException> wrapper) {
        return exceptionMapper.selectPage(page, wrapper);
    }

    public VehicleException selectInCompany(Long companyId, Long id) {
        return exceptionMapper.selectOne(Wrappers.<VehicleException>lambdaQuery()
                .eq(VehicleException::getId, id)
                .eq(VehicleException::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
