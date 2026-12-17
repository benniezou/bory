package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealReversal;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealReversalMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 就餐消费冲销写事务：编号统一由 GAD_CANTEEN_MEAL_REVERSAL 规则生成；
 * 同一事务内插入冲销记录、CAS 将原就餐记录 NORMAL→REVERSED、追加 REVERSE 业务历史与审计日志。
 */
@Service
public class CanteenMealReversalTxService {

    private static final String BIZ_RECORD = CanteenMealConstants.BIZ_MEAL_RECORD;

    private static final String BIZ_REVERSAL = CanteenMealConstants.BIZ_MEAL_REVERSAL;

    private final CanteenMealReversalMapper reversalMapper;

    private final CanteenMealRecordMapper recordMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public CanteenMealReversalTxService(CanteenMealReversalMapper reversalMapper,
                                        CanteenMealRecordMapper recordMapper,
                                        ICanteenBusinessHistoryService businessHistoryService,
                                        AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                        BusinessNumberGenerator numberGenerator) {
        this.reversalMapper = reversalMapper;
        this.recordMapper = recordMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenMealReversal reversal, CanteenMealRecord record,
                       String beforeRecordJson, String afterRecordJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        reversal.setReversalNo(numberGenerator.next(CanteenMealConstants.RULE_MEAL_REVERSAL, null));
        reversal.setCreatedAt(now);
        if (reversal.getConfirmedAt() == null) {
            reversal.setConfirmedAt(now);
        }
        try {
            reversalMapper.insert(reversal);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("冲销单号或冲销记录已存在");
        }
        int rows = recordMapper.update(null, Wrappers.<CanteenMealRecord>lambdaUpdate()
                .set(CanteenMealRecord::getRecordStatus, CanteenMealConstants.RECORD_STATUS_REVERSED)
                .eq(CanteenMealRecord::getId, record.getId())
                .eq(CanteenMealRecord::getCompanyId, record.getCompanyId())
                .eq(CanteenMealRecord::getRecordStatus, CanteenMealConstants.RECORD_STATUS_NORMAL));
        OptimisticLockUtils.checkUpdated(rows, "就餐记录");
        businessHistoryService.record(record.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_REVERSE, beforeRecordJson, afterRecordJson,
                reason, operator.getOperatorId());
        String truncatedReason = CanteenMealSupport.truncate(reason,
                CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN);
        auditTrail.logStatus(record.getCompanyId(), BIZ_RECORD, record.getId(),
                StatusLog.DIM_BUSINESS, CanteenMealConstants.RECORD_STATUS_NORMAL,
                CanteenMealConstants.RECORD_STATUS_REVERSED, CanteenMealConstants.ACTION_REVERSE,
                operator, truncatedReason);
        auditTrail.logStatus(reversal.getCompanyId(), BIZ_REVERSAL, reversal.getId(),
                StatusLog.DIM_BUSINESS, null, CanteenMealConstants.REVERSAL_STATUS_CONFIRMED,
                CanteenMealConstants.ACTION_CONFIRM, operator, truncatedReason);
        idempotencyGuard.record(BIZ_REVERSAL, idempotencyKey, fingerprint, reversal.getId(),
                reversal.getCompanyId(), operator.getOperatorId());
        return reversal.getId();
    }
}
