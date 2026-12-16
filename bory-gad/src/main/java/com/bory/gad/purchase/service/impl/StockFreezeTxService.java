package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockFreeze;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockFreezeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 冻结写事务：available → frozen 占用与释放均走余额条件 SQL，同事务落冻结记录与审计留痕。
 */
@Service
public class StockFreezeTxService {

    static final String BIZ = "GAD_STOCK_FREEZE";

    private static final String LABEL = "库存冻结记录";

    private final StockFreezeMapper freezeMapper;

    private final StockBalanceMapper balanceMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public StockFreezeTxService(StockFreezeMapper freezeMapper, StockBalanceMapper balanceMapper,
                                AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.freezeMapper = freezeMapper;
        this.balanceMapper = balanceMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockFreeze freeze, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = balanceMapper.holdForFreeze(freeze.getCompanyId(), freeze.getItemId(),
                freeze.getLocationId(), freeze.getLotNo(), freeze.getFreezeQty());
        if (rows == 0) {
            StockBalance latest = balanceMapper.selectByDimension(freeze.getCompanyId(), freeze.getItemId(),
                    freeze.getLocationId(), freeze.getLotNo());
            String available = latest == null || latest.getAvailableQty() == null
                    ? "0" : latest.getAvailableQty().toPlainString();
            throw new ServiceException("可用量不足，无法冻结：当前可用 " + available
                    + "，本次冻结 " + freeze.getFreezeQty().toPlainString() + "，请刷新后重试");
        }
        freeze.setFrozenBy(operator.getOperatorId());
        freeze.setFrozenAt(now);
        freeze.setCreatedAt(now);
        freezeMapper.insert(freeze);
        auditTrail.logStatus(freeze.getCompanyId(), BIZ, freeze.getId(), StatusLog.DIM_BUSINESS,
                null, StockFreeze.STATUS_FROZEN, "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, freeze.getId(),
                freeze.getCompanyId(), operator.getOperatorId());
        return freeze.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void release(Long companyId, StockFreeze current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int balanceRows = balanceMapper.releaseFreeze(companyId, current.getItemId(), current.getLocationId(),
                current.getLotNo(), current.getFreezeQty());
        if (balanceRows == 0) {
            throw new ServiceException("冻结余额异常或已被处理，无法解冻，请刷新后重试");
        }
        StockFreeze patch = new StockFreeze();
        patch.setStatus(StockFreeze.STATUS_RELEASED);
        patch.setReleasedBy(operator.getOperatorId());
        patch.setReleasedAt(now);
        patch.setReleaseReason(reason);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(now);
        int rows = freezeMapper.update(patch, Wrappers.<StockFreeze>lambdaUpdate()
                .eq(StockFreeze::getId, current.getId())
                .eq(StockFreeze::getCompanyId, companyId)
                .eq(StockFreeze::getStatus, StockFreeze.STATUS_FROZEN));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockFreeze.STATUS_FROZEN, StockFreeze.STATUS_RELEASED, SupplyActions.RELEASE, operator, reason);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_REVIEW,
                null, StockFreeze.STATUS_RELEASED, SupplyActions.RELEASE, operator, reason);
        auditTrail.logReview(companyId, BIZ, current.getId(), current.getFreezeNo(), SupplyActions.RELEASE,
                StockFreeze.STATUS_FROZEN, StockFreeze.STATUS_RELEASED, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, StockFreeze current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int balanceRows = balanceMapper.releaseFreeze(companyId, current.getItemId(), current.getLocationId(),
                current.getLotNo(), current.getFreezeQty());
        if (balanceRows == 0) {
            throw new ServiceException("冻结余额异常或已被处理，无法取消冻结，请刷新后重试");
        }
        StockFreeze patch = new StockFreeze();
        patch.setStatus(StockFreeze.STATUS_CANCELLED);
        patch.setReleasedBy(operator.getOperatorId());
        patch.setReleasedAt(now);
        patch.setReleaseReason(reason);
        int rows = freezeMapper.update(patch, Wrappers.<StockFreeze>lambdaUpdate()
                .eq(StockFreeze::getId, current.getId())
                .eq(StockFreeze::getCompanyId, companyId)
                .eq(StockFreeze::getStatus, StockFreeze.STATUS_FROZEN));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockFreeze.STATUS_FROZEN, StockFreeze.STATUS_CANCELLED, SupplyActions.CANCEL, operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    StockFreeze selectInCompany(Long companyId, Long id) {
        return freezeMapper.selectOne(Wrappers.<StockFreeze>lambdaQuery()
                .eq(StockFreeze::getId, id)
                .eq(StockFreeze::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
