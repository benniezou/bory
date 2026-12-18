package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockReversal;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockReversalMapper;
import com.bory.gad.purchase.mapper.StockScrapMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.purchase.mapper.StockTransferMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 冲销写事务：过账时按原流水方向反向落 REVERSAL 流水；
 * 原流水为出库则冲销回补库存，原流水为入库则扣减库存（要求可用量充足）。
 */
@Service
public class StockReversalTxService {

    private static final Logger log = LoggerFactory.getLogger(StockReversalTxService.class);

    static final String BIZ = "GAD_STOCK_REVERSAL";

    static final String NUMBER_BIZ = BIZ;

    static final String NUMBER_TXN = "GAD_STOCK_TRANSACTION";

    private static final String LABEL = "库存业务冲销单";

    private final StockReversalMapper reversalMapper;

    private final StockTransactionMapper transactionMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransferMapper transferMapper;

    private final StockScrapMapper scrapMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockReversalTxService(StockReversalMapper reversalMapper, StockTransactionMapper transactionMapper,
                                  StockBalanceMapper balanceMapper, StockTransferMapper transferMapper,
                                  StockScrapMapper scrapMapper, AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard,
                                  BusinessNumberGenerator numberGenerator) {
        this.reversalMapper = reversalMapper;
        this.transactionMapper = transactionMapper;
        this.balanceMapper = balanceMapper;
        this.transferMapper = transferMapper;
        this.scrapMapper = scrapMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockReversal reversal, OperatorContext operator, String idempotencyKey, String fingerprint) {
        reversal.setCreatedAt(LocalDateTime.now());
        reversalMapper.insert(reversal);
        auditTrail.logStatus(reversal.getCompanyId(), BIZ, reversal.getId(), StatusLog.DIM_BUSINESS,
                null, reversal.getStatus(), "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, reversal.getId(),
                reversal.getCompanyId(), operator.getOperatorId());
        return reversal.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockReversal patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, String businessNo,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = reversalMapper.update(patch, Wrappers.<StockReversal>lambdaUpdate()
                .eq(StockReversal::getId, id)
                .eq(StockReversal::getCompanyId, companyId)
                .eq(StockReversal::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, businessNo, actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 过账：APPROVED → POSTED，反向过账并回写冲销流水。 */
    @Transactional(rollbackFor = Exception.class)
    public void post(Long companyId, StockReversal current, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        StockTransaction original = transactionMapper.selectOne(Wrappers.<StockTransaction>lambdaQuery()
                .eq(StockTransaction::getId, current.getOriginalTransactionId())
                .eq(StockTransaction::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (original == null) {
            throw new ServiceException("原库存流水不存在或无权访问");
        }
        LocalDateTime now = LocalDateTime.now();
        BigDecimal qty = current.getReversalQty();
        String lotForSql = original.getLotNo();
        boolean originalOut = StockTransaction.DIRECTION_OUT.equals(original.getDirection());
        String newDirection = originalOut ? StockTransaction.DIRECTION_IN : StockTransaction.DIRECTION_OUT;
        StockBalance balance = balanceMapper.selectByDimension(companyId, original.getItemId(),
                original.getLocationId(), lotForSql);
        BigDecimal before = balance == null || balance.getOnHandQty() == null
                ? BigDecimal.ZERO : balance.getOnHandQty();
        BigDecimal after;
        if (originalOut) {
            if (balance == null) {
                StockBalance fresh = new StockBalance();
                fresh.setCompanyId(companyId);
                fresh.setItemId(original.getItemId());
                fresh.setLocationId(original.getLocationId());
                fresh.setLotNo(original.getLotNo() == null ? "" : original.getLotNo());
                fresh.setUnitCode(original.getUnitCode());
                fresh.setOnHandQty(BigDecimal.ZERO);
                fresh.setReservedQty(BigDecimal.ZERO);
                fresh.setFrozenQty(BigDecimal.ZERO);
                fresh.setAvailableQty(BigDecimal.ZERO);
                fresh.setAverageUnitCost(original.getUnitCost() == null ? BigDecimal.ZERO : original.getUnitCost());
                fresh.setInventoryAmount(BigDecimal.ZERO);
                fresh.setVersionNo(0L);
                try {
                    balanceMapper.insert(fresh);
                } catch (DuplicateKeyException ex) {
                    // 并发下另一事务已建余额行，直接走条件累加
                    log.warn("库存余额行并发创建冲突，转条件累加: companyId={}, itemId={}, locationId={}, lotNo={}",
                            companyId, original.getItemId(), original.getLocationId(), lotForSql, ex);
                }
            }
            int rows = balanceMapper.increaseOnHandAndAvailable(companyId, original.getItemId(),
                    original.getLocationId(), lotForSql, qty, now);
            if (rows == 0) {
                throw new ServiceException("并发更新冲突，请刷新后重试");
            }
            after = before.add(qty);
        } else {
            int rows = balanceMapper.decreaseOnHandAndAvailable(companyId, original.getItemId(),
                    original.getLocationId(), lotForSql, qty, now);
            if (rows == 0) {
                throw new ServiceException("原入库对应的库存已被占用或冻结，当前可用不足，不能冲销");
            }
            after = before.subtract(qty);
        }
        BigDecimal unitCost = original.getUnitCost() == null ? BigDecimal.ZERO : original.getUnitCost();
        BigDecimal amount = unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        StockTransaction txn = new StockTransaction();
        txn.setCompanyId(companyId);
        txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
        txn.setTransactionType(StockTransaction.TYPE_REVERSAL);
        txn.setBusinessType(BIZ);
        txn.setBusinessId(current.getId());
        txn.setBusinessLineId(null);
        txn.setItemId(original.getItemId());
        txn.setLocationId(original.getLocationId());
        txn.setLotNo(original.getLotNo() == null ? "" : original.getLotNo());
        txn.setDirection(newDirection);
        txn.setQuantity(qty);
        txn.setUnitCode(original.getUnitCode());
        txn.setUnitCost(unitCost);
        txn.setAmount(amount);
        txn.setBalanceBefore(before);
        txn.setBalanceAfter(after);
        txn.setReversalOfId(original.getId());
        txn.setIdempotencyKey("REVERSAL:" + current.getId());
        txn.setTransactionAt(now);
        txn.setOperatorId(operator.getOperatorId());
        txn.setCreatedAt(now);
        transactionMapper.insert(txn);

        StockReversal patch = new StockReversal();
        patch.setStatus(StockReversal.STATUS_POSTED);
        patch.setPostedAt(now);
        patch.setReversalTransactionId(txn.getId());
        int rows = reversalMapper.update(patch, Wrappers.<StockReversal>lambdaUpdate()
                .eq(StockReversal::getId, current.getId())
                .eq(StockReversal::getCompanyId, companyId)
                .eq(StockReversal::getStatus, StockReversal.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (StockReversal.TYPE_FULL.equals(current.getReversalType()) && current.getOriginalBusinessId() != null) {
            if ("GAD_STOCK_TRANSFER".equals(current.getOriginalType())) {
                transferMapper.markReversed(companyId, current.getOriginalBusinessId());
            } else if ("GAD_STOCK_SCRAP".equals(current.getOriginalType())) {
                scrapMapper.markReversed(companyId, current.getOriginalBusinessId());
            }
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockReversal.STATUS_APPROVED, StockReversal.STATUS_POSTED, SupplyActions.POST, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    StockReversal selectInCompany(Long companyId, Long id) {
        return reversalMapper.selectOne(Wrappers.<StockReversal>lambdaQuery()
                .eq(StockReversal::getId, id)
                .eq(StockReversal::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
