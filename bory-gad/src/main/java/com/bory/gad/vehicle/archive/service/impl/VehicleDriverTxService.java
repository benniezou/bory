package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 驾驶员档案写事务。
 *
 * <p>主档状态流转、状态留痕与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class VehicleDriverTxService {

    static final String BIZ = VehicleDriverConstants.BIZ_TYPE;

    private static final String LABEL = "GAD驾驶员档案";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleDriverMapper driverMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleDriverTxService(VehicleDriverMapper driverMapper, AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard) {
        this.driverMapper = driverMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleDriver driver, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        driver.setCreatedBy(operator.getOperatorId());
        driver.setCreatedAt(now);
        driver.setUpdatedAt(now);
        try {
            driverMapper.insert(driver);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该员工已存在驾驶员档案");
        }
        auditTrail.logStatus(driver.getCompanyId(), BIZ, driver.getId(), StatusLog.DIM_BUSINESS,
                null, driver.getDriverStatus(), VehicleDriverConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, driver.getId(), driver.getCompanyId(),
                operator.getOperatorId());
        return driver.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateActiveOrSuspended(Long companyId, VehicleDriver current, VehicleDriver patch,
                                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = driverMapper.update(null, Wrappers.<VehicleDriver>lambdaUpdate()
                .set(VehicleDriver::getSiteId, patch.getSiteId())
                .set(VehicleDriver::getEmployeeId, patch.getEmployeeId())
                .set(VehicleDriver::getEmployeeName, patch.getEmployeeName())
                .set(VehicleDriver::getEmployeeNo, patch.getEmployeeNo())
                .set(VehicleDriver::getDepartmentId, patch.getDepartmentId())
                .set(VehicleDriver::getDriverType, patch.getDriverType())
                .set(VehicleDriver::getMobile, patch.getMobile())
                .set(VehicleDriver::getQualificationStatus, patch.getQualificationStatus())
                .set(VehicleDriver::getEffectiveFrom, patch.getEffectiveFrom())
                .set(VehicleDriver::getEffectiveTo, patch.getEffectiveTo())
                .set(VehicleDriver::getRemark, patch.getRemark())
                .set(VehicleDriver::getUpdatedAt, now)
                .eq(VehicleDriver::getId, current.getId())
                .eq(VehicleDriver::getCompanyId, companyId)
                .ne(VehicleDriver::getDriverStatus, VehicleDriverConstants.STATUS_INACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getDriverStatus(), current.getDriverStatus(),
                VehicleDriverConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleDriver patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = driverMapper.update(patch, Wrappers.<VehicleDriver>lambdaUpdate()
                .eq(VehicleDriver::getId, id)
                .eq(VehicleDriver::getCompanyId, companyId)
                .eq(VehicleDriver::getDriverStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getDriverStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public VehicleDriver selectInCompany(Long companyId, Long id) {
        return driverMapper.selectOne(Wrappers.<VehicleDriver>lambdaQuery()
                .eq(VehicleDriver::getId, id)
                .eq(VehicleDriver::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
