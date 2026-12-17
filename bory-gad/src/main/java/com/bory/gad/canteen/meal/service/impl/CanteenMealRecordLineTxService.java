package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealRecordLine;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordLineMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 就餐记录菜品明细写事务：写入同事务追加主记录业务历史（记录 + 明细快照）与明细审计日志。
 */
@Service
public class CanteenMealRecordLineTxService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_RECORD_LINE;

    private final CanteenMealRecordLineMapper lineMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenMealRecordLineTxService(CanteenMealRecordLineMapper lineMapper,
                                          ICanteenBusinessHistoryService businessHistoryService,
                                          AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(CanteenMealRecord record, CanteenMealRecordLine line,
                    List<CanteenMealRecordLine> linesBefore, String beforeJson, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        line.setCreatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("明细行号已存在");
        }
        List<CanteenMealRecordLine> afterLines = new ArrayList<>(
                linesBefore == null ? List.of() : linesBefore);
        afterLines.add(line);
        String afterJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, afterLines);
        businessHistoryService.record(record.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(record.getCompanyId(), BIZ, line.getId(), StatusLog.DIM_BUSINESS, null,
                record.getRecordStatus(), CanteenMealConstants.ACTION_CREATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, line.getId(),
                record.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenMealRecord record, CanteenMealRecordLine currentLine,
                       CanteenMealRecordLine patch, String beforeJson, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = lineMapper.update(null, Wrappers.<CanteenMealRecordLine>lambdaUpdate()
                .set(CanteenMealRecordLine::getLineNo, patch.getLineNo())
                .set(CanteenMealRecordLine::getDishId, patch.getDishId())
                .set(CanteenMealRecordLine::getDishCodeSnapshot, patch.getDishCodeSnapshot())
                .set(CanteenMealRecordLine::getDishNameSnapshot, patch.getDishNameSnapshot())
                .set(CanteenMealRecordLine::getQuantity, patch.getQuantity())
                .set(CanteenMealRecordLine::getUnitPrice, patch.getUnitPrice())
                .set(CanteenMealRecordLine::getGrossAmount, patch.getGrossAmount())
                .set(CanteenMealRecordLine::getSubsidyAmount, patch.getSubsidyAmount())
                .set(CanteenMealRecordLine::getPayableAmount, patch.getPayableAmount())
                .set(CanteenMealRecordLine::getCurrencyCode, patch.getCurrencyCode())
                .eq(CanteenMealRecordLine::getId, currentLine.getId())
                .eq(CanteenMealRecordLine::getMealRecordId, currentLine.getMealRecordId())
                .eq(CanteenMealRecordLine::getLineNo, currentLine.getLineNo()));
        OptimisticLockUtils.checkUpdated(rows, "就餐明细");
        businessHistoryService.record(record.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(record.getCompanyId(), BIZ, currentLine.getId(), StatusLog.DIM_BUSINESS,
                record.getRecordStatus(), record.getRecordStatus(),
                CanteenMealConstants.ACTION_UPDATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, currentLine.getId(),
                record.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public int replace(CanteenMealRecord record, List<CanteenMealRecordLine> newLines,
                       String beforeJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        lineMapper.delete(Wrappers.<CanteenMealRecordLine>lambdaQuery()
                .eq(CanteenMealRecordLine::getMealRecordId, record.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (CanteenMealRecordLine line : newLines) {
            line.setId(null);
            line.setMealRecordId(record.getId());
            line.setCreatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("明细行号已存在");
            }
        }
        String afterJson = CanteenMealSupport.mealRecordWithLinesSnapshot(record, newLines);
        businessHistoryService.record(record.getCompanyId(),
                CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, CanteenMealConstants.ACTION_REPLACE, CanteenMealConstants.ACTION_REPLACE,
                operator, CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, (long) newLines.size(),
                record.getCompanyId(), operator.getOperatorId());
        return newLines.size();
    }
}
