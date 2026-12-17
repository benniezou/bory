package com.bory.gad.vehicle.operation.service.impl;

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
import com.bory.gad.vehicle.operation.constants.VehicleEnergyConstants;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import com.bory.gad.vehicle.operation.mapper.VehicleEnergyRecordMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆能源补给记录写事务（gad_vehicle_energy_record）。
 *
 * <p>状态机：DRAFT（草稿）→ CONFIRMED（已确认）→ REVERSED（已冲销，不可再改）；
 * CAS 以 record_status 为条件（该表无 version / updated_at 列）。唯一约束：
 * (company_id, energy_record_no) 与 (company_id, source_type, external_transaction_no)。
 */
@Service
public class VehicleEnergyTxService {

    static final String BIZ = VehicleEnergyConstants.BIZ_ENERGY;

    private static final String LABEL = "GAD车辆能源记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleEnergyRecordMapper energyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleEnergyTxService(VehicleEnergyRecordMapper energyMapper, AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard) {
        this.energyMapper = energyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleEnergyRecord record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        record.setCreatedAt(LocalDateTime.now());
        try {
            energyMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("能源记录编号已存在或外部交易流水号重复");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getRecordStatus(), VehicleEnergyConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, VehicleEnergyRecord current, VehicleEnergyRecord patch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows;
        try {
            rows = energyMapper.update(null, Wrappers.<VehicleEnergyRecord>lambdaUpdate()
                    .set(VehicleEnergyRecord::getSiteId, patch.getSiteId())
                    .set(VehicleEnergyRecord::getVehicleId, patch.getVehicleId())
                    .set(VehicleEnergyRecord::getEnergyType, patch.getEnergyType())
                    .set(VehicleEnergyRecord::getSupplyAt, patch.getSupplyAt())
                    .set(VehicleEnergyRecord::getSupplierId, patch.getSupplierId())
                    .set(VehicleEnergyRecord::getSupplierName, patch.getSupplierName())
                    .set(VehicleEnergyRecord::getQuantity, patch.getQuantity())
                    .set(VehicleEnergyRecord::getUnitCode, patch.getUnitCode())
                    .set(VehicleEnergyRecord::getUnitPrice, patch.getUnitPrice())
                    .set(VehicleEnergyRecord::getTotalAmount, patch.getTotalAmount())
                    .set(VehicleEnergyRecord::getCurrencyCode, patch.getCurrencyCode())
                    .set(VehicleEnergyRecord::getMileageReading, patch.getMileageReading())
                    .set(VehicleEnergyRecord::getOperatingHours, patch.getOperatingHours())
                    .set(VehicleEnergyRecord::getEnergyCardNo, patch.getEnergyCardNo())
                    .set(VehicleEnergyRecord::getExternalTransactionNo, patch.getExternalTransactionNo())
                    .set(VehicleEnergyRecord::getSourceType, patch.getSourceType())
                    .set(VehicleEnergyRecord::getRemark, patch.getRemark())
                    .eq(VehicleEnergyRecord::getId, current.getId())
                    .eq(VehicleEnergyRecord::getCompanyId, companyId)
                    .eq(VehicleEnergyRecord::getRecordStatus, VehicleEnergyConstants.STATUS_DRAFT));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("外部交易流水号已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRecordStatus(), current.getRecordStatus(), VehicleEnergyConstants.ACTION_UPDATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleEnergyRecord patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = energyMapper.update(null, Wrappers.<VehicleEnergyRecord>lambdaUpdate()
                .set(VehicleEnergyRecord::getRecordStatus, patch.getRecordStatus())
                .eq(VehicleEnergyRecord::getId, id)
                .eq(VehicleEnergyRecord::getCompanyId, companyId)
                .eq(VehicleEnergyRecord::getRecordStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getRecordStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleEnergyRecord> selectPage(Page<VehicleEnergyRecord> page,
                                                 LambdaQueryWrapper<VehicleEnergyRecord> wrapper) {
        return energyMapper.selectPage(page, wrapper);
    }

    public VehicleEnergyRecord selectInCompany(Long companyId, Long id) {
        return energyMapper.selectOne(Wrappers.<VehicleEnergyRecord>lambdaQuery()
                .eq(VehicleEnergyRecord::getId, id)
                .eq(VehicleEnergyRecord::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
