package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockIssueLine;
import com.bory.gad.purchase.domain.StockReturn;
import com.bory.gad.purchase.domain.StockReturnLine;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockIssueLineMapper;
import com.bory.gad.purchase.mapper.StockReturnLineMapper;
import com.bory.gad.purchase.mapper.StockReturnMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退库单写事务。
 *
 * <p>确认过账链（单事务）：主表状态 CAS → 逐行按检查分类回补余额 →
 * 每行一条 IN 流水 → 原领用行 returned_qty 条件累加 → 状态日志/审核留痕 → 幂等记录。
 *
 * <p>三分类映射（02.2.3 §4.3 冻结口径）：
 * GOOD → on_hand/available 同增；OPENED/OTHER 待检 → on_hand/frozen 同增（隔离，可用不变）；
 * DAMAGED 与拒收数量不进任何库存状态，报废由 02.2.6 独立单承载（无流水）。
 */
@Service
public class StockReturnTxService {

    static final String BIZ = "GAD_STOCK_RETURN";

    /** 退库单号池 GAD-SR；库存流水另用 GAD-TX（见 20261216_gad02_number_rule_stock_txn.sql） */
    static final String NUMBER_BIZ = BIZ;

    private static final String LABEL = "行政退库单";

    private final StockReturnMapper returnMapper;

    private final StockReturnLineMapper returnLineMapper;

