package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleContractConstants;
import com.bory.gad.vehicle.archive.domain.VehicleContract;
import com.bory.gad.vehicle.archive.mapper.VehicleContractMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆合同写事务。
 *
 * <p>主档状态流转、状态留痕与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class VehicleContractTxService {

    static final String BIZ = VehicleContractConstants.BIZ_TYPE;

    private static final String LABEL = "GAD车辆合同";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleContractMapper contractMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleContractTxService(VehicleContractMapper contractMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.contractMapper = contractMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleContract contract, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        contract.setCreatedBy(operator.getOperatorId());
        contract.setCreatedAt(now);
        contract.setUpdatedAt(now);
        try {
            contractMapper.insert(contract);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("合同编号已存在");
        }
        auditTrail.logStatus(contract.getCompanyId(), BIZ, contract.getId(), StatusLog.DIM_BUSINESS,
                null, contract.getContractStatus(), VehicleContractConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, contract.getId(), contract.getCompanyId(),
                operator.getOperatorId());
        return contract.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, VehicleContract current, VehicleContract patch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = contractMapper.update(null, Wrappers.<VehicleContract>lambdaUpdate()
                .set(VehicleContract::getSiteId, patch.getSiteId())
                .set(VehicleContract::getContractType, patch.getContractType())
                .set(VehicleContract::getContractNo, patch.getContractNo())
                .set(VehicleContract::getSupplierId, patch.getSupplierId())
                .set(VehicleContract::getSupplierName, patch.getSupplierName())
                .set(VehicleContract::getStartDate, patch.getStartDate())
                .set(VehicleContract::getEndDate, patch.getEndDate())
                .set(VehicleContract::getSettlementMethod, patch.getSettlementMethod())
                .set(VehicleContract::getContractAmount, patch.getContractAmount())
                .set(VehicleContract::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleContract::getFileRelationId, patch.getFileRelationId())
                .set(VehicleContract::getRemark, patch.getRemark())
                .set(VehicleContract::getUpdatedAt, now)
                .eq(VehicleContract::getId, current.getId())
                .eq(VehicleContract::getCompanyId, companyId)
                .eq(VehicleContract::getContractStatus, VehicleContractConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getContractStatus(), current.getContractStatus(),
                VehicleContractConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleContract patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = contractMapper.update(patch, Wrappers.<VehicleContract>lambdaUpdate()
                .eq(VehicleContract::getId, id)
                .eq(VehicleContract::getCompanyId, companyId)
                .eq(VehicleContract::getContractStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getContractStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public VehicleContract selectInCompany(Long companyId, Long id) {
        return contractMapper.selectOne(Wrappers.<VehicleContract>lambdaQuery()
                .eq(VehicleContract::getId, id)
                .eq(VehicleContract::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
