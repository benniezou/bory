package com.bory.gad.vehicle.cost.service.impl;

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
import com.bory.gad.vehicle.cost.constants.VehicleMaintenanceConstants;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenance;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenanceLine;
import com.bory.gad.vehicle.cost.mapper.VehicleMaintenanceLineMapper;
import com.bory.gad.vehicle.cost.mapper.VehicleMaintenanceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 车辆维修保养单写事务（gad_vehicle_maintenance / gad_vehicle_maintenance_line）。
 *
 * <p>状态机：REGISTERED → CONFIRMED → IN_PROGRESS → WAITING_ACCEPTANCE → COMPLETED，
 * REGISTERED/CONFIRMED/IN_PROGRESS 可取消（CANCELLED）；CAS 以 maintenance_status 为条件。
 * 明细全量替换与主表金额更新同事务落库。
 */
@Service
public class VehicleMaintenanceTxService {

    static final String BIZ = VehicleMaintenanceConstants.BIZ_MAINTENANCE;

    private static final String LABEL = "GAD车辆维修保养单";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleMaintenanceMapper maintenanceMapper;

    private final VehicleMaintenanceLineMapper lineMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleMaintenanceTxService(VehicleMaintenanceMapper maintenanceMapper,
                                       VehicleMaintenanceLineMapper lineMapper,
                                       AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.maintenanceMapper = maintenanceMapper;
        this.lineMapper = lineMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleMaintenance record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            maintenanceMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("维修保养单号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getMaintenanceStatus(), VehicleMaintenanceConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEditable(Long companyId, VehicleMaintenance current, VehicleMaintenance patch,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = maintenanceMapper.update(null, Wrappers.<VehicleMaintenance>lambdaUpdate()
                .set(VehicleMaintenance::getSiteId, patch.getSiteId())
                .set(VehicleMaintenance::getVehicleId, patch.getVehicleId())
                .set(VehicleMaintenance::getMaintenanceType, patch.getMaintenanceType())
                .set(VehicleMaintenance::getMaintenanceSource, patch.getMaintenanceSource())
                .set(VehicleMaintenance::getSourceRecordId, patch.getSourceRecordId())
                .set(VehicleMaintenance::getMaintenanceTitle, patch.getMaintenanceTitle())
                .set(VehicleMaintenance::getProblemDescription, patch.getProblemDescription())
                .set(VehicleMaintenance::getMaintenanceVendorId, patch.getMaintenanceVendorId())
                .set(VehicleMaintenance::getMaintenanceVendorName, patch.getMaintenanceVendorName())
                .set(VehicleMaintenance::getPlannedStartAt, patch.getPlannedStartAt())
                .set(VehicleMaintenance::getActualStartAt, patch.getActualStartAt())
                .set(VehicleMaintenance::getActualEndAt, patch.getActualEndAt())
                .set(VehicleMaintenance::getMileageReading, patch.getMileageReading())
                .set(VehicleMaintenance::getOperatingHours, patch.getOperatingHours())
                .set(VehicleMaintenance::getMaintenanceAmount, patch.getMaintenanceAmount())
                .set(VehicleMaintenance::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleMaintenance::getVehicleUnavailable, patch.getVehicleUnavailable())
                .set(VehicleMaintenance::getRemark, patch.getRemark())
                .set(VehicleMaintenance::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleMaintenance::getId, current.getId())
                .eq(VehicleMaintenance::getCompanyId, companyId)
                .eq(VehicleMaintenance::getMaintenanceStatus, current.getMaintenanceStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getMaintenanceStatus(), current.getMaintenanceStatus(),
                VehicleMaintenanceConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceLines(Long companyId, VehicleMaintenance current, List<VehicleMaintenanceLine> lines,
                             BigDecimal maintenanceAmount, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        int rows = maintenanceMapper.update(null, Wrappers.<VehicleMaintenance>lambdaUpdate()
                .set(VehicleMaintenance::getMaintenanceAmount, maintenanceAmount)
                .set(VehicleMaintenance::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleMaintenance::getId, current.getId())
                .eq(VehicleMaintenance::getCompanyId, companyId)
                .eq(VehicleMaintenance::getMaintenanceStatus, current.getMaintenanceStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<VehicleMaintenanceLine>lambdaQuery()
                .eq(VehicleMaintenanceLine::getMaintenanceId, current.getId()));
        LocalDateTime now = LocalDateTime.now();
        if (lines != null) {
            for (VehicleMaintenanceLine line : lines) {
                line.setId(null);
                line.setMaintenanceId(current.getId());
                line.setCreatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getMaintenanceStatus(), current.getMaintenanceStatus(),
                VehicleMaintenanceConstants.ACTION_LINE_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleMaintenance patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = maintenanceMapper.update(null, Wrappers.<VehicleMaintenance>lambdaUpdate()
                .set(VehicleMaintenance::getMaintenanceStatus, patch.getMaintenanceStatus())
                .set(patch.getActualStartAt() != null, VehicleMaintenance::getActualStartAt,
                        patch.getActualStartAt())
                .set(patch.getActualEndAt() != null, VehicleMaintenance::getActualEndAt, patch.getActualEndAt())
                .set(patch.getAcceptedBy() != null, VehicleMaintenance::getAcceptedBy, patch.getAcceptedBy())
                .set(patch.getAcceptedAt() != null, VehicleMaintenance::getAcceptedAt, patch.getAcceptedAt())
                .set(VehicleMaintenance::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleMaintenance::getId, id)
                .eq(VehicleMaintenance::getCompanyId, companyId)
                .eq(VehicleMaintenance::getMaintenanceStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getMaintenanceStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleMaintenance> selectPage(Page<VehicleMaintenance> page,
                                                LambdaQueryWrapper<VehicleMaintenance> wrapper) {
        return maintenanceMapper.selectPage(page, wrapper);
    }

    public VehicleMaintenance selectInCompany(Long companyId, Long id) {
        return maintenanceMapper.selectOne(Wrappers.<VehicleMaintenance>lambdaQuery()
                .eq(VehicleMaintenance::getId, id)
                .eq(VehicleMaintenance::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<VehicleMaintenanceLine> listLines(Long maintenanceId) {
        List<VehicleMaintenanceLine> lines = lineMapper.selectList(Wrappers.<VehicleMaintenanceLine>lambdaQuery()
                .eq(VehicleMaintenanceLine::getMaintenanceId, maintenanceId)
                .orderByAsc(VehicleMaintenanceLine::getLineNo)
                .orderByAsc(VehicleMaintenanceLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
