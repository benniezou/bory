package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockIssue;
import com.bory.gad.purchase.domain.StockIssueLine;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockIssueLineMapper;
import com.bory.gad.purchase.mapper.StockIssueMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 领用单写事务（与编排服务分开，避免 Spring 自调用绕过事务代理）。
 *
 * <p>过账链固定：主表状态 CAS → 余额条件扣减（SQL 层防负可用）→ 每行一条流水 →
 * 行状态回写 → 状态日志/审核留痕 → 幂等记录，全部同事务，失败一起回滚。
 *
 * <p>gad_stock_issue 无 version_no 列，并发保护用「状态前置条件 CAS」
 * （update ... where status = from），0 行翻译成刷新重试错误。
 */
@Service
public class StockIssueTxService {

    /** 状态日志/幂等/流水 business_type 口径 */
    static final String BIZ = "GAD_STOCK_ISSUE";

    /** 领用单号池 GAD-SO（规则见 20261216_gad02_number_rules_gap.sql） */
    static final String NUMBER_BIZ = BIZ;

    /** 库存流水号池 GAD-TX，与单据号分离（规则见 20261216_gad02_number_rule_stock_txn.sql） */
    static final String NUMBER_TXN = "GAD_STOCK_TRANSACTION";

    /** 发放动作码（SupplyActions 无对应项，冻结为字面量） */
    static final String ACTION_ISSUE = "ISSUE";

    private static final String LABEL = "行政领用单";

    private final StockIssueMapper issueMapper;

    private final StockIssueLineMapper lineMapper;

    private final StockBalanceMapper balanceMapper;

