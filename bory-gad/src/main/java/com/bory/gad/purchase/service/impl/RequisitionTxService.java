package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.PurchaseRequestChange;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.mapper.PurchaseRequestChangeMapper;
import com.bory.gad.purchase.mapper.RequisitionLineMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 请购单的写事务（与编排服务分开，避免 Spring 自调用绕过事务代理）。
 *
 * <p>每个方法内部顺序固定：主表 CAS → 明细整删整建/受控合并 → 双维状态日志 → 审核留痕 → 幂等记录，
 * 同事务提交，失败一起回滚（GAD-02.5.2.1：两轨状态同事务同步、分列记录）。
 *
 * <p>状态字面量与 DB enum 列一致（02.5.3.2.1 冻结口径以列定义为准）；
 * 编辑类动作不写状态历史（REQ-T01），变更留痕统一走 logReview。
 */
@Service
public class RequisitionTxService {

    static final String BIZ = "GAD_PURCHASE_REQUEST";

    static final String ST_DRAFT = "DRAFT";

    static final String ST_SUBMITTED = "SUBMITTED";

    static final String ST_APPROVED = "APPROVED";

    static final String ST_REJECTED = "REJECTED";

    static final String ST_RETURNED = "RETURNED";

    static final String ST_CANCELLED = "CANCELLED";

    static final String ST_ORDERING = "ORDERING";

    static final String ST_PARTIAL_RECEIVED = "PARTIAL_RECEIVED";

    static final String ST_COMPLETED = "COMPLETED";

    /** 审核维度独有值 */
    static final String RV_WITHDRAWN = "WITHDRAWN";

    private static final String LABEL = "行政采购申请单";

    private final RequisitionMapper requisitionMapper;

    private final RequisitionLineMapper lineMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final PurchaseRequestChangeMapper changeMapper;

    public RequisitionTxService(RequisitionMapper requisitionMapper, RequisitionLineMapper lineMapper,
                                AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                PurchaseRequestChangeMapper changeMapper) {
        this.requisitionMapper = requisitionMapper;
        this.lineMapper = lineMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.changeMapper = changeMapper;
    }

    /** @return 新建请购单主键 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(Requisition req, List<RequisitionLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        req.setVersionNo(0);
        req.setDelFlag("0");
        req.setStatus(ST_DRAFT);
        req.setReviewStatus(ST_DRAFT);
        req.setChangeCount(0);
        req.setClosedFlag("0");
        req.setCreatedBy(operator.getOperatorId());
        req.setCreatedAt(now);
        req.setUpdatedBy(operator.getOperatorId());
        req.setUpdatedAt(now);
        requisitionMapper.insert(req);
        for (RequisitionLine line : lines) {
            line.setRequestId(req.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        auditTrail.logStatus(req.getCompanyId(), BIZ, req.getId(), StatusLog.DIM_BUSINESS,
                null, ST_DRAFT, "CREATE", operator, null);
        auditTrail.logStatus(req.getCompanyId(), BIZ, req.getId(), StatusLog.DIM_REVIEW,
                null, ST_DRAFT, "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, req.getId(),
                req.getCompanyId(), operator.getOperatorId());
        return req.getId();
    }

    /** 草稿保存：整单重建明细（DRAFT/REJECTED 尚无下游引用，可整删整建）。 */
    @Transactional(rollbackFor = Exception.class)
    public void saveDraft(Requisition patch, List<RequisitionLine> lines, OperatorContext operator,
                          String idempotencyKey, String fingerprint) {
        int rows = requisitionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.delete(Wrappers.<RequisitionLine>lambdaQuery()
                .eq(RequisitionLine::getRequestId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (RequisitionLine line : lines) {
            line.setId(null);
            line.setRequestId(patch.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 状态流转：两维目标态由编排层给定，变化的维度各写一条状态日志；
     * reviewAction 非空时同事务写审核留痕。
     *
     * @param applyApproved true = 审核通过动作，批准量落定（approved=requested，NULL 才写）
     */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Requisition patch, String businessNo, String fromBiz, String toBiz,
                           String fromReview, String toReview, String actionCode, String reviewAction,
                           String changeType, String reason, boolean applyApproved,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requisitionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (applyApproved) {
            lineMapper.applyApprovedQty(patch.getCompanyId(), patch.getId());
        }
        if (toBiz != null && !toBiz.equals(fromBiz)) {
            auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                    fromBiz, toBiz, actionCode, operator, reason);
        }
        if (toReview != null && !toReview.equals(fromReview)) {
            auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_REVIEW,
                    fromReview, toReview, actionCode, operator, reason);
        }
        if (reviewAction != null) {
            auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), businessNo, reviewAction,
                    fromBiz, toBiz == null ? fromBiz : toBiz, operator, reason, changeType);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 变更落库（02.1.3 §6）：受控合并明细（保留被下游引用行的身份与数量链），
     * DEMAND/COST 类变更同步返审；change_count 累加与 last_change_type 在 patch 里给出；
     * 变更留痕记录（前后快照）与主表同事务写 gad_purchase_request_change。
     */
    @Transactional(rollbackFor = Exception.class)
    public void change(Requisition patch, PurchaseRequestChange changeRecord, String businessNo,
                       List<Long> deleteLineIds,
                       List<RequisitionLine> updateLines, List<RequisitionLine> insertLines,
                       boolean returnForReview, String changeType, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requisitionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (!deleteLineIds.isEmpty()) {
            lineMapper.delete(Wrappers.<RequisitionLine>lambdaQuery()
                    .eq(RequisitionLine::getRequestId, patch.getId())
                    .in(RequisitionLine::getId, deleteLineIds));
        }
        LocalDateTime now = LocalDateTime.now();
        for (RequisitionLine line : updateLines) {
            line.setUpdatedAt(now);
            lineMapper.updateById(line);
        }
        for (RequisitionLine line : insertLines) {
            line.setId(null);
            line.setRequestId(patch.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            lineMapper.insert(line);
        }
        if (changeRecord != null) {
            changeMapper.insert(changeRecord);
        }
        if (returnForReview) {
            auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                    ST_APPROVED, ST_RETURNED, "CHANGE", operator, reason);
            auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_REVIEW,
                    ST_APPROVED, ST_SUBMITTED, "CHANGE", operator, reason);
        }
        auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), businessNo, "CHANGE",
                ST_APPROVED, returnForReview ? ST_RETURNED : ST_APPROVED, operator, reason, changeType);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 取消：主态落 CANCELLED，同事务把未占用行 cancelled=requested（D03 前置校验在编排层）。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Requisition patch, String businessNo, String fromBiz, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requisitionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        lineMapper.cancelAllLines(patch.getCompanyId(), patch.getId());
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromBiz, ST_CANCELLED, "CANCEL", operator, reason);
        auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), businessNo, "CANCEL",
                fromBiz, ST_CANCELLED, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 关闭：受控维度（closed_flag），业务态保持 COMPLETED；单独记 DIM_CLOSE 一轨。 */
    @Transactional(rollbackFor = Exception.class)
    public void close(Requisition patch, String businessNo, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = requisitionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_CLOSE,
                ST_COMPLETED, "CLOSED", "CLOSE", operator, reason);
        auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), businessNo, "CLOSE",
                ST_COMPLETED, ST_COMPLETED, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    Requisition selectInCompany(Long companyId, Long id) {
        return requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                .eq(Requisition::getId, id)
                .eq(Requisition::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
