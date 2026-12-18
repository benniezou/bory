package com.bory.gad.canteen.meal.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 就餐导入批次写事务：批次号由 GAD_CANTEEN_MEAL_IMPORT 规则生成；
 * 预检、确认、执行、取消均以 CAS 条件更新 + 状态审计 + 幂等记录同事务落库。
 */
@Service
public class CanteenMealImportBatchTxService {

    private static final Logger log = LoggerFactory.getLogger(CanteenMealImportBatchTxService.class);

    private static final String BIZ_BATCH = CanteenMealConstants.BIZ_MEAL_IMPORT_BATCH;

    private static final String BIZ_RECORD = CanteenMealConstants.BIZ_MEAL_RECORD;

    private static final String LABEL_BATCH = "导入批次";

    private static final String LABEL_LINE = "导入明细";

    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(CanteenMealConstants.AMOUNT_SCALE,
            RoundingMode.HALF_UP);

    private final CanteenMealImportBatchMapper batchMapper;

    private final CanteenMealImportLineMapper lineMapper;

    private final CanteenMealRecordMapper recordMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final CanteenMealSubsidyCalculator subsidyCalculator;

    public CanteenMealImportBatchTxService(CanteenMealImportBatchMapper batchMapper,
                                           CanteenMealImportLineMapper lineMapper,
                                           CanteenMealRecordMapper recordMapper,
                                           ICanteenBusinessHistoryService businessHistoryService,
                                           AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                           BusinessNumberGenerator numberGenerator,
                                           CanteenMealSubsidyCalculator subsidyCalculator) {
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.recordMapper = recordMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.subsidyCalculator = subsidyCalculator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenMealImportBatch batch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        batch.setBatchNo(numberGenerator.next(CanteenMealConstants.RULE_MEAL_IMPORT, null));
        batch.setCreatedAt(now);
        batch.setUploadedAt(now);
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导入批次编号已存在");
        }
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                null, CanteenMealConstants.IMPORT_BATCH_UPLOADED, CanteenMealConstants.ACTION_CREATE,
                operator, CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_BATCH, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return batch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void precheck(CanteenMealImportBatch batch, List<PrecheckOutcome> outcomes,
                         String reason, OperatorContext operator, String idempotencyKey,
                         String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int validCount = 0;
        int invalidCount = 0;
        for (PrecheckOutcome outcome : outcomes) {
            int rows = lineMapper.update(null, Wrappers.<CanteenMealImportLine>lambdaUpdate()
                    .set(CanteenMealImportLine::getLineStatus, outcome.getLineStatus())
                    .set(CanteenMealImportLine::getNormalizedSnapshot, outcome.getNormalizedSnapshot())
                    .set(CanteenMealImportLine::getErrorMessage, outcome.getErrorMessage())
                    .set(CanteenMealImportLine::getUpdatedAt, now)
                    .eq(CanteenMealImportLine::getId, outcome.getLineId())
                    .eq(CanteenMealImportLine::getBatchId, batch.getId())
                    .eq(CanteenMealImportLine::getLineStatus,
                            CanteenMealConstants.IMPORT_LINE_PENDING));
            OptimisticLockUtils.checkUpdated(rows, LABEL_LINE);
            if (CanteenMealConstants.IMPORT_LINE_VALID.equals(outcome.getLineStatus())) {
                validCount++;
            } else {
                invalidCount++;
            }
        }
        int rows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .set(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_PRECHECKED)
                .set(CanteenMealImportBatch::getTotalCount, outcomes.size())
                .set(CanteenMealImportBatch::getSuccessCount, validCount)
                .set(CanteenMealImportBatch::getFailureCount, invalidCount)
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_UPLOADED));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_UPLOADED,
                CanteenMealConstants.IMPORT_BATCH_PRECHECKED, CanteenMealConstants.ACTION_PRECHECK,
                operator, CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_BATCH, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(CanteenMealImportBatch batch, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .set(CanteenMealImportBatch::getBatchStatus, CanteenMealConstants.IMPORT_BATCH_CONFIRMED)
                .set(CanteenMealImportBatch::getConfirmedBy, operator.getOperatorId())
                .set(CanteenMealImportBatch::getConfirmedAt, now)
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_PRECHECKED));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PRECHECKED,
                CanteenMealConstants.IMPORT_BATCH_CONFIRMED, CanteenMealConstants.ACTION_CONFIRM,
                operator, CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_BATCH, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public ProcessSummary process(CanteenMealImportBatch batch, List<CanteenMealImportLine> lines,
                                  String reason, OperatorContext operator, String idempotencyKey,
                                  String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .set(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_PROCESSING)
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_CONFIRMED,
                CanteenMealConstants.IMPORT_BATCH_PROCESSING, CanteenMealConstants.ACTION_PROCESS,
                operator, CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        int total = lines.size();
        int success = 0;
        int failure = 0;
        for (CanteenMealImportLine line : lines) {
            String lineStatus = line.getLineStatus();
            if (CanteenMealConstants.IMPORT_LINE_INVALID.equals(lineStatus)) {
                failure++;
                continue;
            }
            if (!CanteenMealConstants.IMPORT_LINE_VALID.equals(lineStatus)) {
                updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_INVALID, null, null,
                        "导入明细状态不允许执行导入", now);
                failure++;
                continue;
            }
            CanteenMealSupport.ImportedMeal meal;
            try {
                JsonNode normalized = CanteenMealSupport.parseJson(line.getNormalizedSnapshot(),
                        "标准化快照");
                meal = CanteenMealSupport.parseImportedMeal(normalized, line.getSourceRecordNo());
            } catch (ServiceException ex) {
                log.warn("就餐导入明细标准化快照解析失败: batchId={}, lineId={}",
                        batch.getId(), line.getId(), ex);
                updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_INVALID, null, null,
                        CanteenMealSupport.truncate(ex.getMessage(),
                                CanteenMealConstants.ERROR_MESSAGE_MAX_LEN), now);
                failure++;
                continue;
            }
            List<CanteenMealRecord> duplicated = recordMapper.selectList(
                    Wrappers.<CanteenMealRecord>lambdaQuery()
                            .eq(CanteenMealRecord::getCompanyId, batch.getCompanyId())
                            .eq(CanteenMealRecord::getRecordSource, meal.recordSource)
                            .eq(CanteenMealRecord::getExternalRecordNo, meal.externalRecordNo));
            if (duplicated != null && !duplicated.isEmpty()) {
                updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_SKIPPED, null,
                        duplicated.get(0).getId(), null, now);
                success++;
                continue;
            }
            CanteenMealSubsidyCalculator.Result calculation;
            try {
                calculation = subsidyCalculator.calculate(batch.getCompanyId(), batch.getCanteenId(),
                        meal.mealPeriodId, meal.employeeId, meal.departmentId, meal.dinerType,
                        meal.mealAt.toLocalDate(), meal.grossAmount);
            } catch (ServiceException ex) {
                log.warn("就餐导入明细补助计算失败: batchId={}, lineId={}, canteenId={}",
                        batch.getId(), line.getId(), batch.getCanteenId(), ex);
                updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_INVALID, null, null,
                        CanteenMealSupport.truncate(ex.getMessage(),
                                CanteenMealConstants.ERROR_MESSAGE_MAX_LEN), now);
                failure++;
                continue;
            }
            BigDecimal subsidy = calculation.getSubsidyAmount() == null ? ZERO_2
                    : calculation.getSubsidyAmount();
            if (subsidy.compareTo(meal.grossAmount) > 0) {
                subsidy = meal.grossAmount;
            }
            BigDecimal payable = meal.grossAmount.subtract(subsidy)
                    .setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
            CanteenMealRecord record = new CanteenMealRecord();
            record.setCompanyId(batch.getCompanyId());
            record.setCanteenId(batch.getCanteenId());
            record.setServicePlanId(meal.servicePlanId);
            record.setMealPeriodId(meal.mealPeriodId);
            record.setEmployeeId(meal.employeeId);
            record.setEmployeeName(meal.employeeName);
            record.setDepartmentId(meal.departmentId);
            record.setDinerType(meal.dinerType);
            record.setMealMethod(meal.mealMethod);
            record.setMealAt(meal.mealAt);
            record.setQuantity(meal.quantity);
            record.setGrossAmount(meal.grossAmount);
            record.setSubsidyAmount(subsidy);
            record.setPayableAmount(payable);
            record.setCurrencyCode(meal.currencyCode);
            record.setPaymentMethod(meal.paymentMethod);
            record.setExternalRecordNo(meal.externalRecordNo);
            record.setRecordSource(meal.recordSource);
            record.setRecordStatus(CanteenMealConstants.RECORD_STATUS_NORMAL);
            record.setRecordedBy(operator.getOperatorId());
            record.setRecordedAt(now);
            record.setRemark(meal.remark);
            record.setCreatedAt(now);
            record.setMealRecordNo(numberGenerator.next(CanteenMealConstants.RULE_MEAL_RECORD, null));
            try {
                recordMapper.insert(record);
            } catch (DuplicateKeyException ex) {
                log.warn("就餐记录唯一键冲突，转重复校验: batchId={}, lineId={}",
                        batch.getId(), line.getId(), ex);
                List<CanteenMealRecord> existing = recordMapper.selectList(
                        Wrappers.<CanteenMealRecord>lambdaQuery()
                                .eq(CanteenMealRecord::getCompanyId, batch.getCompanyId())
                                .eq(CanteenMealRecord::getRecordSource, meal.recordSource)
                                .eq(CanteenMealRecord::getExternalRecordNo, meal.externalRecordNo));
                if (existing != null && !existing.isEmpty()) {
                    updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_SKIPPED, null,
                            existing.get(0).getId(), null, now);
                    success++;
                } else {
                    updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_INVALID, null, null,
                            "就餐记录编号或外部消费流水已存在，疑似重复消费", now);
                    failure++;
                }
                continue;
            }
            businessHistoryService.record(batch.getCompanyId(),
                    CanteenBaseConstants.HISTORY_MEAL_RECORD, record.getId(),
                    CanteenBaseConstants.HISTORY_CHANGE_CREATE, null,
                    CanteenMealSupport.mealRecordCreateSnapshot(record, calculation.toSnapshot()),
                    reason, operator.getOperatorId());
            auditTrail.logStatus(batch.getCompanyId(), BIZ_RECORD, record.getId(),
                    StatusLog.DIM_BUSINESS, null, CanteenMealConstants.RECORD_STATUS_NORMAL,
                    CanteenMealConstants.ACTION_CREATE, operator,
                    CanteenMealSupport.truncate(reason,
                            CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
            updateLine(line, lineStatus, CanteenMealConstants.IMPORT_LINE_IMPORTED, null,
                    record.getId(), null, now);
            success++;
        }
        String finalStatus = success > 0 ? CanteenMealConstants.IMPORT_BATCH_COMPLETED
                : CanteenMealConstants.IMPORT_BATCH_FAILED;
        int batchRows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .set(CanteenMealImportBatch::getBatchStatus, finalStatus)
                .set(CanteenMealImportBatch::getTotalCount, total)
                .set(CanteenMealImportBatch::getSuccessCount, success)
                .set(CanteenMealImportBatch::getFailureCount, failure)
                .set(CanteenMealImportBatch::getCompletedAt, now)
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus,
                        CanteenMealConstants.IMPORT_BATCH_PROCESSING));
        OptimisticLockUtils.checkUpdated(batchRows, LABEL_BATCH);
        String finalAction = CanteenMealConstants.IMPORT_BATCH_COMPLETED.equals(finalStatus)
                ? CanteenMealConstants.ACTION_COMPLETE : CanteenMealConstants.ACTION_FAIL;
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PROCESSING, finalStatus, finalAction, operator,
                CanteenMealSupport.truncate(reason,
                        CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_BATCH, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return new ProcessSummary(total, success, failure, finalStatus);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(CanteenMealImportBatch batch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = batchMapper.update(null, Wrappers.<CanteenMealImportBatch>lambdaUpdate()
                .set(CanteenMealImportBatch::getBatchStatus, CanteenMealConstants.IMPORT_BATCH_CANCELLED)
                .eq(CanteenMealImportBatch::getId, batch.getId())
                .eq(CanteenMealImportBatch::getCompanyId, batch.getCompanyId())
                .eq(CanteenMealImportBatch::getBatchStatus, batch.getBatchStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        auditTrail.logStatus(batch.getCompanyId(), BIZ_BATCH, batch.getId(), StatusLog.DIM_BUSINESS,
                batch.getBatchStatus(), CanteenMealConstants.IMPORT_BATCH_CANCELLED,
                CanteenMealConstants.ACTION_CANCEL, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_BATCH, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
    }

    private void updateLine(CanteenMealImportLine line, String fromStatus, String toStatus,
                            String normalizedSnapshot, Long targetMealRecordId, String errorMessage,
                            LocalDateTime now) {
        int rows = lineMapper.update(null, Wrappers.<CanteenMealImportLine>lambdaUpdate()
                .set(CanteenMealImportLine::getLineStatus, toStatus)
                .set(normalizedSnapshot != null, CanteenMealImportLine::getNormalizedSnapshot,
                        normalizedSnapshot)
                .set(CanteenMealImportLine::getTargetMealRecordId, targetMealRecordId)
                .set(CanteenMealImportLine::getErrorMessage, errorMessage)
                .set(CanteenMealImportLine::getUpdatedAt, now)
                .eq(CanteenMealImportLine::getId, line.getId())
                .eq(CanteenMealImportLine::getBatchId, line.getBatchId())
                .eq(CanteenMealImportLine::getLineStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL_LINE);
    }

    /** 预检结论（Imple 计算校验结果，Tx 统一落库）。 */
    public static final class PrecheckOutcome {

        private final Long lineId;
        private final String lineStatus;
        private final String normalizedSnapshot;
        private final String errorMessage;

        private PrecheckOutcome(Long lineId, String lineStatus, String normalizedSnapshot,
                                String errorMessage) {
            this.lineId = lineId;
            this.lineStatus = lineStatus;
            this.normalizedSnapshot = normalizedSnapshot;
            this.errorMessage = errorMessage;
        }

        public static PrecheckOutcome valid(Long lineId, String normalizedSnapshot) {
            return new PrecheckOutcome(lineId, CanteenMealConstants.IMPORT_LINE_VALID,
                    normalizedSnapshot, null);
        }

        public static PrecheckOutcome invalid(Long lineId, String errorMessage) {
            return new PrecheckOutcome(lineId, CanteenMealConstants.IMPORT_LINE_INVALID, null,
                    CanteenMealSupport.truncate(errorMessage,
                    CanteenMealConstants.ERROR_MESSAGE_MAX_LEN));
        }

        public Long getLineId() { return lineId; }
        public String getLineStatus() { return lineStatus; }
        public String getNormalizedSnapshot() { return normalizedSnapshot; }
        public String getErrorMessage() { return errorMessage; }
    }

    /** 导入执行汇总。 */
    public static final class ProcessSummary {

        private final int totalCount;
        private final int successCount;
        private final int failureCount;
        private final String batchStatus;

        public ProcessSummary(int totalCount, int successCount, int failureCount,
                              String batchStatus) {
            this.totalCount = totalCount;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.batchStatus = batchStatus;
        }

        public int getTotalCount() { return totalCount; }
        public int getSuccessCount() { return successCount; }
        public int getFailureCount() { return failureCount; }
        public String getBatchStatus() { return batchStatus; }
    }
}
