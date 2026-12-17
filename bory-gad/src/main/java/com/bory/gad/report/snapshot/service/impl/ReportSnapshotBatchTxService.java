package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.domain.ReportSnapshotData;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotDataMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 统计快照批次写事务：
 * 发号统一走 GAD_REPORT_SNAPSHOT；状态机 GENERATING→SUCCESS/FAILED；
 * 完成时追加式生效：同范围历史 SUCCESS 批次标记 SUPERSEDED（保留旧批次与明细，不覆盖），
 * 新批次写 generated_by/generated_at 与 record_count；全程行锁 + CAS，不物理删除，写审计与幂等记录。
 */
@Service
public class ReportSnapshotBatchTxService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_BATCH;

    private static final String LABEL = "统计快照批次";

    private final ReportSnapshotBatchMapper batchMapper;

    private final ReportSnapshotDataMapper dataMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportSnapshotBatchTxService(ReportSnapshotBatchMapper batchMapper,
                                        ReportSnapshotDataMapper dataMapper,
                                        BusinessNumberGenerator numberGenerator,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.batchMapper = batchMapper;
        this.dataMapper = dataMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportSnapshotBatch batch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        batch.setId(null);
        batch.setSnapshotNo(numberGenerator.next(ReportSnapshotConstants.NUMBER_SNAPSHOT, null));
        batch.setSnapshotStatus(ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING);
        batch.setRecordCount(0L);
        batch.setErrorMessage(null);
        batch.setGeneratedBy(null);
        batch.setGeneratedAt(null);
        batch.setCreatedAt(now);
        Long duplicated = batchMapper.selectCount(scopeQuery(batch.getCompanyId())
                .eq(ReportSnapshotBatch::getSnapshotNo, batch.getSnapshotNo()));
        if (duplicated != null && duplicated > 0L) {
            throw new ServiceException("快照批次编号已存在");
        }
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("快照批次编号已存在");
        }
        if (batch.getCompanyId() != null) {
            auditTrail.logStatus(batch.getCompanyId(), BIZ, batch.getId(), StatusLog.DIM_BUSINESS,
                    null, ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING,
                    ReportSnapshotConstants.ACTION_CREATE, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return batch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ReportSnapshotBatch current, Long recordCount, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSnapshotBatch locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(locked.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可标记成功，当前状态："
                    + locked.getSnapshotStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        long resolvedCount = recordCount == null ? countDetails(locked.getId()) : recordCount;
        var update = Wrappers.<ReportSnapshotBatch>lambdaUpdate()
                .set(ReportSnapshotBatch::getSnapshotStatus,
                        ReportSnapshotConstants.SNAPSHOT_STATUS_SUCCESS)
                .set(ReportSnapshotBatch::getRecordCount, resolvedCount)
                .set(ReportSnapshotBatch::getGeneratedBy, operator.getOperatorId())
                .set(ReportSnapshotBatch::getGeneratedAt, now)
                .set(ReportSnapshotBatch::getErrorMessage, null)
                .eq(ReportSnapshotBatch::getId, locked.getId())
                .eq(ReportSnapshotBatch::getSnapshotStatus,
                        ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING);
        applyCompanyScope(update, locked.getCompanyId());
        int rows = batchMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, LABEL);

        // 重新计算追加生效：同范围历史 SUCCESS 批次标记 SUPERSEDED（历史快照与明细保留）
        List<ReportSnapshotBatch> priors = batchMapper.selectList(scopeQuery(locked.getCompanyId())
                .eq(ReportSnapshotBatch::getSnapshotDomain, locked.getSnapshotDomain())
                .eq(ReportSnapshotBatch::getPeriodCode, locked.getPeriodCode())
                .eq(ReportSnapshotBatch::getSnapshotType, locked.getSnapshotType())
                .eq(ReportSnapshotBatch::getCurrencyView, locked.getCurrencyView())
                .eq(ReportSnapshotBatch::getSnapshotStatus,
                        ReportSnapshotConstants.SNAPSHOT_STATUS_SUCCESS)
                .ne(ReportSnapshotBatch::getId, locked.getId()));
        if (priors != null) {
            for (ReportSnapshotBatch prior : priors) {
                int priorRows = batchMapper.update(null,
                        Wrappers.<ReportSnapshotBatch>lambdaUpdate()
                                .set(ReportSnapshotBatch::getSnapshotStatus,
                                        ReportSnapshotConstants.SNAPSHOT_STATUS_SUPERSEDED)
                                .eq(ReportSnapshotBatch::getId, prior.getId())
                                .eq(ReportSnapshotBatch::getSnapshotStatus,
                                        ReportSnapshotConstants.SNAPSHOT_STATUS_SUCCESS));
                OptimisticLockUtils.checkUpdated(priorRows, LABEL);
                if (prior.getCompanyId() != null) {
                    auditTrail.logStatus(prior.getCompanyId(), BIZ, prior.getId(),
                            StatusLog.DIM_BUSINESS, ReportSnapshotConstants.SNAPSHOT_STATUS_SUCCESS,
                            ReportSnapshotConstants.SNAPSHOT_STATUS_SUPERSEDED,
                            ReportSnapshotConstants.ACTION_SUPERSEDE, operator,
                            ReportSnapshotSupport.truncate(
                                    ReportSnapshotConstants.DEFAULT_SNAPSHOT_SUPERSEDE_REASON,
                                    ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
                }
            }
        }
        if (locked.getCompanyId() != null) {
            auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(),
                    StatusLog.DIM_BUSINESS, ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING,
                    ReportSnapshotConstants.SNAPSHOT_STATUS_SUCCESS,
                    ReportSnapshotConstants.ACTION_COMPLETE, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ReportSnapshotBatch current, String errorMessage, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSnapshotBatch locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(locked.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可标记失败，当前状态："
                    + locked.getSnapshotStatus());
        }
        var update = Wrappers.<ReportSnapshotBatch>lambdaUpdate()
                .set(ReportSnapshotBatch::getSnapshotStatus,
                        ReportSnapshotConstants.SNAPSHOT_STATUS_FAILED)
                .set(ReportSnapshotBatch::getErrorMessage, errorMessage)
                .eq(ReportSnapshotBatch::getId, locked.getId())
                .eq(ReportSnapshotBatch::getSnapshotStatus,
                        ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING);
        applyCompanyScope(update, locked.getCompanyId());
        int rows = batchMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (locked.getCompanyId() != null) {
            auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(),
                    StatusLog.DIM_BUSINESS, ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING,
                    ReportSnapshotConstants.SNAPSHOT_STATUS_FAILED,
                    ReportSnapshotConstants.ACTION_FAIL, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private ReportSnapshotBatch requireLocked(Long id, Long companyId) {
        ReportSnapshotBatch locked = batchMapper.lockById(id);
        if (locked == null || !Objects.equals(companyId, locked.getCompanyId())) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        return locked;
    }

    private long countDetails(Long batchId) {
        Long count = dataMapper.selectCount(Wrappers.<ReportSnapshotData>lambdaQuery()
                .eq(ReportSnapshotData::getSnapshotBatchId, batchId));
        return count == null ? 0L : count;
    }

    private static LambdaQueryWrapper<ReportSnapshotBatch> scopeQuery(Long companyId) {
        LambdaQueryWrapper<ReportSnapshotBatch> wrapper = Wrappers.lambdaQuery();
        applyCompanyScope(wrapper, companyId);
        return wrapper;
    }

    private static void applyCompanyScope(LambdaQueryWrapper<ReportSnapshotBatch> wrapper,
                                          Long companyId) {
        if (companyId == null) {
            wrapper.isNull(ReportSnapshotBatch::getCompanyId);
        } else {
            wrapper.eq(ReportSnapshotBatch::getCompanyId, companyId);
        }
    }

    private static void applyCompanyScope(
            com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ReportSnapshotBatch> update,
            Long companyId) {
        if (companyId == null) {
            update.isNull(ReportSnapshotBatch::getCompanyId);
        } else {
            update.eq(ReportSnapshotBatch::getCompanyId, companyId);
        }
    }
}
