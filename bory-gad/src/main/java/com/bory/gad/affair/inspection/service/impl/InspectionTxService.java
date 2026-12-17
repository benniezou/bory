package com.bory.gad.affair.inspection.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.domain.InspectionRecord;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.domain.AffairInspectionResult;
import com.bory.gad.affair.inspection.mapper.AffairInspectionItemMapper;
import com.bory.gad.affair.inspection.mapper.AffairInspectionPlanMapper;
import com.bory.gad.affair.inspection.mapper.AffairInspectionResultMapper;
import com.bory.gad.affair.inspection.mapper.InspectionRecordMapper;
import com.bory.gad.affair.inspection.mapper.InspectionRectificationMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 行政巡检写事务（计划/项目/记录/结果明细/整改）。
 *
 * <p>主档状态流转、明细整单替换、巡检完成自动生成整改记录、复核与取消均与幂等键同事务；
 * 任一 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class InspectionTxService {

    static final String BIZ_PLAN = InspectionConstants.BIZ_PLAN;

    static final String BIZ_RECORD = InspectionConstants.BIZ_RECORD;

    static final String BIZ_RECTIFICATION = InspectionConstants.BIZ_RECTIFICATION;

    private static final String LABEL_PLAN = "GAD行政巡检计划";

    private static final String LABEL_RECORD = "GAD行政巡检记录";

    private static final String LABEL_RECTIFICATION = "GAD行政巡检整改";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final AffairInspectionPlanMapper planMapper;

    private final AffairInspectionItemMapper itemMapper;

    private final InspectionRecordMapper recordMapper;

    private final AffairInspectionResultMapper resultMapper;

    private final InspectionRectificationMapper rectificationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public InspectionTxService(AffairInspectionPlanMapper planMapper, AffairInspectionItemMapper itemMapper,
                               InspectionRecordMapper recordMapper, AffairInspectionResultMapper resultMapper,
                               InspectionRectificationMapper rectificationMapper, AuditTrail auditTrail,
                               IdempotencyGuard idempotencyGuard) {
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.recordMapper = recordMapper;
        this.resultMapper = resultMapper;
        this.rectificationMapper = rectificationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ---------------- 巡检计划

    @Transactional(rollbackFor = Exception.class)
    public Long createPlan(AffairInspectionPlan plan, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        try {
            planMapper.insert(plan);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("巡检计划编码已存在");
        }
        auditTrail.logStatus(plan.getCompanyId(), BIZ_PLAN, plan.getId(), StatusLog.DIM_BUSINESS,
                null, plan.getPlanStatus(), InspectionConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ_PLAN, idempotencyKey, fingerprint, plan.getId(), plan.getCompanyId(),
                operator.getOperatorId());
        return plan.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updatePlan(Long companyId, AffairInspectionPlan current, AffairInspectionPlan patch, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = planMapper.update(null, Wrappers.<AffairInspectionPlan>lambdaUpdate()
                .set(AffairInspectionPlan::getSiteId, patch.getSiteId())
                .set(AffairInspectionPlan::getPlanCode, patch.getPlanCode())
                .set(AffairInspectionPlan::getPlanName, patch.getPlanName())
                .set(AffairInspectionPlan::getInspectionType, patch.getInspectionType())
                .set(AffairInspectionPlan::getLocationId, patch.getLocationId())
                .set(AffairInspectionPlan::getFrequencyType, patch.getFrequencyType())
                .set(AffairInspectionPlan::getResponsibleDepartmentId, patch.getResponsibleDepartmentId())
                .set(AffairInspectionPlan::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(AffairInspectionPlan::getEffectiveFrom, patch.getEffectiveFrom())
                .set(AffairInspectionPlan::getEffectiveTo, patch.getEffectiveTo())
                .set(AffairInspectionPlan::getRemark, patch.getRemark())
                .set(AffairInspectionPlan::getUpdatedAt, now)
                .eq(AffairInspectionPlan::getId, current.getId())
                .eq(AffairInspectionPlan::getCompanyId, companyId)
                .eq(AffairInspectionPlan::getPlanStatus, current.getPlanStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_PLAN);
        auditTrail.logStatus(companyId, BIZ_PLAN, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPlanStatus(), current.getPlanStatus(), InspectionConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ_PLAN, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transitionPlan(Long companyId, Long id, String fromStatus, String targetStatus,
                               String actionCode, String reason, OperatorContext operator,
                               String idempotencyKey, String fingerprint) {
        int rows = planMapper.update(null, Wrappers.<AffairInspectionPlan>lambdaUpdate()
                .set(AffairInspectionPlan::getPlanStatus, targetStatus)
                .set(AffairInspectionPlan::getUpdatedAt, LocalDateTime.now())
                .eq(AffairInspectionPlan::getId, id)
                .eq(AffairInspectionPlan::getCompanyId, companyId)
                .eq(AffairInspectionPlan::getPlanStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL_PLAN);
        auditTrail.logStatus(companyId, BIZ_PLAN, id, StatusLog.DIM_BUSINESS,
                fromStatus, targetStatus, actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ_PLAN, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public AffairInspectionPlan selectPlanInCompany(Long companyId, Long id) {
        return planMapper.selectOne(Wrappers.<AffairInspectionPlan>lambdaQuery()
                .eq(AffairInspectionPlan::getId, id)
                .eq(AffairInspectionPlan::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    // ---------------- 巡检项目

    public List<AffairInspectionItem> listItems(Long planId) {
        return itemMapper.selectList(Wrappers.<AffairInspectionItem>lambdaQuery()
                .eq(AffairInspectionItem::getPlanId, planId)
                .orderByAsc(AffairInspectionItem::getSortOrder)
                .orderByAsc(AffairInspectionItem::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceItems(Long companyId, AffairInspectionPlan plan, List<AffairInspectionItem> items,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        itemMapper.delete(Wrappers.<AffairInspectionItem>lambdaQuery().eq(AffairInspectionItem::getPlanId, plan.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (AffairInspectionItem item : items) {
            item.setPlanId(plan.getId());
            item.setCreatedAt(now);
            itemMapper.insert(item);
        }
        auditTrail.logStatus(companyId, BIZ_PLAN, plan.getId(), StatusLog.DIM_BUSINESS,
                plan.getPlanStatus(), plan.getPlanStatus(), InspectionConstants.ACTION_ITEM_REPLACE,
                operator, null);
        idempotencyGuard.record(BIZ_PLAN, idempotencyKey, fingerprint, plan.getId(), companyId,
                operator.getOperatorId());
    }

    // ---------------- 巡检记录与结果明细

    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(InspectionRecord record, List<AffairInspectionResult> results, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("巡检记录编号已存在");
        }
        insertResults(record.getId(), results, now);
        auditTrail.logStatus(record.getCompanyId(), BIZ_RECORD, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getRecordStatus(), InspectionConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRecord(Long companyId, InspectionRecord current, InspectionRecord patch,
                             List<AffairInspectionResult> results, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(null, Wrappers.<InspectionRecord>lambdaUpdate()
                .set(InspectionRecord::getPlanId, patch.getPlanId())
                .set(InspectionRecord::getInspectionType, patch.getInspectionType())
                .set(InspectionRecord::getLocationId, patch.getLocationId())
                .set(InspectionRecord::getLocationSnapshot, patch.getLocationSnapshot())
                .set(InspectionRecord::getInspectionAt, patch.getInspectionAt())
                .set(InspectionRecord::getInspectionResult, patch.getInspectionResult())
                .set(InspectionRecord::getProblemCount, patch.getProblemCount())
                .set(InspectionRecord::getSummary, patch.getSummary())
                .eq(InspectionRecord::getId, current.getId())
                .eq(InspectionRecord::getCompanyId, companyId)
                .eq(InspectionRecord::getRecordStatus, InspectionConstants.RECORD_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL_RECORD);
        resultMapper.delete(Wrappers.<AffairInspectionResult>lambdaQuery()
                .eq(AffairInspectionResult::getInspectionRecordId, current.getId()));
        insertResults(current.getId(), results, LocalDateTime.now());
        auditTrail.logStatus(companyId, BIZ_RECORD, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRecordStatus(), current.getRecordStatus(), InspectionConstants.ACTION_UPDATE,
                operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void completeRecord(Long companyId, InspectionRecord current, InspectionRecord patch,
                               List<InspectionRectification> rectifications, OperatorContext operator,
                               String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(patch, Wrappers.<InspectionRecord>lambdaUpdate()
                .eq(InspectionRecord::getId, current.getId())
                .eq(InspectionRecord::getCompanyId, companyId)
                .eq(InspectionRecord::getRecordStatus, InspectionConstants.RECORD_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL_RECORD);
        LocalDateTime now = LocalDateTime.now();
        for (InspectionRectification rectification : rectifications) {
            rectification.setCompanyId(companyId);
            rectification.setCreatedAt(now);
            rectification.setUpdatedAt(now);
            try {
                rectificationMapper.insert(rectification);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("整改编号已存在");
            }
        }
        auditTrail.logStatus(companyId, BIZ_RECORD, current.getId(), StatusLog.DIM_BUSINESS,
                InspectionConstants.RECORD_STATUS_DRAFT, patch.getRecordStatus(),
                InspectionConstants.ACTION_COMPLETE, operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirmRecord(Long companyId, Long id, InspectionRecord patch, OperatorContext operator,
                              String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(patch, Wrappers.<InspectionRecord>lambdaUpdate()
                .eq(InspectionRecord::getId, id)
                .eq(InspectionRecord::getCompanyId, companyId)
                .eq(InspectionRecord::getRecordStatus, InspectionConstants.RECORD_STATUS_COMPLETED)
                .isNull(InspectionRecord::getConfirmedBy));
        OptimisticLockUtils.checkUpdated(rows, LABEL_RECORD);
        auditTrail.logStatus(companyId, BIZ_RECORD, id, StatusLog.DIM_BUSINESS,
                InspectionConstants.RECORD_STATUS_COMPLETED, InspectionConstants.RECORD_STATUS_COMPLETED,
                InspectionConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelRecord(Long companyId, Long id, String fromStatus, InspectionRecord patch, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        var wrapper = Wrappers.<InspectionRecord>lambdaUpdate()
                .eq(InspectionRecord::getId, id)
                .eq(InspectionRecord::getCompanyId, companyId)
                .eq(InspectionRecord::getRecordStatus, fromStatus);
        if (InspectionConstants.RECORD_STATUS_COMPLETED.equals(fromStatus)) {
            wrapper.isNull(InspectionRecord::getConfirmedBy);
        }
        int rows = recordMapper.update(patch, wrapper);
        OptimisticLockUtils.checkUpdated(rows, LABEL_RECORD);
        auditTrail.logStatus(companyId, BIZ_RECORD, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getRecordStatus(), InspectionConstants.ACTION_CANCEL,
                operator, truncate(reason));
        idempotencyGuard.record(BIZ_RECORD, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public InspectionRecord selectRecordInCompany(Long companyId, Long id) {
        return recordMapper.selectOne(Wrappers.<InspectionRecord>lambdaQuery()
                .eq(InspectionRecord::getId, id)
                .eq(InspectionRecord::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<AffairInspectionResult> listResults(Long recordId) {
        return resultMapper.selectList(Wrappers.<AffairInspectionResult>lambdaQuery()
                .eq(AffairInspectionResult::getInspectionRecordId, recordId)
                .orderByAsc(AffairInspectionResult::getId));
    }

    // ---------------- 整改记录

    public InspectionRectification selectRectificationInCompany(Long companyId, Long id) {
        return rectificationMapper.selectOne(Wrappers.<InspectionRectification>lambdaQuery()
                .eq(InspectionRectification::getId, id)
                .eq(InspectionRectification::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    @Transactional(rollbackFor = Exception.class)
    public void transitionRectification(Long companyId, Long id, String fromStatus,
                                        InspectionRectification patch, String actionCode, String reason,
                                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = rectificationMapper.update(patch, Wrappers.<InspectionRectification>lambdaUpdate()
                .set(InspectionRectification::getUpdatedAt, LocalDateTime.now())
                .eq(InspectionRectification::getId, id)
                .eq(InspectionRectification::getCompanyId, companyId)
                .eq(InspectionRectification::getRectificationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL_RECTIFICATION);
        auditTrail.logStatus(companyId, BIZ_RECTIFICATION, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getRectificationStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ_RECTIFICATION, idempotencyKey, fingerprint, id, companyId,
                operator.getOperatorId());
    }

    private void insertResults(Long recordId, List<AffairInspectionResult> results, LocalDateTime now) {
        if (results == null) {
            return;
        }
        for (AffairInspectionResult result : results) {
            result.setInspectionRecordId(recordId);
            result.setCreatedAt(now);
            resultMapper.insert(result);
        }
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
