package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.mapper.CanteenEmployeeSubsidyMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 员工餐饮补贴资格写事务（无业务历史枚举，审计日志 + 幂等记录留痕；确认人/时间留痕）。
 */
@Service
public class CanteenEmployeeSubsidyTxService {

    private static final String BIZ = CanteenMealConstants.BIZ_EMPLOYEE_SUBSIDY;

    private static final String LABEL = "员工补贴资格";

    private final CanteenEmployeeSubsidyMapper employeeSubsidyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenEmployeeSubsidyTxService(CanteenEmployeeSubsidyMapper employeeSubsidyMapper,
                                           AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.employeeSubsidyMapper = employeeSubsidyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenEmployeeSubsidy subsidy, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        subsidy.setCreatedAt(now);
        subsidy.setUpdatedAt(now);
        try {
            employeeSubsidyMapper.insert(subsidy);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("员工补贴资格已存在");
        }
        auditTrail.logStatus(subsidy.getCompanyId(), BIZ, subsidy.getId(), StatusLog.DIM_BUSINESS,
                null, subsidy.getSubsidyStatus(), CanteenMealConstants.ACTION_CREATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, subsidy.getId(),
                subsidy.getCompanyId(), operator.getOperatorId());
        return subsidy.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenEmployeeSubsidy current, CanteenEmployeeSubsidy patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = employeeSubsidyMapper.update(null,
                Wrappers.<CanteenEmployeeSubsidy>lambdaUpdate()
                        .set(CanteenEmployeeSubsidy::getEmployeeId, patch.getEmployeeId())
                        .set(CanteenEmployeeSubsidy::getEmployeeName, patch.getEmployeeName())
                        .set(CanteenEmployeeSubsidy::getSubsidyRuleId, patch.getSubsidyRuleId())
                        .set(CanteenEmployeeSubsidy::getValidFrom, patch.getValidFrom())
                        .set(CanteenEmployeeSubsidy::getValidTo, patch.getValidTo())
                        .set(CanteenEmployeeSubsidy::getUpdatedAt, LocalDateTime.now())
                        .eq(CanteenEmployeeSubsidy::getId, current.getId())
                        .eq(CanteenEmployeeSubsidy::getCompanyId, current.getCompanyId())
                        .eq(CanteenEmployeeSubsidy::getSubsidyStatus, current.getSubsidyStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSubsidyStatus(), current.getSubsidyStatus(),
                CanteenMealConstants.ACTION_UPDATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(CanteenEmployeeSubsidy current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = employeeSubsidyMapper.update(null,
                Wrappers.<CanteenEmployeeSubsidy>lambdaUpdate()
                        .set(CanteenEmployeeSubsidy::getConfirmedBy, operator.getOperatorId())
                        .set(CanteenEmployeeSubsidy::getConfirmedAt, now)
                        .set(CanteenEmployeeSubsidy::getUpdatedAt, now)
                        .eq(CanteenEmployeeSubsidy::getId, current.getId())
                        .eq(CanteenEmployeeSubsidy::getCompanyId, current.getCompanyId())
                        .eq(CanteenEmployeeSubsidy::getSubsidyStatus, current.getSubsidyStatus())
                        .isNull(CanteenEmployeeSubsidy::getConfirmedBy)
                        .isNull(CanteenEmployeeSubsidy::getConfirmedAt));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSubsidyStatus(), current.getSubsidyStatus(),
                CanteenMealConstants.ACTION_CONFIRM, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenEmployeeSubsidy current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = employeeSubsidyMapper.update(null,
                Wrappers.<CanteenEmployeeSubsidy>lambdaUpdate()
                        .set(CanteenEmployeeSubsidy::getSubsidyStatus, targetStatus)
                        .set(CanteenEmployeeSubsidy::getUpdatedAt, LocalDateTime.now())
                        .eq(CanteenEmployeeSubsidy::getId, current.getId())
                        .eq(CanteenEmployeeSubsidy::getCompanyId, current.getCompanyId())
                        .eq(CanteenEmployeeSubsidy::getSubsidyStatus, current.getSubsidyStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getSubsidyStatus(), targetStatus, CanteenMealConstants.ACTION_STATUS, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
