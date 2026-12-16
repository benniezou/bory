package com.bory.gad.base.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.role.constants.RoleConstants;
import com.bory.gad.base.role.domain.GadRole;
import com.bory.gad.base.role.domain.GadRoleDataScope;
import com.bory.gad.base.role.domain.GadRolePermission;
import com.bory.gad.base.role.mapper.GadRoleDataScopeMapper;
import com.bory.gad.base.role.mapper.GadRoleMapper;
import com.bory.gad.base.role.mapper.GadRolePermissionMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * GAD 角色写事务。
 *
 * <p>角色主档、权限整单替换、数据范围 upsert、状态日志与幂等键同事务落库：
 * CAS 失败或唯一键冲突时整体回滚，幂等键随之释放，允许重试。
 */
@Service
public class RoleTxService {

    static final String BIZ = RoleConstants.BIZ_TYPE;

    private static final String LABEL = "GAD角色";

    private static final String LABEL_SCOPE = "GAD角色数据范围";

    /** gad_status_log.reason 为 VARCHAR(500)，超长原因截断后再落审计，避免严格模式写失败。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final GadRoleMapper roleMapper;

    private final GadRolePermissionMapper permissionMapper;

    private final GadRoleDataScopeMapper dataScopeMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public RoleTxService(GadRoleMapper roleMapper, GadRolePermissionMapper permissionMapper,
                         GadRoleDataScopeMapper dataScopeMapper, AuditTrail auditTrail,
                         IdempotencyGuard idempotencyGuard) {
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.dataScopeMapper = dataScopeMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long companyId, GadRole role, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        role.setCreatedBy(operator.getOperatorId());
        role.setCreatedAt(now);
        role.setUpdatedBy(operator.getOperatorId());
        role.setUpdatedAt(now);
        roleMapper.insert(role);
        auditTrail.logStatus(companyId, BIZ, role.getId(), StatusLog.DIM_BUSINESS,
                null, role.getStatus(), RoleConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, role.getId(),
                companyId, operator.getOperatorId());
        return role.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, GadRole current, GadRole patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = roleMapper.update(patch, Wrappers.<GadRole>lambdaUpdate()
                .eq(GadRole::getId, current.getId())
                .eq(GadRole::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), RoleConstants.ACTION_EDIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long companyId, GadRole current, GadRole patch, String actionCode, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = roleMapper.update(patch, Wrappers.<GadRole>lambdaUpdate()
                .eq(GadRole::getId, current.getId())
                .eq(GadRole::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), actionCode, operator,
                truncate(reason, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /**
     * 权限整单替换：先删该角色全部权限行，再逐条插入；幂等结果记录本次写入行数。
     */
    @Transactional(rollbackFor = Exception.class)
    public int assignPermissions(Long companyId, Long roleId, List<GadRolePermission> rows,
                                 OperatorContext operator, String idempotencyKey, String fingerprint) {
        permissionMapper.delete(Wrappers.<GadRolePermission>lambdaQuery()
                .eq(GadRolePermission::getRoleId, roleId));
        LocalDateTime now = LocalDateTime.now();
        for (GadRolePermission row : rows) {
            row.setRoleId(roleId);
            row.setCreatedBy(operator.getOperatorId());
            row.setCreatedAt(now);
            permissionMapper.insert(row);
        }
        auditTrail.logStatus(companyId, BIZ, roleId, StatusLog.DIM_BUSINESS,
                null, null, RoleConstants.ACTION_ASSIGN_PERMISSION, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, (long) rows.size(),
                companyId, operator.getOperatorId());
        return rows.size();
    }

    /**
     * 数据范围 upsert：按 (roleId, domainCode) 判断，存在则 CAS 更新，不存在则插入。
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDataScope(Long companyId, Long roleId, GadRoleDataScope existing,
                             GadRoleDataScope scope, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long resultId;
        if (existing == null) {
            scope.setRoleId(roleId);
            scope.setCreatedBy(operator.getOperatorId());
            scope.setCreatedAt(now);
            scope.setUpdatedBy(operator.getOperatorId());
            scope.setUpdatedAt(now);
            dataScopeMapper.insert(scope);
            resultId = scope.getId() != null ? scope.getId() : roleId;
        } else {
            scope.setId(existing.getId());
            scope.setRoleId(roleId);
            scope.setUpdatedBy(operator.getOperatorId());
            scope.setUpdatedAt(now);
            int rows = dataScopeMapper.update(scope, Wrappers.<GadRoleDataScope>lambdaUpdate()
                    .eq(GadRoleDataScope::getId, existing.getId())
                    .eq(GadRoleDataScope::getRoleId, roleId));
            OptimisticLockUtils.checkUpdated(rows, LABEL_SCOPE);
            resultId = existing.getId();
        }
        auditTrail.logStatus(companyId, BIZ, roleId, StatusLog.DIM_BUSINESS,
                null, null, RoleConstants.ACTION_SET_DATA_SCOPE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, resultId,
                companyId, operator.getOperatorId());
    }

    public GadRole selectById(Long id) {
        return roleMapper.selectOne(Wrappers.<GadRole>lambdaQuery()
                .eq(GadRole::getId, id)
                .last("LIMIT 1"));
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
