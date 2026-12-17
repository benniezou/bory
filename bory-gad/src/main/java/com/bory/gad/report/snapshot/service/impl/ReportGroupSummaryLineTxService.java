package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryLine;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryLineMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 集团汇总明细写事务：仅 GENERATING 汇总批次可追加；行锁父批次后批量插入；
 * 唯一键 (summary_batch_id, company_id, currency_code) 先查后写并兜底 DuplicateKeyException；
 * BASE_CURRENCY 模式复核本位币与批次一致；明细只追加不修改/不删除，每行写审计与幂等记录。
 */
@Service
public class ReportGroupSummaryLineTxService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_LINE;

    private final ReportGroupSummaryLineMapper lineMapper;

    private final ReportGroupSummaryBatchMapper batchMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportGroupSummaryLineTxService(ReportGroupSummaryLineMapper lineMapper,
                                           ReportGroupSummaryBatchMapper batchMapper,
                                           AuditTrail auditTrail,
                                           IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<Long> append(Long summaryBatchId, List<ReportGroupSummaryLine> rows, String reason,
                             OperatorContext operator, String idempotencyKey,
                             String fingerprint) {
        ReportGroupSummaryBatch locked = batchMapper.lockById(summaryBatchId);
        if (locked == null) {
            throw new ServiceException("集团汇总批次不存在或无权访问");
        }
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(locked.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可追加明细，当前状态："
                    + locked.getSummaryStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        boolean baseMode = ReportSnapshotConstants.SUMMARY_MODE_BASE_CURRENCY
                .equals(locked.getSummaryMode());
        List<Long> ids = new ArrayList<>();
        for (ReportGroupSummaryLine row : rows) {
            if (baseMode && !Objects.equals(locked.getBaseCurrencyCode(),
                    row.getBaseCurrencyCode())) {
                throw new ServiceException("本位币必须与汇总批次本位币一致："
                        + locked.getBaseCurrencyCode());
            }
            row.setId(null);
            row.setSummaryBatchId(locked.getId());
            row.setCreatedAt(now);
            String duplicatedMessage = "同一集团汇总批次下该公司该币种汇总明细已存在："
                    + row.getCurrencyCode();
            Long duplicated = lineMapper.selectCount(Wrappers.<ReportGroupSummaryLine>lambdaQuery()
                    .eq(ReportGroupSummaryLine::getSummaryBatchId, locked.getId())
                    .eq(ReportGroupSummaryLine::getCompanyId, row.getCompanyId())
                    .eq(ReportGroupSummaryLine::getCurrencyCode, row.getCurrencyCode()));
            if (duplicated != null && duplicated > 0L) {
                throw new ServiceException(duplicatedMessage);
            }
            try {
                lineMapper.insert(row);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException(duplicatedMessage);
            }
            ids.add(row.getId());
            auditTrail.logStatus(row.getCompanyId(), BIZ, row.getId(), StatusLog.DIM_BUSINESS,
                    null, ReportSnapshotConstants.LINE_STATUS_APPENDED,
                    ReportSnapshotConstants.ACTION_APPEND, operator,
                    ReportSnapshotSupport.truncate(reason,
                            ReportSnapshotConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint,
                ids.isEmpty() ? null : ids.get(0), null, operator.getOperatorId());
        return ids;
    }
}
