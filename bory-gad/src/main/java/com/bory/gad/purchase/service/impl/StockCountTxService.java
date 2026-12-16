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
import com.bory.gad.purchase.domain.StockCount;
import com.bory.gad.purchase.domain.StockCountLine;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockCountEntryItem;
import com.bory.gad.purchase.dto.StockCountRecountItem;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockCountLineMapper;
import com.bory.gad.purchase.mapper.StockCountMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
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
import java.util.Objects;
import java.util.Set;

/**
 * 盘点单写事务。
 *
 * <p>发布即锁账面快照（book_qty）；录入与复盘只回写明细，不改库存；
 * 过账（APPROVED→POSTED）才按「复盘后有效数量 − 账面数量」生成盘盈/盘亏流水并增减余额。
 */
@Service
public class StockCountTxService {

    static final String BIZ = "GAD_STOCK_COUNT";

    static final String NUMBER_BIZ = BIZ;

    static final String NUMBER_TXN = "GAD_STOCK_TRANSACTION";

    private static final String LABEL = "行政库存盘点单";

    private static final String LABEL_LINE = "盘点明细行";

    private final StockCountMapper countMapper;

    private final StockCountLineMapper lineMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockCountTxService(StockCountMapper countMapper, StockCountLineMapper lineMapper,
                               StockBalanceMapper balanceMapper, StockTransactionMapper transactionMapper,
                               AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                               BusinessNumberGenerator numberGenerator) {
        this.countMapper = countMapper;
        this.lineMapper = lineMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockCount count, OperatorContext operator, String idempotencyKey,
                       String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        count.setCreatedAt(now);
        count.setCreatedBy(operator.getOperatorId());
        count.setUpdatedAt(now);
        countMapper.insert(count);
        auditTrail.logStatus(count.getCompanyId(), BIZ, count.getId(), StatusLog.DIM_BUSINESS,
                null, count.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, count.getId(),
                count.getCompanyId(), operator.getOperatorId());
        return count.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, StockCount patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, patch.getId())
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, StockCount.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockCount patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, id)
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, patch.getCountNo(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 发布：DRAFT → RELEASED，写入盘点范围快照明细（book_qty = 当前现存）。 */
    @Transactional(rollbackFor = Exception.class)
    public void release(Long companyId, StockCount current, List<StockCountLine> lines,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_RELEASED);
        patch.setCountNo(current.getCountNo());
        patch.setSnapshotAt(now);
        patch.setUpdatedAt(now);
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, current.getId())
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, StockCount.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (StockCountLine line : lines) {
            line.setCountId(current.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockCount.STATUS_DRAFT, StockCount.STATUS_RELEASED, SupplyActions.RELEASE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 实盘录入：RELEASED/COUNTING 可录入；录入后若原为 RELEASED 则推进到 COUNTING。 */
    @Transactional(rollbackFor = Exception.class)
    public void entry(Long companyId, StockCount current, List<StockCountEntryItem> items,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, StockCountLine> lineMap = loadLineMap(current.getId());
        Set<Long> seen = new HashSet<>();
        for (StockCountEntryItem item : items) {
            if (item == null || item.getLineId() == null) {
                throw new ServiceException("录入明细缺少行ID");
            }
            if (!seen.add(item.getLineId())) {
                throw new ServiceException("录入明细存在重复行，请合并后重试");
            }
            StockCountLine line = lineMap.get(item.getLineId());
            if (line == null) {
                throw new ServiceException("盘点明细不存在或不属于本单");
            }
            if (!StockCountLine.LINE_PENDING.equals(line.getLineStatus())
                    && !StockCountLine.LINE_COUNTED.equals(line.getLineStatus())) {
                throw new ServiceException("第 " + line.getLineNo() + " 行已复盘或已过账，不能修改实盘数量");
            }
            BigDecimal countedQty = item.getCountedQty();
            if (countedQty == null || countedQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行实盘数量不能为空且不能为负数");
            }
            BigDecimal bookQty = line.getBookQty() == null ? BigDecimal.ZERO : line.getBookQty();
            BigDecimal difference = countedQty.subtract(bookQty);
            String reason = trimToNull(item.getDifferenceReason(), 300);
            if (difference.compareTo(BigDecimal.ZERO) != 0 && reason == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行存在盘点差异，必须填写差异原因");
            }
            StockCountLine linePatch = new StockCountLine();
            linePatch.setCountedQty(countedQty);
            linePatch.setDifferenceQty(difference);
            linePatch.setDifferenceReason(reason);
            linePatch.setCounterId(operator.getOperatorId());
            linePatch.setCountedAt(now);
            linePatch.setLineStatus(StockCountLine.LINE_COUNTED);
            linePatch.setUpdatedAt(now);
            int lineRows = lineMapper.update(linePatch, Wrappers.<StockCountLine>lambdaUpdate()
                    .eq(StockCountLine::getId, line.getId())
                    .eq(StockCountLine::getCountId, current.getId())
                    .in(StockCountLine::getLineStatus, StockCountLine.LINE_PENDING, StockCountLine.LINE_COUNTED));
            OptimisticLockUtils.checkUpdated(lineRows, LABEL_LINE);
        }
        if (StockCount.STATUS_RELEASED.equals(current.getStatus())) {
            StockCount patch = new StockCount();
            patch.setStatus(StockCount.STATUS_COUNTING);
            patch.setCountNo(current.getCountNo());
            patch.setUpdatedAt(now);
            int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                    .eq(StockCount::getId, current.getId())
                    .eq(StockCount::getCompanyId, companyId)
                    .eq(StockCount::getStatus, StockCount.STATUS_RELEASED));
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    StockCount.STATUS_RELEASED, StockCount.STATUS_COUNTING, SupplyActions.ENTRY, operator, null);
        } else {
            touchHeader(companyId, current.getId(), StockCount.STATUS_COUNTING, now);
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    StockCount.STATUS_COUNTING, StockCount.STATUS_COUNTING, SupplyActions.ENTRY, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 复盘：COUNTING 可复盘；复盘人不能与初盘人为同一人；差异原因必填（有差异时）。 */
    @Transactional(rollbackFor = Exception.class)
    public void recount(Long companyId, StockCount current, List<StockCountRecountItem> items,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, StockCountLine> lineMap = loadLineMap(current.getId());
        Set<Long> seen = new HashSet<>();
        for (StockCountRecountItem item : items) {
            if (item == null || item.getLineId() == null) {
                throw new ServiceException("复盘明细缺少行ID");
            }
            if (!seen.add(item.getLineId())) {
                throw new ServiceException("复盘明细存在重复行，请合并后重试");
            }
            StockCountLine line = lineMap.get(item.getLineId());
            if (line == null) {
                throw new ServiceException("盘点明细不存在或不属于本单");
            }
            if (!StockCountLine.LINE_COUNTED.equals(line.getLineStatus())
                    && !StockCountLine.LINE_RECOUNTED.equals(line.getLineStatus())) {
                throw new ServiceException("第 " + line.getLineNo() + " 行尚未初盘或已过账，不能复盘");
            }
            if (Objects.equals(line.getCounterId(), operator.getOperatorId())) {
                throw new ServiceException("第 " + line.getLineNo() + " 行复盘人不能与初盘人为同一人");
            }
            BigDecimal recountQty = item.getRecountQty();
            if (recountQty == null || recountQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行复盘数量不能为空且不能为负数");
            }
            BigDecimal bookQty = line.getBookQty() == null ? BigDecimal.ZERO : line.getBookQty();
            BigDecimal difference = recountQty.subtract(bookQty);
            String reason = trimToNull(item.getDifferenceReason(), 300);
            if (difference.compareTo(BigDecimal.ZERO) != 0 && reason == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行复盘存在差异，必须填写差异原因");
            }
            StockCountLine linePatch = new StockCountLine();
            linePatch.setRecountQty(recountQty);
            linePatch.setDifferenceQty(difference);
            linePatch.setDifferenceReason(reason);
            linePatch.setRecounterId(operator.getOperatorId());
            linePatch.setRecountedAt(now);
            linePatch.setLineStatus(StockCountLine.LINE_RECOUNTED);
            linePatch.setUpdatedAt(now);
            int lineRows = lineMapper.update(linePatch, Wrappers.<StockCountLine>lambdaUpdate()
                    .eq(StockCountLine::getId, line.getId())
                    .eq(StockCountLine::getCountId, current.getId())
                    .in(StockCountLine::getLineStatus, StockCountLine.LINE_COUNTED, StockCountLine.LINE_RECOUNTED));
            OptimisticLockUtils.checkUpdated(lineRows, LABEL_LINE);
        }
        touchHeader(companyId, current.getId(), StockCount.STATUS_COUNTING, now);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockCount.STATUS_COUNTING, StockCount.STATUS_COUNTING, SupplyActions.RECOUNT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 提交：全部行已初盘；存在差异的行必须已复盘且填写差异原因。 */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long companyId, StockCount current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        List<StockCountLine> lines = listLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("盘点明细为空，不能提交");
        }
        for (StockCountLine line : lines) {
            if (StockCountLine.LINE_PENDING.equals(line.getLineStatus())) {
                throw new ServiceException("第 " + line.getLineNo() + " 行尚未录入实盘数量，不能提交");
            }
            BigDecimal bookQty = line.getBookQty() == null ? BigDecimal.ZERO : line.getBookQty();
            BigDecimal effective = line.getRecountQty() != null ? line.getRecountQty() : line.getCountedQty();
            if (effective == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行缺少实盘数量，不能提交");
            }
            if (effective.compareTo(bookQty) != 0) {
                if (line.getRecountQty() == null) {
                    throw new ServiceException("第 " + line.getLineNo() + " 行存在盘点差异，须复盘后方可提交");
                }
                if (trimToNull(line.getDifferenceReason(), 300) == null) {
                    throw new ServiceException("第 " + line.getLineNo() + " 行盘点差异缺少差异原因");
                }
            }
        }
        LocalDateTime now = LocalDateTime.now();
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_SUBMITTED);
        patch.setCountNo(current.getCountNo());
        patch.setSubmittedBy(operator.getOperatorId());
        patch.setSubmittedAt(now);
        patch.setUpdatedAt(now);
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, current.getId())
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, StockCount.STATUS_COUNTING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockCount.STATUS_COUNTING, StockCount.STATUS_SUBMITTED, SupplyActions.SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 过账：APPROVED → POSTED，盘盈补余额+IN 流水，盘亏扣余额+OUT 流水。 */
    @Transactional(rollbackFor = Exception.class)
    public void post(Long companyId, StockCount current, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<StockCountLine> lines = listLines(current.getId());
        if (lines.isEmpty()) {
            throw new ServiceException("盘点明细为空，不能过账");
        }
        for (StockCountLine line : lines) {
            BigDecimal bookQty = line.getBookQty() == null ? BigDecimal.ZERO : line.getBookQty();
            BigDecimal effective = line.getRecountQty() != null ? line.getRecountQty() : line.getCountedQty();
            if (effective == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行缺少实盘数量，不能过账");
            }
            BigDecimal difference = effective.subtract(bookQty);
            if (difference.compareTo(BigDecimal.ZERO) > 0) {
                applyGain(companyId, current, line, difference, operator, now);
            } else if (difference.compareTo(BigDecimal.ZERO) < 0) {
                applyLoss(companyId, current, line, difference.abs(), operator, now);
            }
            StockCountLine linePatch = new StockCountLine();
            linePatch.setId(line.getId());
            linePatch.setLineStatus(StockCountLine.LINE_POSTED);
            linePatch.setUpdatedAt(now);
            lineMapper.updateById(linePatch);
        }
        StockCount patch = new StockCount();
        patch.setStatus(StockCount.STATUS_POSTED);
        patch.setCountNo(current.getCountNo());
        patch.setPostedAt(now);
        patch.setUpdatedAt(now);
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, current.getId())
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, StockCount.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockCount.STATUS_APPROVED, StockCount.STATUS_POSTED, SupplyActions.POST, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, StockCount current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = countMapper.delete(Wrappers.<StockCount>lambdaQuery()
                .eq(StockCount::getId, current.getId())
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, StockCount.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockCountLine>lambdaQuery()
                .eq(StockCountLine::getCountId, current.getId()));
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockCount.STATUS_DRAFT, "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    StockCount selectInCompany(Long companyId, Long id) {
        return countMapper.selectOne(Wrappers.<StockCount>lambdaQuery()
                .eq(StockCount::getId, id)
                .eq(StockCount::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    // ------------------------------------------------------------ 内部

    private void applyGain(Long companyId, StockCount current, StockCountLine line, BigDecimal qty,
                           OperatorContext operator, LocalDateTime now) {
        StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                line.getLocationId(), line.getLotNo());
        BigDecimal before = balance == null ? BigDecimal.ZERO : balance.getOnHandQty();
        BigDecimal unitCost = balance == null || balance.getAverageUnitCost() == null
                ? BigDecimal.ZERO : balance.getAverageUnitCost();
        if (balance == null) {
            try {
                balanceMapper.insert(newBalance(companyId, line, qty, now));
            } catch (DuplicateKeyException ex) {
                if (balanceMapper.increaseOnHandAndAvailable(companyId, line.getItemId(), line.getLocationId(),
                        line.getLotNo(), qty, now) == 0) {
                    throw new ServiceException("盘盈库存余额并发更新冲突，请刷新后重试");
                }
            }
        } else if (balanceMapper.increaseOnHandAndAvailable(companyId, line.getItemId(), line.getLocationId(),
                line.getLotNo(), qty, now) == 0) {
            throw new ServiceException("盘盈库存余额并发更新冲突，请刷新后重试");
        }
        insertTxn(companyId, current, line, StockTransaction.TYPE_COUNT_GAIN,
                StockTransaction.DIRECTION_IN, qty, unitCost, before, before.add(qty), operator, now);
    }

    private void applyLoss(Long companyId, StockCount current, StockCountLine line, BigDecimal qty,
                           OperatorContext operator, LocalDateTime now) {
        StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                line.getLocationId(), line.getLotNo());
        if (balance == null) {
            throw new ServiceException("第 " + line.getLineNo() + " 行无库存余额记录，不能盘亏过账");
        }
        int rows = balanceMapper.decreaseOnHandAndAvailable(companyId, line.getItemId(), line.getLocationId(),
                line.getLotNo(), qty, now);
        if (rows == 0) {
            StockBalance latest = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    line.getLocationId(), line.getLotNo());
            String available = latest == null ? "0" : latest.getAvailableQty().toPlainString();
            throw new ServiceException("第 " + line.getLineNo() + " 行盘亏数量超过当前可用库存（当前可用 " + available
                    + "，本次盘亏 " + qty.toPlainString() + "），不能过账");
        }
        BigDecimal unitCost = balance.getAverageUnitCost() == null ? BigDecimal.ZERO : balance.getAverageUnitCost();
        insertTxn(companyId, current, line, StockTransaction.TYPE_COUNT_LOSS,
                StockTransaction.DIRECTION_OUT, qty, unitCost, balance.getOnHandQty(),
                balance.getOnHandQty().subtract(qty), operator, now);
    }

    private void insertTxn(Long companyId, StockCount current, StockCountLine line, String type,
                           String direction, BigDecimal qty, BigDecimal unitCost, BigDecimal before,
                           BigDecimal after, OperatorContext operator, LocalDateTime now) {
        StockTransaction txn = new StockTransaction();
        txn.setCompanyId(companyId);
        txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
        txn.setTransactionType(type);
        txn.setBusinessType(BIZ);
        txn.setBusinessId(current.getId());
        txn.setBusinessLineId(line.getId());
        txn.setItemId(line.getItemId());
        txn.setLocationId(line.getLocationId());
        txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
        txn.setDirection(direction);
        txn.setQuantity(qty);
        txn.setUnitCode(line.getUnitCode());
        txn.setUnitCost(unitCost);
        txn.setAmount(unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP));
        txn.setBalanceBefore(before);
        txn.setBalanceAfter(after);
        txn.setIdempotencyKey("COUNT:" + current.getId() + ":" + line.getId());
        txn.setTransactionAt(now);
        txn.setOperatorId(operator.getOperatorId());
        txn.setCreatedAt(now);
        transactionMapper.insert(txn);
    }

    private StockBalance newBalance(Long companyId, StockCountLine line, BigDecimal qty, LocalDateTime now) {
        StockBalance balance = new StockBalance();
        balance.setCompanyId(companyId);
        balance.setItemId(line.getItemId());
        balance.setLocationId(line.getLocationId());
        balance.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
        balance.setUnitCode(line.getUnitCode());
        balance.setOnHandQty(qty);
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(BigDecimal.ZERO);
        balance.setAvailableQty(qty);
        balance.setAverageUnitCost(BigDecimal.ZERO);
        balance.setInventoryAmount(BigDecimal.ZERO);
        balance.setVersionNo(0L);
        balance.setLastTransactionAt(now);
        balance.setUpdatedAt(now);
        return balance;
    }

    private void touchHeader(Long companyId, Long id, String expectedStatus, LocalDateTime now) {
        StockCount patch = new StockCount();
        patch.setUpdatedAt(now);
        int rows = countMapper.update(patch, Wrappers.<StockCount>lambdaUpdate()
                .eq(StockCount::getId, id)
                .eq(StockCount::getCompanyId, companyId)
                .eq(StockCount::getStatus, expectedStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
    }

    private Map<Long, StockCountLine> loadLineMap(Long countId) {
        Map<Long, StockCountLine> map = new HashMap<>();
        for (StockCountLine line : listLines(countId)) {
            map.put(line.getId(), line);
        }
        return map;
    }

    private List<StockCountLine> listLines(Long countId) {
        return lineMapper.selectList(Wrappers.<StockCountLine>lambdaQuery()
                .eq(StockCountLine::getCountId, countId)
                .orderByAsc(StockCountLine::getLineNo));
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }
}
