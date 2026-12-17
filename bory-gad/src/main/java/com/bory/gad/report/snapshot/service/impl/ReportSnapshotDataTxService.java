package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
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
import java.util.ArrayList;
import java.util.List;

/**
 * 统计快照明细写事务：仅 GENERATING 批次可追加；行锁父批次后批量插入，
 * 唯一键 (snapshot_batch_id, company_id, dimension_key) 先查后写并兜底 DuplicateKeyException；
 * 明细只追加不修改/不删除，每行写审计(GAD_REPORT_SNAPSHOT_DATA)与幂等记录。
 */
@Service
public class ReportSnapshotDataTxService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_DATA;

    private final ReportSnapshotDataMapper dataMapper;

    private final ReportSnapshotBatchMapper batchMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportSnapshotDataTxService(ReportSnapshotDataMapper dataMapper,
                                       ReportSnapshotBatchMapper batchMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.dataMapper = dataMapper;
        this.batchMapper = batchMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<Long> append(Long snapshotBatchId, List<ReportSnapshotData> rows, String reason,
                             OperatorContext operator, String idempotencyKey,
                             String fingerprint) {
        ReportSnapshotBatch locked = batchMapper.lockById(snapshotBatchId);
        if (locked == null) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(locked.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可追加明细，当前状态："
                    + locked.getSnapshotStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        List<Long> ids = new ArrayList<>();
        for (ReportSnapshotData row : rows) {
            if (locked.getCompanyId() != null
                    && !locked.getCompanyId().equals(row.getCompanyId())) {
                throw new ServiceException("快照明细公司ID与批次公司不一致");
            }
            row.setId(null);
            row.setSnapshotBatchId(locked.getId());
            row.setCreatedAt(now);
            String duplicatedMessage = "同一快照批次下该维度明细已存在：" + row.getDimensionKey();
            Long duplicated = dataMapper.selectCount(Wrappers.<ReportSnapshotData>lambdaQuery()
                    .eq(ReportSnapshotData::getSnapshotBatchId, locked.getId())
                    .eq(ReportSnapshotData::getCompanyId, row.getCompanyId())
                    .eq(ReportSnapshotData::getDimensionKey, row.getDimensionKey()));
            if (duplicated != null && duplicated > 0L) {
                throw new ServiceException(duplicatedMessage);
            }
            try {
                dataMapper.insert(row);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException(duplicatedMessage);
            }
            ids.add(row.getId());
            auditTrail.logStatus(row.getCompanyId(), BIZ, row.getId(), StatusLog.DIM_BUSINESS,
                    null, ReportSnapshotConstants.DATA_STATUS_APPENDED,
                    ReportSnapshotConstants.ACTION_APPEND, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint,
                ids.isEmpty() ? null : ids.get(0), locked.getCompanyId(),
                operator.getOperatorId());
        return ids;
    }
}
