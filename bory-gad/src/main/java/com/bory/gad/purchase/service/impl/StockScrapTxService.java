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
import com.bory.gad.purchase.domain.StockScrap;
import com.bory.gad.purchase.domain.StockScrapLine;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockScrapLineMapper;
import com.bory.gad.purchase.mapper.StockScrapMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报废单写事务。
 *
 * <p>审批通过时将报废数量从可用划入冻结（SCRAP_HOLD 语义，on_hand 不变）；
 * 处置（POSTED）时 on_hand 与 frozen 同减并落 SCRAP 流水；已审批未处置取消需释放冻结占用。
 */
@Service
public class StockScrapTxService {

    static final String BIZ = "GAD_STOCK_SCRAP";

    static final String NUMBER_BIZ = BIZ;

    static final String NUMBER_TXN = "GAD_STOCK_TRANSACTION";

    private static final String LABEL = "行政库存报废单";

    private final StockScrapMapper scrapMapper;

    private final StockScrapLineMapper lineMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockScrapTxService(StockScrapMapper scrapMapper, StockScrapLineMapper lineMapper,
                               StockBalanceMapper balanceMapper, StockTransactionMapper transactionMapper,
                               AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                               BusinessNumberGenerator numberGenerator) {
        this.scrapMapper = scrapMapper;
        this.lineMapper = lineMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockScrap scrap, List<StockScrapLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        scrap.setCreatedAt(now);
        scrap.setCreatedBy(operator.getOperatorId());
        scrapMapper.insert(scrap);
        for (StockScrapLine line : lines) {
            line.setScrapId(scrap.getId());
            line.setCreatedAt(now);
            lineMapper.insert(line);
        }
        auditTrail.logStatus(scrap.getCompanyId(), BIZ, scrap.getId(), StatusLog.DIM_BUSINESS,
                null, scrap.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, scrap.getId(),
                scrap.getCompanyId(), operator.getOperatorId());
        return scrap.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, StockScrap patch, List<StockScrapLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = scrapMapper.update(patch, Wrappers.<StockScrap>lambdaUpdate()
                .eq(StockScrap::getId, patch.getId())
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, StockScrap.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockScrapLine>lambdaQuery()
                .eq(StockScrapLine::getScrapId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (StockScrapLine line : lines) {
            line.setId(null);
            line.setScrapId(patch.getId());
            line.setCreatedAt(now);
            lineMapper.insert(line);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockScrap patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = scrapMapper.update(patch, Wrappers.<StockScrap>lambdaUpdate()
                .eq(StockScrap::getId, id)
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, patch.getScrapNo(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 审批通过：SUBMITTED → APPROVED，逐行冻结占用（可用→冻结），记录成本与报废金额。 */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long companyId, StockScrap current, List<StockScrapLine> lines, StockScrap patch,
                        String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        for (StockScrapLine line : lines) {
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    line.getLocationId(), line.getLotNo());
            if (balance == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行无库存余额记录，不能报废");
            }
            int rows = balanceMapper.holdForFreeze(companyId, line.getItemId(), line.getLocationId(),
                    line.getLotNo(), line.getScrapQty());
            if (rows == 0) {
                StockBalance latest = balanceMapper.selectByDimension(companyId, line.getItemId(),
                        line.getLocationId(), line.getLotNo());
                String available = latest == null ? "0" : latest.getAvailableQty().toPlainString();
                throw new ServiceException("第 " + line.getLineNo() + " 行可用量不足，无法冻结报废占用：当前可用 "
                        + available + "，本次报废 " + line.getScrapQty().toPlainString());
            }
            BigDecimal unitCost = balance.getAverageUnitCost() == null ? BigDecimal.ZERO : balance.getAverageUnitCost();
            StockScrapLine linePatch = new StockScrapLine();
            linePatch.setId(line.getId());
            linePatch.setUnitCost(unitCost);
            linePatch.setScrapAmount(unitCost.multiply(line.getScrapQty()).setScale(2, RoundingMode.HALF_UP));
            lineMapper.updateById(linePatch);
        }
        int rows = scrapMapper.update(patch, Wrappers.<StockScrap>lambdaUpdate()
                .eq(StockScrap::getId, current.getId())
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, StockScrap.STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockScrap.STATUS_SUBMITTED, StockScrap.STATUS_APPROVED, SupplyActions.CONFIRM, operator, reason);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_REVIEW,
                current.getReviewResult(), StockScrap.REVIEW_APPROVED, SupplyActions.CONFIRM, operator, reason);
        auditTrail.logReview(companyId, BIZ, current.getId(), patch.getScrapNo(), SupplyActions.CONFIRM,
                StockScrap.STATUS_SUBMITTED, StockScrap.STATUS_APPROVED, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 处置过账：APPROVED → POSTED，逐行扣减现存与冻结并落 SCRAP 流水。 */
    @Transactional(rollbackFor = Exception.class)
    public void dispose(Long companyId, StockScrap current, List<StockScrapLine> lines,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        for (StockScrapLine line : lines) {
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    line.getLocationId(), line.getLotNo());
            if (balance == null) {
                throw new ServiceException("第 " + line.getLineNo() + " 行无库存余额记录，不能处置");
            }
            int rows = balanceMapper.deductForScrap(companyId, line.getItemId(), line.getLocationId(),
                    line.getLotNo(), line.getScrapQty(), now);
            if (rows == 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行报废冻结数量不足或库存已变化，请刷新后重试");
            }
            BigDecimal unitCost = line.getUnitCost() != null ? line.getUnitCost()
                    : (balance.getAverageUnitCost() == null ? BigDecimal.ZERO : balance.getAverageUnitCost());
            BigDecimal amount = line.getScrapAmount() != null ? line.getScrapAmount()
                    : unitCost.multiply(line.getScrapQty()).setScale(2, RoundingMode.HALF_UP);
            StockTransaction txn = new StockTransaction();
            txn.setCompanyId(companyId);
            txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
            txn.setTransactionType(StockTransaction.TYPE_SCRAP);
            txn.setBusinessType(BIZ);
            txn.setBusinessId(current.getId());
            txn.setBusinessLineId(line.getId());
            txn.setItemId(line.getItemId());
            txn.setLocationId(line.getLocationId());
            txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
            txn.setDirection(StockTransaction.DIRECTION_OUT);
            txn.setQuantity(line.getScrapQty());
            txn.setUnitCode(line.getUnitCode());
            txn.setUnitCost(unitCost);
            txn.setAmount(amount);
            txn.setBalanceBefore(balance.getOnHandQty());
            txn.setBalanceAfter(balance.getOnHandQty().subtract(line.getScrapQty()));
            txn.setIdempotencyKey("SCRAP:" + current.getId() + ":" + line.getId());
            txn.setTransactionAt(now);
            txn.setOperatorId(operator.getOperatorId());
            txn.setCreatedAt(now);
            transactionMapper.insert(txn);
        }
        StockScrap patch = new StockScrap();
        patch.setStatus(StockScrap.STATUS_POSTED);
        patch.setScrapNo(current.getScrapNo());
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(now);
        int rows = scrapMapper.update(patch, Wrappers.<StockScrap>lambdaUpdate()
                .eq(StockScrap::getId, current.getId())
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, StockScrap.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockScrap.STATUS_APPROVED, StockScrap.STATUS_POSTED, SupplyActions.DISPOSE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 取消：APPROVED 需逐行释放审批时占用的冻结；其余可取消状态无库存影响。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, StockScrap current, List<StockScrapLine> lines, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        if (StockScrap.STATUS_APPROVED.equals(current.getStatus())) {
            for (StockScrapLine line : lines) {
                int rows = balanceMapper.releaseFreeze(companyId, line.getItemId(), line.getLocationId(),
                        line.getLotNo(), line.getScrapQty());
                if (rows == 0) {
                    throw new ServiceException("第 " + line.getLineNo() + " 行报废冻结数量异常或已被处理，无法取消");
                }
            }
        }
        StockScrap patch = new StockScrap();
        patch.setStatus(StockScrap.STATUS_CANCELLED);
        patch.setScrapNo(current.getScrapNo());
        int rows = scrapMapper.update(patch, Wrappers.<StockScrap>lambdaUpdate()
                .eq(StockScrap::getId, current.getId())
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), StockScrap.STATUS_CANCELLED, SupplyActions.CANCEL, operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, StockScrap current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = scrapMapper.delete(Wrappers.<StockScrap>lambdaQuery()
                .eq(StockScrap::getId, current.getId())
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StockScrap::getStatus, StockScrap.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockScrapLine>lambdaQuery()
                .eq(StockScrapLine::getScrapId, current.getId()));
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockScrap.STATUS_DRAFT, "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    StockScrap selectInCompany(Long companyId, Long id) {
        return scrapMapper.selectOne(Wrappers.<StockScrap>lambdaQuery()
                .eq(StockScrap::getId, id)
                .eq(StockScrap::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
