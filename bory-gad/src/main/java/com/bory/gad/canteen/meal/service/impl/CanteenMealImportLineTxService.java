package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 就餐导入明细写事务：插入明细同时原子累加批次 total_count（CAS 批次须为 UPLOADED），
 * 审计日志与幂等记录同事务留痕。
 */
@Service
public class CanteenMealImportLineTxService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_IMPORT_LINE;

    private final CanteenMealImportLineMapper lineMapper;

    private final CanteenMealImportBatchMapper batchMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenMealImportLineTxService(CanteenMealImportLineMapper lineMapper,
                                          CanteenMealImportBatchMapper batchMapper,
                                          AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(CanteenMealImportBatch batch, CanteenMealImportLine line, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        line.setCreatedAt(now);
        line.setUpdatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导入明细幂等键或批次行号已存在");
        }
        int rows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .setSql("total_count = COALESCE(total_count, 0) + 1")
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_UPLOADED));
        OptimisticLockUtils.checkUpdated(rows, "导入批次");
        auditTrail.logStatus(batch.getCompanyId(), BIZ, line.getId(), StatusLog.DIM_BUSINESS, null,
                CanteenMealConstants.IMPORT_LINE_PENDING, CanteenMealConstants.ACTION_CREATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, line.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenMealImportBatch batch, CanteenMealImportLine currentLine,
                       CanteenMealImportLine patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = lineMapper.update(null, Wrappers.<CanteenMealImportLine>lambdaUpdate()
                .set(CanteenMealImportLine::getLineNo, patch.getLineNo())
                .set(CanteenMealImportLine::getSourceRecordNo, patch.getSourceRecordNo())
                .set(CanteenMealImportLine::getSourceSnapshot, patch.getSourceSnapshot())
                .set(CanteenMealImportLine::getIdempotencyKey, patch.getIdempotencyKey())
                .set(CanteenMealImportLine::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenMealImportLine::getId, currentLine.getId())
                .eq(CanteenMealImportLine::getBatchId, currentLine.getBatchId())
                .eq(CanteenMealImportLine::getLineStatus, CanteenMealConstants.IMPORT_LINE_PENDING));
        OptimisticLockUtils.checkUpdated(rows, "导入明细");
        auditTrail.logStatus(batch.getCompanyId(), BIZ, currentLine.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_LINE_PENDING, CanteenMealConstants.IMPORT_LINE_PENDING,
                CanteenMealConstants.ACTION_UPDATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, currentLine.getId(),
                batch.getCompanyId(), operator.getOperatorId());
    }
}
