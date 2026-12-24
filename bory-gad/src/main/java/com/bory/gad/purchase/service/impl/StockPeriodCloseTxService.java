package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.StockPeriodClose;
import com.bory.gad.purchase.domain.StockPeriodSnapshot;
import com.bory.gad.purchase.mapper.StockPeriodCloseMapper;
import com.bory.gad.purchase.mapper.StockPeriodSnapshotMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 月结写事务：月结主档、快照行与状态流转同事务落库并留痕。 */
@Service
public class StockPeriodCloseTxService {

    static final String BIZ = "GAD_STOCK_PERIOD_CLOSE";

    private static final String LABEL = "库存月结记录";

    private final StockPeriodCloseMapper closeMapper;

    private final StockPeriodSnapshotMapper snapshotMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public StockPeriodCloseTxService(StockPeriodCloseMapper closeMapper, StockPeriodSnapshotMapper snapshotMapper,
                                     AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.closeMapper = closeMapper;
        this.snapshotMapper = snapshotMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long generate(StockPeriodClose close, List<StockPeriodSnapshot> snapshots, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        close.setCreatedAt(now);
        closeMapper.insert(close);
        for (StockPeriodSnapshot snapshot : snapshots) {
            snapshot.setCloseId(close.getId());
            snapshot.setPeriodCode(close.getPeriodCode());
            snapshot.setCreatedAt(now);
            snapshotMapper.insert(snapshot);
        }
        auditTrail.logStatus( BIZ, close.getId(), StatusLog.DIM_BUSINESS,
                null, close.getStatus(), "GENERATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, close.getId(), operator.getOperatorId());
        return close.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition( Long id, String fromStatus, StockPeriodClose patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = closeMapper.update(patch, Wrappers.<StockPeriodClose>lambdaUpdate()
                .eq(StockPeriodClose::getId, id)
                .eq(StockPeriodClose::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus( BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, operator.getOperatorId());
    }

    StockPeriodClose selectInCompany( Long id) {
        return closeMapper.selectOne(Wrappers.<StockPeriodClose>lambdaQuery()
                .eq(StockPeriodClose::getId, id)
                .last("LIMIT 1"));
    }
}
