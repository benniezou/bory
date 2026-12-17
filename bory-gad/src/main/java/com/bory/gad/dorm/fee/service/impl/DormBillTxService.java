package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 宿舍费用账单写事务：统一落库、CAS 条件更新、业务历史（businessType=BILL，businessId=billId）、
 * 状态审计日志（业务类型 GAD_DORM_BILL）与幂等记录。
 *
 * <p>账单编号由 BusinessNumberGenerator 按 GAD_DORM_BILL 规则生成（步长 6 位，EXPAND 溢出），不接受手工指定。
 */
@Service
public class DormBillTxService {

    private static final String BIZ = DormFeeConstants.BIZ_BILL;

    private static final String LABEL = "宿舍费用账单";

    private final DormBillMapper billMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormBillTxService(DormBillMapper billMapper,
                             IDormBusinessHistoryService businessHistoryService,
                             AuditTrail auditTrail,
                             IdempotencyGuard idempotencyGuard,
                             BusinessNumberGenerator numberGenerator) {
        this.billMapper = billMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT，归集状态 PENDING）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormBill bill, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        bill.setId(null);
        bill.setBillNo(numberGenerator.next(DormFeeConstants.NUMBER_BILL, null));
        bill.setBillStatus(DormFeeConstants.BILL_STATUS_DRAFT);
        bill.setGad10CollectStatus(DormFeeConstants.COLLECT_PENDING);
        bill.setCreatedBy(operator.getOperatorId());
        bill.setCreatedAt(now);
        bill.setUpdatedAt(now);
        try {
            billMapper.insert(bill);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("同一入住分配在该账期已存在账单");
        }
        businessHistoryService.record(bill.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                bill.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormFeeSupport.billSnapshot(bill), reason, operator.getOperatorId());
        auditTrail.logStatus(bill.getCompanyId(), BIZ, bill.getId(), StatusLog.DIM_BUSINESS,
                null, DormFeeConstants.BILL_STATUS_DRAFT, DormFeeConstants.ACTION_CREATE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, bill.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return bill.getId();
    }

    // ------------------------------------------------------------ 编辑主信息（仅 DRAFT）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormBill current, DormBill patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows;
        try {
            rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                    .set(DormBill::getBillingPeriod, patch.getBillingPeriod())
                    .set(DormBill::getBillingStartDate, patch.getBillingStartDate())
                    .set(DormBill::getBillingEndDate, patch.getBillingEndDate())
                    .set(DormBill::getTotalAmount, patch.getTotalAmount())
                    .set(DormBill::getPaidAmount, patch.getPaidAmount())
                    .set(DormBill::getOutstandingAmount, patch.getOutstandingAmount())
                    .set(DormBill::getCurrencyCode, patch.getCurrencyCode())
                    .set(DormBill::getRemark, patch.getRemark())
                    .set(DormBill::getUpdatedAt, now)
                    .eq(DormBill::getId, current.getId())
                    .eq(DormBill::getCompanyId, current.getCompanyId())
                    .eq(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_DRAFT));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("同一入住分配在该账期已存在账单");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormFeeSupport.billSnapshot(current), DormFeeSupport.billSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBillStatus(), current.getBillStatus(), DormFeeConstants.ACTION_UPDATE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（DRAFT→CONFIRMED）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormBill current, Long confirmerId, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_CONFIRMED)
                .set(DormBill::getConfirmedBy, confirmerId)
                .set(DormBill::getConfirmedAt, now)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, current.getId())
                .eq(DormBill::getCompanyId, current.getCompanyId())
                .eq(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormBill after = DormFeeSupport.copyBill(current);
        after.setBillStatus(DormFeeConstants.BILL_STATUS_CONFIRMED);
        after.setConfirmedBy(confirmerId);
        after.setConfirmedAt(now);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormFeeSupport.billSnapshot(current), DormFeeSupport.billSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                DormFeeConstants.BILL_STATUS_DRAFT, DormFeeConstants.BILL_STATUS_CONFIRMED,
                DormFeeConstants.ACTION_CONFIRM, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 发布（CONFIRMED→ISSUED）

    @Transactional(rollbackFor = Exception.class)
    public void issue(DormBill current, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_ISSUED)
                .set(DormBill::getIssuedAt, now)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, current.getId())
                .eq(DormBill::getCompanyId, current.getCompanyId())
                .eq(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormBill after = DormFeeSupport.copyBill(current);
        after.setBillStatus(DormFeeConstants.BILL_STATUS_ISSUED);
        after.setIssuedAt(now);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormFeeSupport.billSnapshot(current), DormFeeSupport.billSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                DormFeeConstants.BILL_STATUS_CONFIRMED, DormFeeConstants.BILL_STATUS_ISSUED,
                DormFeeConstants.ACTION_ISSUE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 登记收款（ISSUED/PARTIAL_PAID→PARTIAL_PAID/PAID）

    @Transactional(rollbackFor = Exception.class)
    public void recordPayment(DormBill current, BigDecimal newPaidAmount, BigDecimal newOutstandingAmount,
                              String targetStatus, String reason, OperatorContext operator,
                              String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getPaidAmount, newPaidAmount)
                .set(DormBill::getOutstandingAmount, newOutstandingAmount)
                .set(DormBill::getBillStatus, targetStatus)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, current.getId())
                .eq(DormBill::getCompanyId, current.getCompanyId())
                .eq(DormBill::getBillStatus, current.getBillStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormBill after = DormFeeSupport.copyBill(current);
        after.setPaidAmount(newPaidAmount);
        after.setOutstandingAmount(newOutstandingAmount);
        after.setBillStatus(targetStatus);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormFeeSupport.billSnapshot(current), DormFeeSupport.billSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBillStatus(), targetStatus, DormFeeConstants.ACTION_PAYMENT, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 作废（DRAFT/CONFIRMED/ISSUED/PARTIAL_PAID→VOID）

    @Transactional(rollbackFor = Exception.class)
    public void voidBill(DormBill current, String reason, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_VOID)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, current.getId())
                .eq(DormBill::getCompanyId, current.getCompanyId())
                .eq(DormBill::getBillStatus, current.getBillStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormBill after = DormFeeSupport.copyBill(current);
        after.setBillStatus(DormFeeConstants.BILL_STATUS_VOID);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormFeeSupport.billSnapshot(current), DormFeeSupport.billSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBillStatus(), DormFeeConstants.BILL_STATUS_VOID,
                DormFeeConstants.ACTION_VOID, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
