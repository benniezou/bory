package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleInsuranceConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInsurance;
import com.bory.gad.vehicle.archive.mapper.VehicleInsuranceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆保险记录写事务。
 *
 * <p>主档状态流转、状态留痕与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class VehicleInsuranceTxService {

    static final String BIZ = VehicleInsuranceConstants.BIZ_TYPE;

    private static final String LABEL = "GAD车辆保险";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleInsuranceMapper insuranceMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleInsuranceTxService(VehicleInsuranceMapper insuranceMapper, AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.insuranceMapper = insuranceMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleInsurance insurance, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        insurance.setCreatedBy(operator.getOperatorId());
        insurance.setCreatedAt(now);
        insurance.setUpdatedAt(now);
        try {
            insuranceMapper.insert(insurance);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("保单号已存在");
        }
        auditTrail.logStatus(insurance.getCompanyId(), BIZ, insurance.getId(), StatusLog.DIM_BUSINESS,
                null, insurance.getInsuranceStatus(), VehicleInsuranceConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, insurance.getId(),
                insurance.getCompanyId(), operator.getOperatorId());
        return insurance.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateActive(Long companyId, VehicleInsurance current, VehicleInsurance patch,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = insuranceMapper.update(null, Wrappers.<VehicleInsurance>lambdaUpdate()
                .set(VehicleInsurance::getInsuranceType, patch.getInsuranceType())
                .set(VehicleInsurance::getInsuranceCompany, patch.getInsuranceCompany())
                .set(VehicleInsurance::getPolicyNo, patch.getPolicyNo())
                .set(VehicleInsurance::getInsuredAmount, patch.getInsuredAmount())
                .set(VehicleInsurance::getPremiumAmount, patch.getPremiumAmount())
                .set(VehicleInsurance::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleInsurance::getEffectiveFrom, patch.getEffectiveFrom())
                .set(VehicleInsurance::getEffectiveTo, patch.getEffectiveTo())
                .set(VehicleInsurance::getFileRelationId, patch.getFileRelationId())
                .set(VehicleInsurance::getRemark, patch.getRemark())
                .set(VehicleInsurance::getUpdatedAt, now)
                .eq(VehicleInsurance::getId, current.getId())
                .eq(VehicleInsurance::getCompanyId, companyId)
                .eq(VehicleInsurance::getInsuranceStatus, VehicleInsuranceConstants.STATUS_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getInsuranceStatus(), current.getInsuranceStatus(),
                VehicleInsuranceConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleInsurance patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = insuranceMapper.update(patch, Wrappers.<VehicleInsurance>lambdaUpdate()
                .eq(VehicleInsurance::getId, id)
                .eq(VehicleInsurance::getCompanyId, companyId)
                .eq(VehicleInsurance::getInsuranceStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getInsuranceStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public VehicleInsurance selectInCompany(Long companyId, Long id) {
        return insuranceMapper.selectOne(Wrappers.<VehicleInsurance>lambdaQuery()
                .eq(VehicleInsurance::getId, id)
                .eq(VehicleInsurance::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