    private final StockIssueLineMapper issueLineMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockReturnTxService(StockReturnMapper returnMapper, StockReturnLineMapper returnLineMapper,
                                StockIssueLineMapper issueLineMapper, StockBalanceMapper balanceMapper,
                                StockTransactionMapper transactionMapper, AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard, BusinessNumberGenerator numberGenerator) {
        this.returnMapper = returnMapper;
        this.returnLineMapper = returnLineMapper;
        this.issueLineMapper = issueLineMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockReturn record, List<StockReturnLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setCreatedBy(operator.getOperatorId());
        record.setDelFlag("0");
        returnMapper.insert(record);
        for (StockReturnLine line : lines) {
            line.setReturnId(record.getId());
            line.setCreatedAt(now);
            returnLineMapper.insert(line);
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(),
                record.getCompanyId(), operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, StockReturn patch, List<StockReturnLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = returnMapper.update(patch, Wrappers.<StockReturn>lambdaUpdate()
                .eq(StockReturn::getId, patch.getId())
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StockReturn::getStatus, StockReturn.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        returnLineMapper.delete(Wrappers.<StockReturnLine>lambdaQuery()
                .eq(StockReturnLine::getReturnId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (StockReturnLine line : lines) {
            line.setId(null);
            line.setReturnId(patch.getId());
            line.setCreatedAt(now);
            returnLineMapper.insert(line);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                companyId, operator.getOperatorId());
    }

    /** 状态/审核维度流转 CAS（提交、检查驳回、取消）。 */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockReturn patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = returnMapper.update(patch, Wrappers.<StockReturn>lambdaUpdate()
                .eq(StockReturn::getId, id)
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StockReturn::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, patch.getReturnNo(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 检查动作落库：更新各行检查段 + 主表 review 结论（状态不变，等待库存确认；全拒收则转 REJECTED）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long companyId, StockReturn current, List<StockReturnLine> linePatches,
                       StockReturn patch, String toStatus, String reviewTo, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = returnMapper.update(patch, Wrappers.<StockReturn>lambdaUpdate()
                .eq(StockReturn::getId, current.getId())
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StockReturn::getStatus, StockReturn.STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (StockReturnLine linePatch : linePatches) {
            returnLineMapper.updateById(linePatch);
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_REVIEW,
                current.getReviewResult(), reviewTo, "REVIEW", operator, reason);
        auditTrail.logReview(companyId, BIZ, current.getId(), current.getReturnNo(), "REVIEW",
                StockReturn.STATUS_SUBMITTED, toStatus, operator, reason, null);
        if (!StockReturn.STATUS_SUBMITTED.equals(toStatus)) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    StockReturn.STATUS_SUBMITTED, toStatus, "REVIEW", operator, reason);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 确认过账（见类注释的三分类映射）。 */
    @Transactional(rollbackFor = Exception.class)
    public void confirmPosting(Long companyId, StockReturn current, List<StockReturnLine> lines,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        for (StockReturnLine line : lines) {
            BigDecimal qty = line.getAcceptedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            boolean isolated = StockReturnLine.QUALITY_OPENED.equals(line.getQualityCondition())
                    || StockReturnLine.QUALITY_OTHER.equals(line.getQualityCondition());
            if (StockReturnLine.QUALITY_DAMAGED.equals(line.getQualityCondition())) {
                // 破损不回补任何库存状态：报废处置走 02.2.6 独立单
                continue;
            }
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    line.getLocationId(), line.getLotNo());
            BigDecimal before = balance == null ? BigDecimal.ZERO : balance.getOnHandQty();
            BigDecimal unitCost = resolveUnitCost(current.getIssueId(), line);
            if (balance == null) {
                try {
                    balanceMapper.insert(newBalance(companyId, line, qty, isolated, unitCost, now));
                } catch (DuplicateKeyException ex) {
                    if (!applyIncrement(companyId, line, qty, isolated, now)) {
                        throw new ServiceException("库存余额并发更新冲突，请刷新后重试");
                    }
                }
            } else if (!applyIncrement(companyId, line, qty, isolated, now)) {
                throw new ServiceException("库存余额并发更新冲突，请刷新后重试");
            }

            StockTransaction txn = new StockTransaction();
            txn.setCompanyId(companyId);
            txn.setTransactionNo(numberGenerator.next(NUMBER_BIZ, null));
            txn.setTransactionType(StockTransaction.TYPE_RETURN);
            txn.setBusinessType(BIZ);
            txn.setBusinessId(current.getId());
            txn.setBusinessLineId(line.getId());
            txn.setItemId(line.getItemId());
            txn.setLocationId(line.getLocationId());
            txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
            txn.setDirection(StockTransaction.DIRECTION_IN);
            txn.setQuantity(qty);
            txn.setUnitCode(line.getUnitCode());
            txn.setUnitCost(unitCost);
            txn.setAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
            txn.setBalanceBefore(before);
            txn.setBalanceAfter(before.add(qty));
            txn.setIdempotencyKey("RETURN:" + current.getId() + ":" + line.getId());
            txn.setTransactionAt(now);
            txn.setOperatorId(operator.getOperatorId());
            txn.setCreatedAt(now);
            transactionMapper.insert(txn);

            int capped = issueLineMapper.increaseReturnedCapped(companyId, line.getIssueLineId(), qty);
            if (capped == 0) {
                throw new ServiceException("回写领用行失败：累计退回数量超过已发放数量或原单状态已变化，请刷新后重试");
            }
        }
        StockReturn patch = new StockReturn();
        patch.setStatus(StockReturn.STATUS_CONFIRMED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(now);
        int rows = returnMapper.update(patch, Wrappers.<StockReturn>lambdaUpdate()
                .eq(StockReturn::getId, current.getId())
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StockReturn::getStatus, StockReturn.STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockReturn.STATUS_SUBMITTED, StockReturn.STATUS_CONFIRMED, "CONFIRM", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, StockReturn current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = returnMapper.update(null, Wrappers.<StockReturn>lambdaUpdate()
                .set(StockReturn::getDelFlag, "2")
                .eq(StockReturn::getId, current.getId())
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StockReturn::getStatus, StockReturn.STATUS_DRAFT)
                .eq(StockReturn::getDelFlag, "0"));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockReturn.STATUS_DRAFT, "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    private boolean applyIncrement(Long companyId, StockReturnLine line, BigDecimal qty,
                                   boolean isolated, LocalDateTime now) {
        int rows = isolated
                ? balanceMapper.addIsolatedForReturn(companyId, line.getItemId(), line.getLocationId(),
                        line.getLotNo(), qty, now)
                : balanceMapper.addAvailableForReturn(companyId, line.getItemId(), line.getLocationId(),
                        line.getLotNo(), qty, now);
        return rows > 0;
    }

    private StockBalance newBalance(Long companyId, StockReturnLine line, BigDecimal qty,
                                    boolean isolated, BigDecimal unitCost, LocalDateTime now) {
        StockBalance balance = new StockBalance();
        balance.setCompanyId(companyId);
        balance.setItemId(line.getItemId());
        balance.setLocationId(line.getLocationId());
        balance.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
        balance.setUnitCode(line.getUnitCode());
        balance.setOnHandQty(qty);
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(isolated ? qty : BigDecimal.ZERO);
        balance.setAvailableQty(isolated ? BigDecimal.ZERO : qty);
        balance.setAverageUnitCost(unitCost);
        balance.setInventoryAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
        balance.setVersionNo(0L);
        balance.setLastTransactionAt(now);
        balance.setUpdatedAt(now);
        return balance;
    }

    /** 成本口径：取原领用行出库单价快照（加权平均成本在 02.2.6/核算线细化）。 */
    private BigDecimal resolveUnitCost(Long issueId, StockReturnLine line) {
        if (issueId == null || line.getIssueLineId() == null) {
            return BigDecimal.ZERO;
        }
        StockIssueLine source = issueLineMapper.selectOne(Wrappers.<StockIssueLine>lambdaQuery()
                .eq(StockIssueLine::getId, line.getIssueLineId())
                .last("LIMIT 1"));
        return source == null || source.getUnitCost() == null ? BigDecimal.ZERO : source.getUnitCost();
    }

    /** 归属校验：company_id 谓词与被查对象同语句。 */
    StockReturn selectInCompany(Long companyId, Long id) {
        return returnMapper.selectOne(Wrappers.<StockReturn>lambdaQuery()
                .eq(StockReturn::getId, id)
                .eq(StockReturn::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
