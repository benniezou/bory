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
import com.bory.gad.vehicle.cost.constants.VehicleExpenseConstants;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import com.bory.gad.vehicle.cost.mapper.VehicleExpenseMapper;
import com.bory.gad.vehicle.cost.mapper.VehicleExpenseSyncLogMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆费用登记与 GAD-10 归集交接写事务（gad_vehicle_expense / gad_vehicle_expense_sync_log）。
 *
 * <p>状态机：DRAFT → CONFIRMED → CANCELLED，DRAFT 可直接取消；
 * 确认同事务生成唯一交接记录（sync_key = VEHICLE_EXPENSE:{expenseNo}）；
 * 已归集成功（SYNCED）的费用不可取消，取消已确认费用时同事务冲回交接记录。
 */
@Service
public class VehicleExpenseTxService {

    static final String BIZ = VehicleExpenseConstants.BIZ_EXPENSE;

    private static final String EXPENSE_LABEL = "GAD车辆费用登记";

    private static final String SYNC_LOG_LABEL = "GAD车辆费用归集交接记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleExpenseMapper expenseMapper;

    private final VehicleExpenseSyncLogMapper syncLogMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleExpenseTxService(VehicleExpenseMapper expenseMapper,
                                   VehicleExpenseSyncLogMapper syncLogMapper,
                                   AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.expenseMapper = expenseMapper;
        this.syncLogMapper = syncLogMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleExpense record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            expenseMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("车辆费用编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getStatus(), VehicleExpenseConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, VehicleExpense current, VehicleExpense patch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = expenseMapper.update(null, Wrappers.<VehicleExpense>lambdaUpdate()
                .set(VehicleExpense::getSiteId, patch.getSiteId())
                .set(VehicleExpense::getVehicleId, patch.getVehicleId())
                .set(VehicleExpense::getTripId, patch.getTripId())
                .set(VehicleExpense::getExpenseType, patch.getExpenseType())
                .set(VehicleExpense::getExpenseDate, patch.getExpenseDate())
                .set(VehicleExpense::getExpenseDescription, patch.getExpenseDescription())
                .set(VehicleExpense::getSupplierId, patch.getSupplierId())
                .set(VehicleExpense::getSourceType, patch.getSourceType())
                .set(VehicleExpense::getSourceId, patch.getSourceId())
                .set(VehicleExpense::getAmount, patch.getAmount())
                .set(VehicleExpense::getTaxAmount, patch.getTaxAmount())
                .set(VehicleExpense::getCurrencyCode, patch.getCurrencyCode())
                .set(VehicleExpense::getCostDepartmentId, patch.getCostDepartmentId())
                .set(VehicleExpense::getRemark, patch.getRemark())
                .set(VehicleExpense::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleExpense::getId, current.getId())
                .eq(VehicleExpense::getCompanyId, companyId)
                .eq(VehicleExpense::getStatus, VehicleExpenseConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), VehicleExpenseConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, VehicleExpense current, VehicleExpense patch,
                        VehicleExpenseSyncLog syncLog, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<VehicleExpense>lambdaUpdate()
                .set(VehicleExpense::getStatus, VehicleExpenseConstants.STATUS_CONFIRMED)
                .set(VehicleExpense::getConfirmedBy, patch.getConfirmedBy())
                .set(VehicleExpense::getConfirmedAt, patch.getConfirmedAt())
                .set(VehicleExpense::getUpdatedAt, now)
                .eq(VehicleExpense::getId, current.getId())
                .eq(VehicleExpense::getCompanyId, companyId)
                .eq(VehicleExpense::getStatus, VehicleExpenseConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        syncLog.setCreatedAt(now);
        syncLog.setUpdatedAt(now);
        try {
            syncLogMapper.insert(syncLog);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用归集交接记录已存在");
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                VehicleExpenseConstants.STATUS_DRAFT, VehicleExpenseConstants.STATUS_CONFIRMED,
                VehicleExpenseConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, VehicleExpense current, VehicleExpense patch,
                       VehicleExpenseSyncLog syncLog, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String reason) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<VehicleExpense>lambdaUpdate()
                .set(VehicleExpense::getStatus, patch.getStatus())
                .set(patch.getGad10CollectStatus() != null, VehicleExpense::getGad10CollectStatus,
                        patch.getGad10CollectStatus())
                .set(VehicleExpense::getUpdatedAt, now)
                .eq(VehicleExpense::getId, current.getId())
                .eq(VehicleExpense::getCompanyId, companyId)
                .eq(VehicleExpense::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        if (syncLog != null) {
            int logRows = syncLogMapper.update(null, Wrappers.<VehicleExpenseSyncLog>lambdaUpdate()
                    .set(VehicleExpenseSyncLog::getSyncStatus, VehicleExpenseConstants.SYNC_STATUS_REVERSED)
                    .set(VehicleExpenseSyncLog::getUpdatedAt, now)
                    .eq(VehicleExpenseSyncLog::getId, syncLog.getId())
                    .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                    .in(VehicleExpenseSyncLog::getSyncStatus, VehicleExpenseConstants.SYNC_MARKABLE_STATUSES));
            OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS, current.getStatus(),
                patch.getStatus(), VehicleExpenseConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void markSyncResult(Long companyId, VehicleExpenseSyncLog log, String syncStatus, Long targetRecordId,
                               String resultMessage, VehicleExpense expense, OperatorContext operator,
                               String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int attemptCount = log.getAttemptCount() == null ? 0 : log.getAttemptCount();
        int rows = syncLogMapper.update(null, Wrappers.<VehicleExpenseSyncLog>lambdaUpdate()
                .set(VehicleExpenseSyncLog::getSyncStatus, syncStatus)
                .set(VehicleExpenseSyncLog::getAttemptCount, attemptCount + 1)
                .set(VehicleExpenseSyncLog::getLastAttemptAt, now)
                .set(VehicleExpenseSyncLog::getResultMessage, resultMessage)
                .set(targetRecordId != null, VehicleExpenseSyncLog::getTargetRecordId, targetRecordId)
                .set(VehicleExpenseSyncLog::getUpdatedAt, now)
                .eq(VehicleExpenseSyncLog::getId, log.getId())
                .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                .eq(VehicleExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(rows, SYNC_LOG_LABEL);
        if (expense != null) {
            String collectStatus = VehicleExpenseConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)
                    ? VehicleExpenseConstants.COLLECT_SYNCED : VehicleExpenseConstants.COLLECT_FAILED;
            int expenseRows = expenseMapper.update(null, Wrappers.<VehicleExpense>lambdaUpdate()
                    .set(VehicleExpense::getGad10CollectStatus, collectStatus)
                    .set(targetRecordId != null, VehicleExpense::getGad10ExpenseId, targetRecordId)
                    .set(VehicleExpense::getUpdatedAt, now)
                    .eq(VehicleExpense::getId, expense.getId())
                    .eq(VehicleExpense::getCompanyId, companyId)
                    .eq(VehicleExpense::getStatus, VehicleExpenseConstants.STATUS_CONFIRMED)
                    .in(VehicleExpense::getGad10CollectStatus, VehicleExpenseConstants.COLLECT_PENDING,
                            VehicleExpenseConstants.COLLECT_FAILED));
            OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        }
        auditTrail.logStatus(companyId, BIZ, log.getSourceId(), StatusLog.DIM_BUSINESS, log.getSyncStatus(),
                syncStatus, VehicleExpenseConstants.ACTION_SYNC_RESULT, operator, truncate(resultMessage));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, log.getId(), companyId,
                operator.getOperatorId());
    }

    public IPage<VehicleExpense> selectPage(Page<VehicleExpense> page, LambdaQueryWrapper<VehicleExpense> wrapper) {
        return expenseMapper.selectPage(page, wrapper);
    }

    public VehicleExpense selectInCompany(Long companyId, Long id) {
        return expenseMapper.selectOne(Wrappers.<VehicleExpense>lambdaQuery()
                .eq(VehicleExpense::getId, id)
                .eq(VehicleExpense::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public IPage<VehicleExpenseSyncLog> selectSyncLogPage(Page<VehicleExpenseSyncLog> page,
                                                          LambdaQueryWrapper<VehicleExpenseSyncLog> wrapper) {
        return syncLogMapper.selectPage(page, wrapper);
    }

    public VehicleExpenseSyncLog selectSyncLogInCompany(Long companyId, Long logId) {
        return syncLogMapper.selectOne(Wrappers.<VehicleExpenseSyncLog>lambdaQuery()
                .eq(VehicleExpenseSyncLog::getId, logId)
                .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public VehicleExpenseSyncLog selectSyncLogBySource(Long companyId, Long sourceId) {
        return syncLogMapper.selectOne(Wrappers.<VehicleExpenseSyncLog>lambdaQuery()
                .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                .eq(VehicleExpenseSyncLog::getSourceType, VehicleExpenseConstants.SYNC_SOURCE_VEHICLE_EXPENSE)
                .eq(VehicleExpenseSyncLog::getSourceId, sourceId)
                .orderByDesc(VehicleExpenseSyncLog::getId)
                .last("LIMIT 1"));
    }

    public long countSyncLogBySyncKey(Long companyId, String syncKey) {
        Long count = syncLogMapper.selectCount(Wrappers.<VehicleExpenseSyncLog>lambdaQuery()
                .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                .eq(VehicleExpenseSyncLog::getSyncKey, syncKey));
        return count == null ? 0L : count;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
