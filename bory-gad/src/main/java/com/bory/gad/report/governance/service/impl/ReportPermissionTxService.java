package com.bory.gad.report.governance.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportPermission;
import com.bory.gad.report.governance.mapper.ReportPermissionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 报表访问授权写事务：唯一键 (company_id, report_id, principal_type, principal_id, permission_type)；
 * 授予：不存在则新增 ACTIVE（DuplicateKeyException 转业务提示），存在且 INACTIVE 则行锁 + CAS 重新启用并刷新
 * 数据范围/有效期；撤销：ACTIVE→INACTIVE 行锁 + CAS，重复撤销拒绝；不物理删除；
 * 审计 company_id 为 NULL（集团级）时跳过公司级状态审计；写幂等记录。
 */
@Service
public class ReportPermissionTxService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_PERMISSION;

    private static final String LABEL = "报表授权配置";

    private final ReportPermissionMapper permissionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportPermissionTxService(ReportPermissionMapper permissionMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.permissionMapper = permissionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long grant(ReportPermission permission, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        permission.setId(null);
        permission.setPermissionStatus(ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE);
        permission.setGrantedBy(operator.getOperatorId());
        permission.setCreatedAt(now);
        try {
            permissionMapper.insert(permission);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该报表授权已存在，请勿重复授权");
        }
        if (permission.getCompanyId() != null) {
            auditTrail.logStatus(permission.getCompanyId(), BIZ, permission.getId(),
                    StatusLog.DIM_BUSINESS, null,
                    ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE,
                    ReportGovernanceConstants.ACTION_GRANT, operator,
                    ReportGovernanceSupport.truncate(reason,
                            ReportGovernanceConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, permission.getId(),
                permission.getCompanyId(), operator.getOperatorId());
        return permission.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long reactivate(ReportPermission existing, ReportPermission patch, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportPermission locked = permissionMapper.lockById(existing.getId());
        if (locked == null || !Objects.equals(existing.getCompanyId(), locked.getCompanyId())) {
            throw new ServiceException("报表授权配置不存在或无权访问");
        }
        if (ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE.equals(
                locked.getPermissionStatus())) {
            throw new ServiceException("该报表授权已存在，请勿重复授权");
        }
        if (!ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE.equals(
                locked.getPermissionStatus())) {
            throw new ServiceException("报表授权当前状态异常，无法重新启用");
        }
        LambdaUpdateWrapper<ReportPermission> update = Wrappers.<ReportPermission>lambdaUpdate()
                .set(ReportPermission::getDataScopeType, patch.getDataScopeType())
                .set(ReportPermission::getEffectiveFrom, patch.getEffectiveFrom())
                .set(ReportPermission::getEffectiveTo, patch.getEffectiveTo())
                .set(ReportPermission::getGrantedBy, operator.getOperatorId())
                .set(ReportPermission::getPermissionStatus,
                        ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE)
                .eq(ReportPermission::getId, locked.getId())
                .eq(ReportPermission::getPermissionStatus,
                        ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE);
        applyCompanyScope(update, locked.getCompanyId());
        int rows = permissionMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (locked.getCompanyId() != null) {
            auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(),
                    StatusLog.DIM_BUSINESS,
                    ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE,
                    ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE,
                    ReportGovernanceConstants.ACTION_GRANT, operator,
                    ReportGovernanceSupport.truncate(reason,
                            ReportGovernanceConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void revoke(ReportPermission current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        ReportPermission locked = permissionMapper.lockById(current.getId());
        if (locked == null || !Objects.equals(current.getCompanyId(), locked.getCompanyId())) {
            throw new ServiceException("报表授权配置不存在或无权访问");
        }
        if (ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE.equals(
                locked.getPermissionStatus())) {
            throw new ServiceException("报表授权当前已停用，无需重复撤销");
        }
        if (!ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE.equals(
                locked.getPermissionStatus())) {
            throw new ServiceException("报表授权当前状态异常");
        }
        LambdaUpdateWrapper<ReportPermission> update = Wrappers.<ReportPermission>lambdaUpdate()
                .set(ReportPermission::getPermissionStatus,
                        ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE)
                .eq(ReportPermission::getId, locked.getId())
                .eq(ReportPermission::getPermissionStatus,
                        ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE);
        applyCompanyScope(update, locked.getCompanyId());
        int rows = permissionMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (locked.getCompanyId() != null) {
            auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(),
                    StatusLog.DIM_BUSINESS,
                    ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE,
                    ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE,
                    ReportGovernanceConstants.ACTION_REVOKE, operator,
                    ReportGovernanceSupport.truncate(reason,
                            ReportGovernanceConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private static void applyCompanyScope(LambdaUpdateWrapper<ReportPermission> update,
                                          Long companyId) {
        if (companyId == null) {
            update.isNull(ReportPermission::getCompanyId);
        } else {
            update.eq(ReportPermission::getCompanyId, companyId);
        }
    }
}
