package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 宿舍费用账单明细写事务：明细表无 company_id，归属由账单校验；
 * 每次明细变更（新增/修改/删除/整体替换）在同一事务内重算账单 total_amount = Σ amount（scale 2）
 * 并同步 outstanding_amount = total - paid（若 paid > 新合计则拒绝）；
 * 业务历史统一记入 BUSINESS_BILL（businessId = billId，changeType = UPDATE）；
 * 审计使用 GAD_DORM_BILL_LINE（businessId = billId）；幂等记录业务类型使用 GAD_DORM_BILL_LINE。
 */
@Service
public class DormBillLineTxService {

    private static final String LINE_BIZ = DormFeeConstants.BIZ_BILL_LINE;

    private static final String LINE_LABEL = "费用明细";

    private static final String BILL_LABEL = "宿舍费用账单";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final DormBillLineMapper lineMapper;

    private final DormBillMapper billMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormBillLineTxService(DormBillLineMapper lineMapper,
                                 DormBillMapper billMapper,
                                 IDormBusinessHistoryService businessHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新增明细

    @Transactional(rollbackFor = Exception.class)
    public Long add(DormBill bill, DormBillLine line, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormBillLine> oldLines = loadLines(bill.getId());
        line.setId(null);
        line.setBillId(bill.getId());
        line.setCreatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用明细行号已存在");
        }
        List<DormBillLine> newLines = new ArrayList<>(oldLines);
        newLines.add(line);
        DormBill afterBill = recalculateBill(bill, newLines, now);
        recordHistoryAndAudit(bill, oldLines, afterBill, newLines, DormFeeConstants.ACTION_ADD, reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, line.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    // ------------------------------------------------------------ 修改明细

    @Transactional(rollbackFor = Exception.class)
    public void update(DormBill bill, DormBillLine current, DormBillLine patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormBillLine> oldLines = loadLines(bill.getId());
        int rows = lineMapper.update(null, Wrappers.<DormBillLine>lambdaUpdate()
                .set(DormBillLine::getLineNo, patch.getLineNo())
                .set(DormBillLine::getFeeType, patch.getFeeType())
                .set(DormBillLine::getFeeRuleId, patch.getFeeRuleId())
                .set(DormBillLine::getFeeDescription, patch.getFeeDescription())
                .set(DormBillLine::getQuantity, patch.getQuantity())
                .set(DormBillLine::getUnitCode, patch.getUnitCode())
                .set(DormBillLine::getUnitPrice, patch.getUnitPrice())
                .set(DormBillLine::getAmount, patch.getAmount())
                .set(DormBillLine::getCurrencyCode, patch.getCurrencyCode())
                .set(DormBillLine::getUsageStartDate, patch.getUsageStartDate())
                .set(DormBillLine::getUsageEndDate, patch.getUsageEndDate())
                .set(DormBillLine::getCalculationSnapshot, patch.getCalculationSnapshot())
                .eq(DormBillLine::getId, current.getId())
                .eq(DormBillLine::getBillId, bill.getId()));
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        patch.setCreatedAt(current.getCreatedAt());
        List<DormBillLine> newLines = replaceLine(oldLines, current.getId(), patch);
        DormBill afterBill = recalculateBill(bill, newLines, now);
        recordHistoryAndAudit(bill, oldLines, afterBill, newLines, DormFeeConstants.ACTION_UPDATE,
                reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, current.getId(),
                bill.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 删除明细

    @Transactional(rollbackFor = Exception.class)
    public void delete(DormBill bill, DormBillLine line, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormBillLine> oldLines = loadLines(bill.getId());
        int rows = lineMapper.delete(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getId, line.getId())
                .eq(DormBillLine::getBillId, bill.getId()));
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        List<DormBillLine> newLines = new ArrayList<>();
        for (DormBillLine old : oldLines) {
            if (!line.getId().equals(old.getId())) {
                newLines.add(old);
            }
        }
        DormBill afterBill = recalculateBill(bill, newLines, now);
        recordHistoryAndAudit(bill, oldLines, afterBill, newLines, DormFeeConstants.ACTION_DELETE,
                reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, line.getId(),
                bill.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 整体替换明细

    @Transactional(rollbackFor = Exception.class)
    public int replace(DormBill bill, List<DormBillLine> items, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormBillLine> oldLines = loadLines(bill.getId());
        lineMapper.delete(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, bill.getId()));
        List<DormBillLine> newLines = new ArrayList<>();
        if (items != null) {
            for (DormBillLine item : items) {
                item.setId(null);
                item.setBillId(bill.getId());
                item.setCreatedAt(now);
                try {
                    lineMapper.insert(item);
                } catch (DuplicateKeyException ex) {
                    throw new ServiceException("费用明细行号已存在");
                }
                newLines.add(item);
            }
        }
        DormBill afterBill = recalculateBill(bill, newLines, now);
        recordHistoryAndAudit(bill, oldLines, afterBill, newLines, DormFeeConstants.ACTION_REPLACE,
                reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, bill.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return newLines.size();
    }

    // ------------------------------------------------------------ 内部：重算与留痕

    /**
     * 重算账单金额：total_amount = Σ amount（scale 2），outstanding_amount = total - paid；
     * paid > total 时拒绝；以 CAS 条件（DRAFT）更新账单，防止与确认/作废并发。
     */
    private DormBill recalculateBill(DormBill bill, List<DormBillLine> newLines, LocalDateTime now) {
        BigDecimal total = ZERO;
        for (DormBillLine line : newLines) {
            if (line.getAmount() != null) {
                total = total.add(line.getAmount());
            }
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal paid = bill.getPaidAmount() == null ? ZERO : bill.getPaidAmount();
        if (paid.compareTo(total) > 0) {
            throw new ServiceException("已支付金额大于费用明细合计金额，无法更新账单金额");
        }
        BigDecimal outstanding = total.subtract(paid).setScale(2, RoundingMode.HALF_UP);
        int rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getTotalAmount, total)
                .set(DormBill::getOutstandingAmount, outstanding)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .eq(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setTotalAmount(total);
        after.setOutstandingAmount(outstanding);
        after.setUpdatedAt(now);
        return after;
    }

    private List<DormBillLine> loadLines(Long billId) {
        List<DormBillLine> lines = lineMapper.selectList(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, billId)
                .orderByAsc(DormBillLine::getLineNo)
                .orderByAsc(DormBillLine::getId));
        return lines == null ? new ArrayList<>() : new ArrayList<>(lines);
    }

    private static List<DormBillLine> replaceLine(List<DormBillLine> oldLines, Long lineId,
                                                  DormBillLine patch) {
        List<DormBillLine> newLines = new ArrayList<>();
        boolean replaced = false;
        for (DormBillLine old : oldLines) {
            if (lineId.equals(old.getId())) {
                newLines.add(patch);
                replaced = true;
            } else {
                newLines.add(old);
            }
        }
        if (!replaced) {
            newLines.add(patch);
        }
        return newLines;
    }

    private void recordHistoryAndAudit(DormBill bill, List<DormBillLine> beforeLines,
                                       DormBill afterBill, List<DormBillLine> afterLines,
                                       String action, String reason, OperatorContext operator) {
        businessHistoryService.record(bill.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                bill.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormFeeSupport.billWithLinesSnapshot(bill, beforeLines),
                DormFeeSupport.billWithLinesSnapshot(afterBill, afterLines),
                reason, operator.getOperatorId());
        auditTrail.logStatus(bill.getCompanyId(), LINE_BIZ, bill.getId(), StatusLog.DIM_BUSINESS,
                bill.getBillStatus(), bill.getBillStatus(), action, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
    }
}
