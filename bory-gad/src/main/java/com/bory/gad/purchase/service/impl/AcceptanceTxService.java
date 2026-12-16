package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.Acceptance;
import com.bory.gad.purchase.domain.AcceptanceLine;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.mapper.AcceptanceLineMapper;
import com.bory.gad.purchase.mapper.AcceptanceMapper;
import com.bory.gad.purchase.mapper.ArrivalItemMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 验收写事务（GAD-02.1.6 §6，矩阵 02.5.3.2.4）。
 *
 * <p>复核通过是验收链上唯一有副作用的动作，同事务内顺序固定：
 * 主表 CAS → 到货明细累计量（带未验量上限谓词）→ 到货状态刷新 → 请购已验收量回写
 * → 行状态 → 状态日志 + 审核留痕 → 幂等记录。任一步失败整体回滚，幂等键可复用。
 *
 * <p>状态维度归属（02.5.3.1）：{@code gad_receipt.status} 走 {@link StatusLog#DIM_REVIEW}，
 * {@code inbound_status} 走 {@link StatusLog#DIM_STOCK_PROCESS}，两者互不推导。
 */
@Service
public class AcceptanceTxService {

    static final String BIZ = Acceptance.BIZ;

    private static final String LABEL = "验收单";

    private final AcceptanceMapper acceptanceMapper;

    private final AcceptanceLineMapper acceptanceLineMapper;

    private final ArrivalMapper arrivalMapper;

    private final ArrivalItemMapper arrivalItemMapper;

    private final ArrivalTxService arrivalTxService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public AcceptanceTxService(AcceptanceMapper acceptanceMapper, AcceptanceLineMapper acceptanceLineMapper,
                              ArrivalMapper arrivalMapper, ArrivalItemMapper arrivalItemMapper,
                              ArrivalTxService arrivalTxService, AuditTrail auditTrail,
                              IdempotencyGuard idempotencyGuard) {
        this.acceptanceMapper = acceptanceMapper;
        this.acceptanceLineMapper = acceptanceLineMapper;
        this.arrivalMapper = arrivalMapper;
        this.arrivalItemMapper = arrivalItemMapper;
        this.arrivalTxService = arrivalTxService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Acceptance acceptance, List<AcceptanceLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        acceptance.setStatus(Acceptance.STATUS_DRAFT);
        acceptance.setInboundStatus(Acceptance.INBOUND_NOT);
        acceptance.setClosedFlag("0");
        acceptance.setDelFlag("0");
        acceptance.setVersionNo(0);
        acceptance.setCreatedBy(operator.getOperatorId());
        acceptance.setCreatedAt(now);
        acceptance.setUpdatedBy(operator.getOperatorId());
        acceptance.setUpdatedAt(now);
        acceptanceMapper.insert(acceptance);
        insertLines(acceptance, lines, now);
        auditTrail.logStatus(acceptance.getCompanyId(), BIZ, acceptance.getId(), StatusLog.DIM_REVIEW,
                null, Acceptance.STATUS_DRAFT, "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, acceptance.getId(),
                acceptance.getCompanyId(), operator.getOperatorId());
        return acceptance.getId();
    }

    /** 草稿编辑：单头与量能一并 CAS 重写，明细整组替换（历史可覆盖的前提是无验收结论）。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Acceptance patch, List<AcceptanceLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = acceptanceMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        acceptanceLineMapper.deleteDraftLines(patch.getCompanyId(), patch.getId());
        insertLines(patch, lines, LocalDateTime.now());
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_REVIEW,
                Acceptance.STATUS_DRAFT, Acceptance.STATUS_DRAFT, "EDIT", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Acceptance current, Long inspectorId, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = acceptanceMapper.submit(current.getCompanyId(), current.getId(),
                operator.getOperatorId(), inspectorId);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_REVIEW,
                Acceptance.STATUS_DRAFT, Acceptance.STATUS_SUBMITTED, "SUBMIT", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 复核通过（矩阵 ACC-T04）：判定结论、到货累计量、请购已验收量同事务落库。
     *
     * <p>回写口径：{@code gad_arrival_item.accepted_qty / unaccepted_qty} 累加不覆盖；
     * 请购明细 {@code received_qty} 只累加实收量（超收部分记入 {@code excess_qty}，
     * 不回写已采购链，02.1.6 §11.3 A2）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Acceptance current, List<AcceptanceLine> lines, String reviewResult, String comment,
                        BigDecimal totalQty, BigDecimal acceptedQty, BigDecimal rejectedQty,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = acceptanceMapper.approve(current.getCompanyId(), current.getId(), reviewResult, comment,
                acceptedQty, rejectedQty, totalQty, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (AcceptanceLine line : lines) {
            BigDecimal qualified = nvl(line.getQualifiedQty());
            BigDecimal unqualified = nvl(line.getUnqualifiedQty());
            BigDecimal received = nvl(line.getReceivedQty());
            if (line.getArrivalItemId() != null) {
                int moved = arrivalItemMapper.accumulateAccepted(current.getCompanyId(), line.getArrivalItemId(),
                        qualified, unqualified);
                if (moved <= 0) {
                    throw new ServiceException("第 " + line.getLineNo() + " 行超出到货未验数量，请核对后重新提交");
                }
            }
            if (line.getRequestLineId() != null && received.signum() > 0) {
                acceptanceLineMapper.addRequestReceivedQty(current.getCompanyId(), line.getRequestLineId(), received);
            }
            acceptanceLineMapper.updateLineStatus(current.getCompanyId(), current.getId(), line.getId(),
                    lineStatusOf(qualified, unqualified), dispositionOf(line, qualified));
        }
        if (current.getArrivalId() != null) {
            arrivalTxService.refreshStatus(current.getCompanyId(), current.getArrivalId(),
                    "验收单 " + current.getReceiptNo() + " 复核通过回写", operator);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_REVIEW,
                current.getStatus(), Acceptance.STATUS_ACCEPTED, "ACCEPT", operator, comment);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getReceiptNo(),
                "ACCEPTED", current.getStatus(), Acceptance.STATUS_ACCEPTED, operator, comment, reviewResult);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 复核驳回（矩阵 ACC-T05）：验收单终态，到货仅在「完全未验」的原始登记上标记 REJECTED，
     * 已部分验收的到货不整体否定（否则丢失既有合格事实）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reject(Acceptance current, List<AcceptanceLine> lines, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = acceptanceMapper.reject(current.getCompanyId(), current.getId(), reason, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (AcceptanceLine line : lines) {
            acceptanceLineMapper.updateLineStatus(current.getCompanyId(), current.getId(), line.getId(),
                    AcceptanceLine.LINE_REJECTED, AcceptanceLine.DISPOSITION_REJECTED);
        }
        if (current.getArrivalId() != null) {
            arrivalMapper.casStatus(current.getCompanyId(), current.getArrivalId(),
                    Arrival.STATUS_REGISTERED, Arrival.STATUS_REJECTED, operator.getOperatorId());
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_REVIEW,
                current.getStatus(), Acceptance.STATUS_REJECTED, "REJECT", operator, reason);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getReceiptNo(),
                "REJECTED", current.getStatus(), Acceptance.STATUS_REJECTED, operator, reason, "REJECT");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Acceptance current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = acceptanceMapper.cancel(current.getCompanyId(), current.getId(), operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_REVIEW,
                current.getStatus(), Acceptance.STATUS_CANCELLED, "CANCEL", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /** 入库维度重算（入库确认后由入库事务调用；同事务保证与明细量一致）。 */
    void recalcInboundDimension(Long companyId, Long receiptId, OperatorContext operator) {
        acceptanceMapper.refreshInboundStatus(companyId, receiptId);
        Acceptance latest = selectInCompany(companyId, receiptId);
        if (latest != null) {
            auditTrail.logStatus(companyId, BIZ, receiptId, StatusLog.DIM_STOCK_PROCESS,
                    null, latest.getInboundStatus(), "INBOUND_SYNC", operator, null);
        }
    }

    Acceptance selectInCompany(Long companyId, Long id) {
        return acceptanceMapper.selectOne(Wrappers.<Acceptance>lambdaQuery()
                .eq(Acceptance::getId, id)
                .eq(Acceptance::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    List<AcceptanceLine> linesOf(Long receiptId) {
        return acceptanceLineMapper.selectByReceipt(receiptId);
    }

    private void insertLines(Acceptance acceptance, List<AcceptanceLine> lines, LocalDateTime now) {
        for (AcceptanceLine line : lines) {
            line.setReceiptId(acceptance.getId());
            line.setCreatedAt(now);
            acceptanceLineMapper.insert(line);
        }
    }

    /** 行判定：全合格 ACCEPTED，全无合格 REJECTED，其余 PARTIAL（02.5.3.2.4 §3.2）。 */
    private static String lineStatusOf(BigDecimal qualified, BigDecimal unqualified) {
        if (qualified.signum() <= 0) {
            return AcceptanceLine.LINE_REJECTED;
        }
        return unqualified.signum() > 0 ? AcceptanceLine.LINE_PARTIAL : AcceptanceLine.LINE_ACCEPTED;
    }

    /** 处置口径：合格量入默认入库；全部不合格转 REJECTED；直交不改变入库口径但记录目标地点。 */
    private static String dispositionOf(AcceptanceLine line, BigDecimal qualified) {
        if (qualified.signum() <= 0) {
            return AcceptanceLine.DISPOSITION_REJECTED;
        }
        return AcceptanceLine.DISPOSITION_DIRECT.equals(line.getDisposition())
                ? AcceptanceLine.DISPOSITION_DIRECT : AcceptanceLine.DISPOSITION_WAREHOUSE;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
