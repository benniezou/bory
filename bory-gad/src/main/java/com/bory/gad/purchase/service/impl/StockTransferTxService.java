package com.bory.gad.purchase.service.impl;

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
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.domain.StockTransfer;
import com.bory.gad.purchase.domain.StockTransferLine;
import com.bory.gad.purchase.dto.StockTransferReceiveItem;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import com.bory.gad.purchase.mapper.StockTransferLineMapper;
import com.bory.gad.purchase.mapper.StockTransferMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 调拨单写事务。
 *
 * <p>发运（APPROVED→IN_TRANSIT）扣调出仓可用，接收（IN_TRANSIT→COMPLETED，允许分批）
 * 回补调入仓可用；每行一条调拨流水，均同事务落库存、留痕、记幂等。
 */
@Service
public class StockTransferTxService {

    static final String BIZ = "GAD_STOCK_TRANSFER";

    static final String NUMBER_BIZ = BIZ;

    static final String NUMBER_TXN = "GAD_STOCK_TRANSACTION";

    private static final String LABEL = "行政库存调拨单";

    private static final String LABEL_LINE = "调拨明细行";

    private final StockTransferMapper transferMapper;

    private final StockTransferLineMapper lineMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockTransferTxService(StockTransferMapper transferMapper, StockTransferLineMapper lineMapper,
                                  StockBalanceMapper balanceMapper, StockTransactionMapper transactionMapper,
                                  AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                  BusinessNumberGenerator numberGenerator) {
        this.transferMapper = transferMapper;
        this.lineMapper = lineMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockTransfer transfer, List<StockTransferLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        transfer.setCreatedAt(now);
        transfer.setCreatedBy(operator.getOperatorId());
        transfer.setUpdatedAt(now);
        transfer.setUpdatedBy(operator.getOperatorId());
        transferMapper.insert(transfer);
        for (StockTransferLine line : lines) {
            line.setTransferId(transfer.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        auditTrail.logStatus(transfer.getCompanyId(), BIZ, transfer.getId(), StatusLog.DIM_BUSINESS,
                null, transfer.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, transfer.getId(),
                transfer.getCompanyId(), operator.getOperatorId());
        return transfer.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, StockTransfer patch, List<StockTransferLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = transferMapper.update(patch, Wrappers.<StockTransfer>lambdaUpdate()
                .eq(StockTransfer::getId, patch.getId())
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StockTransfer::getStatus, StockTransfer.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockTransferLine>lambdaQuery()
                .eq(StockTransferLine::getTransferId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (StockTransferLine line : lines) {
            line.setId(null);
            line.setTransferId(patch.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockTransfer patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = transferMapper.update(patch, Wrappers.<StockTransfer>lambdaUpdate()
                .eq(StockTransfer::getId, id)
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StockTransfer::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, patch.getTransferNo(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 发运：APPROVED → IN_TRANSIT，逐行扣调出仓可用并落 TRANSFER_OUT 流水。 */
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long companyId, StockTransfer current, List<StockTransferLine> lines,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        for (StockTransferLine line : lines) {
            BigDecimal qty = line.getTransferQty();
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    current.getSourceLocationId(), line.getLotNo());
            if (balance == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行调出仓位无库存记录，不能发运");
            }
            int rows = balanceMapper.decreaseOnHandAndAvailable(companyId, line.getItemId(),
                    current.getSourceLocationId(), line.getLotNo(), qty, now);
            if (rows == 0) {
                StockBalance latest = balanceMapper.selectByDimension(companyId, line.getItemId(),
                        current.getSourceLocationId(), line.getLotNo());
                String available = latest == null ? "0" : latest.getAvailableQty().toPlainString();
                throw new ServiceException("第 " + line.getLineNo() + " 行调出可用量不足：当前可用 " + available
                        + "，本次需 " + qty.toPlainString() + "，请刷新后重试");
            }
            BigDecimal unitCost = balance.getAverageUnitCost() == null ? BigDecimal.ZERO : balance.getAverageUnitCost();
            StockTransaction txn = new StockTransaction();
            txn.setCompanyId(companyId);
            txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
            txn.setTransactionType(StockTransaction.TYPE_TRANSFER_OUT);
            txn.setBusinessType(BIZ);
            txn.setBusinessId(current.getId());
            txn.setBusinessLineId(line.getId());
            txn.setItemId(line.getItemId());
            txn.setLocationId(current.getSourceLocationId());
            txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
            txn.setDirection(StockTransaction.DIRECTION_OUT);
            txn.setQuantity(qty);
            txn.setUnitCode(line.getUnitCode());
            txn.setUnitCost(unitCost);
            txn.setAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
            txn.setBalanceBefore(balance.getOnHandQty());
            txn.setBalanceAfter(balance.getOnHandQty().subtract(qty));
            txn.setIdempotencyKey("TRANSFER_SHIP:" + current.getId() + ":" + line.getId());
            txn.setTransactionAt(now);
            txn.setOperatorId(operator.getOperatorId());
            txn.setCreatedAt(now);
            transactionMapper.insert(txn);

            StockTransferLine linePatch = new StockTransferLine();
            linePatch.setShippedQty(qty);
            linePatch.setReceivedQty(BigDecimal.ZERO);
            linePatch.setUnitCost(unitCost);
            linePatch.setLineStatus(StockTransferLine.LINE_SHIPPED);
            linePatch.setUpdatedAt(now);
            int lineRows = lineMapper.update(linePatch, Wrappers.<StockTransferLine>lambdaUpdate()
                    .eq(StockTransferLine::getId, line.getId())
                    .eq(StockTransferLine::getLineStatus, StockTransferLine.LINE_PENDING));
            OptimisticLockUtils.checkUpdated(lineRows, LABEL_LINE);
        }
        StockTransfer patch = new StockTransfer();
        patch.setStatus(StockTransfer.STATUS_IN_TRANSIT);
        patch.setShippedBy(operator.getOperatorId());
        patch.setShippedAt(now);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = transferMapper.update(patch, Wrappers.<StockTransfer>lambdaUpdate()
                .eq(StockTransfer::getId, current.getId())
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StockTransfer::getStatus, StockTransfer.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockTransfer.STATUS_APPROVED, StockTransfer.STATUS_IN_TRANSIT, SupplyActions.SHIP, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /**
     * 接收：IN_TRANSIT →（全部收齐）COMPLETED，支持分批接收。
     *
     * <p>每行接收量不得超过「发运量 − 已接收量」；调入仓余额不存在时补建（唯一键冲突重试）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long companyId, StockTransfer current, List<StockTransferLine> lines,
                        List<StockTransferReceiveItem> items, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, StockTransferLine> lineMap = new HashMap<>();
        for (StockTransferLine line : lines) {
            lineMap.put(line.getId(), line);
        }
        Set<Long> seen = new HashSet<>();
        for (StockTransferReceiveItem item : items) {
            if (item == null || item.getLineId() == null) {
                throw new ServiceException("接收明细缺少行ID");
            }
            if (!seen.add(item.getLineId())) {
                throw new ServiceException("接收明细存在重复行，请合并后重试");
            }
            StockTransferLine line = lineMap.get(item.getLineId());
            if (line == null) {
                throw new ServiceException("调拨明细不存在或不属于本单");
            }
            if (!StockTransferLine.LINE_SHIPPED.equals(line.getLineStatus())
                    && !StockTransferLine.LINE_PARTIAL.equals(line.getLineStatus())) {
                throw new ServiceException("第 " + line.getLineNo() + " 行当前状态不允许接收：" + line.getLineStatus());
            }
            BigDecimal qty = item.getReceivedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行接收数量必须大于 0");
            }
            BigDecimal shipped = line.getShippedQty() == null ? BigDecimal.ZERO : line.getShippedQty();
            BigDecimal already = line.getReceivedQty() == null ? BigDecimal.ZERO : line.getReceivedQty();
            BigDecimal remaining = shipped.subtract(already);
            if (qty.compareTo(remaining) > 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行接收数量超过待接收数量：最多可收 "
                        + remaining.toPlainString());
            }
            BigDecimal newReceived = already.add(qty);
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    current.getTargetLocationId(), line.getLotNo());
            BigDecimal before = balance == null ? BigDecimal.ZERO : balance.getOnHandQty();
            BigDecimal unitCost = line.getUnitCost() == null ? BigDecimal.ZERO : line.getUnitCost();
            if (balance == null) {
                try {
                    balanceMapper.insert(newBalance(companyId, current.getTargetLocationId(), line, qty, unitCost, now));
                } catch (DuplicateKeyException ex) {
                    if (balanceMapper.increaseOnHandAndAvailable(companyId, line.getItemId(),
                            current.getTargetLocationId(), line.getLotNo(), qty, now) == 0) {
                        throw new ServiceException("调入库存余额并发更新冲突，请刷新后重试");
                    }
                }
            } else if (balanceMapper.increaseOnHandAndAvailable(companyId, line.getItemId(),
                    current.getTargetLocationId(), line.getLotNo(), qty, now) == 0) {
                throw new ServiceException("调入库存余额并发更新冲突，请刷新后重试");
            }
            StockTransaction txn = new StockTransaction();
            txn.setCompanyId(companyId);
            txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
            txn.setTransactionType(StockTransaction.TYPE_TRANSFER_IN);
            txn.setBusinessType(BIZ);
            txn.setBusinessId(current.getId());
            txn.setBusinessLineId(line.getId());
            txn.setItemId(line.getItemId());
            txn.setLocationId(current.getTargetLocationId());
            txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
            txn.setDirection(StockTransaction.DIRECTION_IN);
            txn.setQuantity(qty);
            txn.setUnitCode(line.getUnitCode());
            txn.setUnitCost(unitCost);
            txn.setAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
            txn.setBalanceBefore(before);
            txn.setBalanceAfter(before.add(qty));
            txn.setIdempotencyKey("TRANSFER_RECEIVE:" + current.getId() + ":" + line.getId() + ":"
                    + newReceived.stripTrailingZeros().toPlainString());
            txn.setTransactionAt(now);
            txn.setOperatorId(operator.getOperatorId());
            txn.setCreatedAt(now);
            transactionMapper.insert(txn);

            String lineStatus = newReceived.compareTo(shipped) >= 0
                    ? StockTransferLine.LINE_RECEIVED : StockTransferLine.LINE_PARTIAL;
            StockTransferLine linePatch = new StockTransferLine();
            linePatch.setReceivedQty(newReceived);
            linePatch.setLineStatus(lineStatus);
            linePatch.setUpdatedAt(now);
            int lineRows = lineMapper.update(linePatch, Wrappers.<StockTransferLine>lambdaUpdate()
                    .eq(StockTransferLine::getId, line.getId())
                    .eq(StockTransferLine::getReceivedQty, already));
            OptimisticLockUtils.checkUpdated(lineRows, LABEL_LINE);
            line.setReceivedQty(newReceived);
            line.setLineStatus(lineStatus);
        }
        boolean allReceived = true;
        for (StockTransferLine line : lines) {
            if (!StockTransferLine.LINE_CANCELLED.equals(line.getLineStatus())
                    && !StockTransferLine.LINE_RECEIVED.equals(line.getLineStatus())) {
                allReceived = false;
                break;
            }
        }
        StockTransfer patch = new StockTransfer();
        if (allReceived) {
            patch.setStatus(StockTransfer.STATUS_COMPLETED);
        }
        patch.setReceivedBy(operator.getOperatorId());
        patch.setReceivedAt(now);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = transferMapper.update(patch, Wrappers.<StockTransfer>lambdaUpdate()
                .eq(StockTransfer::getId, current.getId())
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StockTransfer::getStatus, StockTransfer.STATUS_IN_TRANSIT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        String toStatus = allReceived ? StockTransfer.STATUS_COMPLETED : StockTransfer.STATUS_IN_TRANSIT;
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockTransfer.STATUS_IN_TRANSIT, toStatus, SupplyActions.RECEIVE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, StockTransfer current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = transferMapper.delete(Wrappers.<StockTransfer>lambdaQuery()
                .eq(StockTransfer::getId, current.getId())
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StockTransfer::getStatus, StockTransfer.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockTransferLine>lambdaQuery()
                .eq(StockTransferLine::getTransferId, current.getId()));
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockTransfer.STATUS_DRAFT, "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    StockTransfer selectInCompany(Long companyId, Long id) {
        return transferMapper.selectOne(Wrappers.<StockTransfer>lambdaQuery()
                .eq(StockTransfer::getId, id)
                .eq(StockTransfer::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private StockBalance newBalance(Long companyId, Long locationId, StockTransferLine line,
                                    BigDecimal qty, BigDecimal unitCost, LocalDateTime now) {
        StockBalance balance = new StockBalance();
        balance.setCompanyId(companyId);
        balance.setItemId(line.getItemId());
        balance.setLocationId(locationId);
        balance.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
        balance.setUnitCode(line.getUnitCode());
        balance.setOnHandQty(qty);
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(BigDecimal.ZERO);
        balance.setAvailableQty(qty);
        balance.setAverageUnitCost(unitCost);
        balance.setInventoryAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
        balance.setVersionNo(0L);
        balance.setLastTransactionAt(now);
        balance.setUpdatedAt(now);
        return balance;
    }
}
