package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 宿舍检查结果明细写事务：明细表无 company_id，归属由检查记录校验；
 * 业务历史记入 BUSINESS_INSPECTION（businessId = inspectionId），
 * 状态审计日志业务类型 GAD_DORM_INSPECTION_RESULT（businessId = inspectionId）。
 */
@Service
public class DormInspectionResultTxService {

    private static final String RESULT_BIZ = DormInspectionConstants.BIZ_INSPECTION_RESULT;

    private static final String LABEL = "检查结果明细";

    private final DormInspectionResultMapper resultMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormInspectionResultTxService(DormInspectionResultMapper resultMapper,
                                         IDormBusinessHistoryService businessHistoryService,
                                         AuditTrail auditTrail,
                                         IdempotencyGuard idempotencyGuard) {
        this.resultMapper = resultMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(DormInspection inspection, DormInspectionResult result, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormInspectionResult> oldResults = loadResults(inspection.getId());
        result.setId(null);
        result.setInspectionId(inspection.getId());
        result.setCreatedAt(now);
        try {
            resultMapper.insert(result);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查项目结果已存在");
        }
        List<DormInspectionResult> newResults = new ArrayList<>(oldResults);
        newResults.add(result);
        recordHistoryAndAudit(inspection, oldResults, newResults, DormInspectionConstants.ACTION_ADD,
                reason, operator);
        idempotencyGuard.record(RESULT_BIZ, idempotencyKey, fingerprint, result.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
        return result.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormInspection inspection, DormInspectionResult current, DormInspectionResult patch,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        List<DormInspectionResult> oldResults = loadResults(inspection.getId());
        int rows = resultMapper.update(null, Wrappers.<DormInspectionResult>lambdaUpdate()
                .set(DormInspectionResult::getInspectionItemId, patch.getInspectionItemId())
                .set(DormInspectionResult::getItemNameSnapshot, patch.getItemNameSnapshot())
                .set(DormInspectionResult::getResultValue, patch.getResultValue())
                .set(DormInspectionResult::getScore, patch.getScore())
                .set(DormInspectionResult::getFindingDescription, patch.getFindingDescription())
                .set(DormInspectionResult::getRectificationRequired, patch.getRectificationRequired())
                .eq(DormInspectionResult::getId, current.getId())
                .eq(DormInspectionResult::getInspectionId, inspection.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        List<DormInspectionResult> newResults = replaceResult(oldResults, current.getId(), patch);
        recordHistoryAndAudit(inspection, oldResults, newResults, DormInspectionConstants.ACTION_UPDATE,
                reason, operator);
        idempotencyGuard.record(RESULT_BIZ, idempotencyKey, fingerprint, current.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(DormInspection inspection, DormInspectionResult result, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        List<DormInspectionResult> oldResults = loadResults(inspection.getId());
        int rows = resultMapper.delete(Wrappers.<DormInspectionResult>lambdaQuery()
                .eq(DormInspectionResult::getId, result.getId())
                .eq(DormInspectionResult::getInspectionId, inspection.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        List<DormInspectionResult> newResults = new ArrayList<>();
        for (DormInspectionResult old : oldResults) {
            if (!result.getId().equals(old.getId())) {
                newResults.add(old);
            }
        }
        recordHistoryAndAudit(inspection, oldResults, newResults, DormInspectionConstants.ACTION_DELETE,
                reason, operator);
        idempotencyGuard.record(RESULT_BIZ, idempotencyKey, fingerprint, result.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public int replace(DormInspection inspection, List<DormInspectionResult> items, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormInspectionResult> oldResults = loadResults(inspection.getId());
        resultMapper.delete(Wrappers.<DormInspectionResult>lambdaQuery()
                .eq(DormInspectionResult::getInspectionId, inspection.getId()));
        int inserted = 0;
        if (items != null) {
            for (DormInspectionResult item : items) {
                item.setId(null);
                item.setInspectionId(inspection.getId());
                item.setCreatedAt(now);
                try {
                    resultMapper.insert(item);
                } catch (DuplicateKeyException ex) {
                    throw new ServiceException("检查项目结果已存在");
                }
                inserted++;
            }
        }
        recordHistoryAndAudit(inspection, oldResults, items == null ? List.of() : items,
                DormInspectionConstants.ACTION_REPLACE, reason, operator);
        idempotencyGuard.record(RESULT_BIZ, idempotencyKey, fingerprint, inspection.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
        return inserted;
    }

    // ------------------------------------------------------------ 内部

    private List<DormInspectionResult> loadResults(Long inspectionId) {
        List<DormInspectionResult> results = resultMapper.selectList(
                Wrappers.<DormInspectionResult>lambdaQuery()
                        .eq(DormInspectionResult::getInspectionId, inspectionId)
                        .orderByAsc(DormInspectionResult::getId));
        return results == null ? new ArrayList<>() : new ArrayList<>(results);
    }

    private static List<DormInspectionResult> replaceResult(List<DormInspectionResult> oldResults,
                                                            Long resultId, DormInspectionResult patch) {
        List<DormInspectionResult> newResults = new ArrayList<>();
        boolean replaced = false;
        for (DormInspectionResult old : oldResults) {
            if (resultId.equals(old.getId())) {
                newResults.add(patch);
                replaced = true;
            } else {
                newResults.add(old);
            }
        }
        if (!replaced) {
            newResults.add(patch);
        }
        return newResults;
    }

    private void recordHistoryAndAudit(DormInspection inspection, List<DormInspectionResult> before,
                                       List<DormInspectionResult> after, String action, String reason,
                                       OperatorContext operator) {
        businessHistoryService.record(inspection.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                inspection.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionSupport.resultListSnapshot(before),
                DormInspectionSupport.resultListSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(inspection.getCompanyId(), DormInspectionConstants.BIZ_INSPECTION_RESULT,
                inspection.getId(), StatusLog.DIM_BUSINESS, inspection.getStatus(), inspection.getStatus(),
                action, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
    }
}
