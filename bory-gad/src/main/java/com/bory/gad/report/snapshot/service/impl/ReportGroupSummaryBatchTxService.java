package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 集团报表汇总批次写事务：表无 company_id（集团级），summary_no 全局唯一由 GAD_REPORT_GROUP_SUMMARY 发号；
 * 状态机 GENERATING→SUCCESS/FAILED；全程行锁 + CAS，不物理删除；
 * 审计使用报表定义所属公司（集团公共定义为 NULL 时跳过公司级状态审计）。
 */
@Service
public class ReportGroupSummaryBatchTxService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_BATCH;

    private static final String LABEL = "集团汇总批次";

    private final ReportGroupSummaryBatchMapper batchMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportGroupSummaryBatchTxService(ReportGroupSummaryBatchMapper batchMapper,
                                            BusinessNumberGenerator numberGenerator,
                                            AuditTrail auditTrail,
                                            IdempotencyGuard idempotencyGuard) {
        this.batchMapper = batchMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportGroupSummaryBatch batch, Long auditCompanyId, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        batch.setId(null);
        batch.setSummaryNo(numberGenerator.next(ReportSnapshotConstants.NUMBER_GROUP_SUMMARY,
                null));
        batch.setSummaryStatus(ReportSnapshotConstants.SUMMARY_STATUS_GENERATING);
        batch.setCompanyCount(batch.getCompanyCount() == null ? 0 : batch.getCompanyCount());
        batch.setGeneratedAt(null);
        batch.setCreatedAt(now);
        Long duplicated = batchMapper.selectCount(Wrappers.<ReportGroupSummaryBatch>lambdaQuery()
                .eq(ReportGroupSummaryBatch::getSummaryNo, batch.getSummaryNo()));
        if (duplicated != null && duplicated > 0L) {
            throw new ServiceException("集团汇总批次编号已存在");
        }
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("集团汇总批次编号已存在");
        }
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, batch.getId(), StatusLog.DIM_BUSINESS,
                    null, ReportSnapshotConstants.SUMMARY_STATUS_GENERATING,
                    ReportSnapshotConstants.ACTION_CREATE, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, batch.getId(),
                auditCompanyId, operator.getOperatorId());
        return batch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ReportGroupSummaryBatch current, Long auditCompanyId, Integer companyCount,
                         String reason, OperatorContext operator, String idempotencyKey,
                         String fingerprint) {
        ReportGroupSummaryBatch locked = requireLocked(current.getId());
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(locked.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可完成，当前状态："
                    + locked.getSummaryStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        var update = Wrappers.<ReportGroupSummaryBatch>lambdaUpdate()
                .set(ReportGroupSummaryBatch::getSummaryStatus,
                        ReportSnapshotConstants.SUMMARY_STATUS_SUCCESS)
                .set(ReportGroupSummaryBatch::getGeneratedAt, now)
                .eq(ReportGroupSummaryBatch::getId, locked.getId())
                .eq(ReportGroupSummaryBatch::getSummaryStatus,
                        ReportSnapshotConstants.SUMMARY_STATUS_GENERATING);
        if (companyCount != null) {
            update.set(ReportGroupSummaryBatch::getCompanyCount, companyCount);
        }
        int rows = batchMapper.update(null, update);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                    ReportSnapshotConstants.SUMMARY_STATUS_GENERATING,
                    ReportSnapshotConstants.SUMMARY_STATUS_SUCCESS,
                    ReportSnapshotConstants.ACTION_COMPLETE, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                auditCompanyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ReportGroupSummaryBatch current, Long auditCompanyId, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportGroupSummaryBatch locked = requireLocked(current.getId());
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(locked.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可标记失败，当前状态："
                    + locked.getSummaryStatus());
        }
        int rows = batchMapper.update(null, Wrappers.<ReportGroupSummaryBatch>lambdaUpdate()
                .set(ReportGroupSummaryBatch::getSummaryStatus,
                        ReportSnapshotConstants.SUMMARY_STATUS_FAILED)
                .eq(ReportGroupSummaryBatch::getId, locked.getId())
                .eq(ReportGroupSummaryBatch::getSummaryStatus,
                        ReportSnapshotConstants.SUMMARY_STATUS_GENERATING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                    ReportSnapshotConstants.SUMMARY_STATUS_GENERATING,
                    ReportSnapshotConstants.SUMMARY_STATUS_FAILED,
                    ReportSnapshotConstants.ACTION_FAIL, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                auditCompanyId, operator.getOperatorId());
    }

    private ReportGroupSummaryBatch requireLocked(Long id) {
        ReportGroupSummaryBatch locked = batchMapper.lockById(id);
        if (locked == null) {
            throw new ServiceException("集团汇总批次不存在或无权访问");
        }
        return locked;
    }
}