    private final StockTransactionMapper transactionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public StockIssueTxService(StockIssueMapper issueMapper, StockIssueLineMapper lineMapper,
                               StockBalanceMapper balanceMapper, StockTransactionMapper transactionMapper,
                               AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                               BusinessNumberGenerator numberGenerator) {
        this.issueMapper = issueMapper;
        this.lineMapper = lineMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StockIssue issue, List<StockIssueLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        issue.setCreatedAt(now);
        issue.setCreatedBy(operator.getOperatorId());
        issue.setUpdatedAt(now);
        issue.setUpdatedBy(operator.getOperatorId());
        issueMapper.insert(issue);
        for (StockIssueLine line : lines) {
            line.setIssueId(issue.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        auditTrail.logStatus(issue.getCompanyId(), BIZ, issue.getId(), StatusLog.DIM_BUSINESS,
                null, issue.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, issue.getId(),
                issue.getCompanyId(), operator.getOperatorId());
        return issue.getId();
    }

    /** 草稿/驳回修改：整单重建明细；已驳回修改视为回到草稿（留痕 REJECTED → DRAFT）。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, StockIssue patch, String fromStatus, List<StockIssueLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = issueMapper.update(patch, Wrappers.<StockIssue>lambdaUpdate()
                .eq(StockIssue::getId, patch.getId())
                .eq(StockIssue::getCompanyId, companyId)
                .eq(StockIssue::getStatus, fromStatus)
                // 修改重走审核：审核段显式清空（实体 null 字段会被 MP 跳过）
                .set(StockIssue::getReviewResult, null)
                .set(StockIssue::getReviewComment, null)
                .set(StockIssue::getReviewerId, null)
                .set(StockIssue::getReviewedAt, null));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockIssueLine>lambdaQuery().eq(StockIssueLine::getIssueId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (StockIssueLine line : lines) {
            line.setId(null);
            line.setIssueId(patch.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        if (!fromStatus.equals(patch.getStatus())) {
            auditTrail.logStatus(companyId, BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                    fromStatus, patch.getStatus(), "EDIT", operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                companyId, operator.getOperatorId());
    }

    /**
     * 状态流转 CAS。
     *
     * @param reviewTo 非空表示审核维度动作：同步写 DIM_REVIEW 日志 + 审核留痕
     */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, StockIssue patch, String actionCode,
                           String reviewFrom, String reviewTo, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = issueMapper.update(patch, Wrappers.<StockIssue>lambdaUpdate()
                .eq(StockIssue::getId, id)
                .eq(StockIssue::getCompanyId, companyId)
                .eq(StockIssue::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, actionCode, operator, reason);
            auditTrail.logReview(companyId, BIZ, id, patch.getIssueNo(), actionCode,
                    fromStatus, patch.getStatus(), operator, reason, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 发放过账：APPROVED → ISSUED。
     *
     * <p>每行按审批量（缺省请领量）扣减余额并落一条 OUT 流水；
     * 扣减走条件 SQL（available/on_hand 任一不足即 0 行），0 行重查翻译为可读「可用量不足」。
     */
    @Transactional(rollbackFor = Exception.class)
    public void issuePosting(Long companyId, StockIssue current, List<StockIssueLine> lines,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        for (StockIssueLine line : lines) {
            BigDecimal qty = line.getApprovedQty() != null ? line.getApprovedQty() : line.getRequestedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行审批数量无效，不能发放");
            }
            StockBalance balance = balanceMapper.selectByDimension(companyId, line.getItemId(),
                    line.getLocationId(), line.getLotNo());
            if (balance == null) {
                throw new ServiceException("物品 " + line.getItemCodeSnapshot() + " 在该仓位/批次无库存记录，不能发放");
            }
            int rows = balanceMapper.deductForIssue(companyId, line.getItemId(), line.getLocationId(),
                    line.getLotNo(), qty, now);
            if (rows == 0) {
                StockBalance latest = balanceMapper.selectByDimension(companyId, line.getItemId(),
                        line.getLocationId(), line.getLotNo());
                String available = latest == null ? "0" : latest.getAvailableQty().toPlainString();
                throw new ServiceException("物品 " + line.getItemCodeSnapshot() + " " + line.getItemNameSnapshot()
                        + " 可用量不足：当前可用 " + available + "，本次需 " + qty.toPlainString() + "，请刷新后重试");
            }
            BigDecimal unitCost = balance.getAverageUnitCost() == null ? BigDecimal.ZERO : balance.getAverageUnitCost();
            BigDecimal amount = unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP);

            StockTransaction txn = new StockTransaction();
            txn.setCompanyId(companyId);
            txn.setTransactionNo(numberGenerator.next(NUMBER_TXN, null));
            txn.setTransactionType(StockTransaction.TYPE_ISSUE);
            txn.setBusinessType(BIZ);
            txn.setBusinessId(current.getId());
            txn.setBusinessLineId(line.getId());
            txn.setItemId(line.getItemId());
            txn.setLocationId(line.getLocationId());
            txn.setLotNo(line.getLotNo() == null ? "" : line.getLotNo());
            txn.setDirection(StockTransaction.DIRECTION_OUT);
            txn.setQuantity(qty);
            txn.setUnitCode(line.getUnitCode());
            txn.setUnitCost(unitCost);
            txn.setAmount(amount);
            txn.setBalanceBefore(balance.getOnHandQty());
            txn.setBalanceAfter(balance.getOnHandQty().subtract(qty));
            txn.setIdempotencyKey("ISSUE:" + current.getId() + ":" + line.getId());
            txn.setTransactionAt(now);
            txn.setOperatorId(operator.getOperatorId());
            txn.setCreatedAt(now);
            transactionMapper.insert(txn);

            StockIssueLine linePatch = new StockIssueLine();
            linePatch.setId(line.getId());
            linePatch.setIssuedQty(qty);
            linePatch.setUnitCost(unitCost);
            linePatch.setLineStatus(StockIssueLine.LINE_ISSUED);
            linePatch.setUpdatedAt(now);
            lineMapper.updateById(linePatch);
        }
        StockIssue patch = new StockIssue();
        patch.setStatus(StockIssue.STATUS_ISSUED);
        patch.setIssuedBy(operator.getOperatorId());
        patch.setIssuedAt(now);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = issueMapper.update(patch, Wrappers.<StockIssue>lambdaUpdate()
                .eq(StockIssue::getId, current.getId())
                .eq(StockIssue::getCompanyId, companyId)
                .eq(StockIssue::getStatus, StockIssue.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockIssue.STATUS_APPROVED, StockIssue.STATUS_ISSUED, ACTION_ISSUE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 仅草稿可删：物理删除主子表（表无 del_flag），并留 DELETED 日志。 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, StockIssue current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = issueMapper.delete(Wrappers.<StockIssue>lambdaQuery()
                .eq(StockIssue::getId, current.getId())
                .eq(StockIssue::getCompanyId, companyId)
                .eq(StockIssue::getStatus, StockIssue.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<StockIssueLine>lambdaQuery().eq(StockIssueLine::getIssueId, current.getId()));
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                StockIssue.STATUS_DRAFT, "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    /** 归属校验：company_id 谓词与被查对象同语句。 */
    StockIssue selectInCompany(Long companyId, Long id) {
        return issueMapper.selectOne(Wrappers.<StockIssue>lambdaQuery()
                .eq(StockIssue::getId, id)
                .eq(StockIssue::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
