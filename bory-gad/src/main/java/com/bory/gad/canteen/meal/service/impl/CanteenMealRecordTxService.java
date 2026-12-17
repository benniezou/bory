package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 员工就餐记录写事务：编号统一由 GAD_CANTEEN_MEAL_RECORD 规则生成，
 * 业务历史落「记录 + 补贴计算/规则快照」，审计日志与幂等记录同事务留痕。
 */
@Service
public class CanteenMealRecordTxService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_RECORD;

    private static final String LABEL = "就餐记录";

    private final CanteenMealRecordMapper recordMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public CanteenMealRecordTxService(CanteenMealRecordMapper recordMapper,
                                      ICanteenBusinessHistoryService businessHistoryService,
                                      AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                      BusinessNumberGenerator numberGenerator) {
        this.recordMapper = recordMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenMealRecord record, Map<String, Object> subsidySnapshot, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setMealRecordNo(numberGenerator.next(CanteenMealConstants.RULE_MEAL_RECORD, null));
        record.setCreatedAt(now);
        String afterJson = CanteenMealSupport.mealRecordCreateSnapshot(record, subsidySnapshot);
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("就餐记录编号或外部消费流水已存在，疑似重复消费");
        }
        businessHistoryService.record(record.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getRecordStatus(), CanteenMealConstants.ACTION_CREATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(),
                record.getCompanyId(), operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenMealRecord current, CanteenMealRecord patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(null, Wrappers.<CanteenMealRecord>lambdaUpdate()
                .set(CanteenMealRecord::getMealMethod, patch.getMealMethod())
                .set(CanteenMealRecord::getPaymentMethod, patch.getPaymentMethod())
                .set(CanteenMealRecord::getEmployeeName, patch.getEmployeeName())
                .set(CanteenMealRecord::getDepartmentId, patch.getDepartmentId())
                .set(CanteenMealRecord::getRemark, patch.getRemark())
                .eq(CanteenMealRecord::getId, current.getId())
                .eq(CanteenMealRecord::getCompanyId, current.getCompanyId())
                .eq(CanteenMealRecord::getRecordStatus, CanteenMealConstants.RECORD_STATUS_NORMAL));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, current.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRecordStatus(), current.getRecordStatus(),
                CanteenMealConstants.ACTION_UPDATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void voidRecord(CanteenMealRecord current, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = recordMapper.update(null, Wrappers.<CanteenMealRecord>lambdaUpdate()
                .set(CanteenMealRecord::getRecordStatus, CanteenMealConstants.RECORD_STATUS_VOID)
                .eq(CanteenMealRecord::getId, current.getId())
                .eq(CanteenMealRecord::getCompanyId, current.getCompanyId())
                .eq(CanteenMealRecord::getRecordStatus, CanteenMealConstants.RECORD_STATUS_NORMAL));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, current.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_CANCEL, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.RECORD_STATUS_NORMAL, CanteenMealConstants.RECORD_STATUS_VOID,
                CanteenMealConstants.ACTION_VOID, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
