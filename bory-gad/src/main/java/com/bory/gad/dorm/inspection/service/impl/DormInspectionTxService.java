package com.bory.gad.dorm.inspection.service.impl;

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
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 宿舍检查记录写事务：业务历史记入 BUSINESS_INSPECTION（businessId = inspectionId），
 * 状态审计日志业务类型 GAD_DORM_INSPECTION。
 *
 * <p>完成检查（DRAFT→COMPLETED）在同一事务内：CAS 更新汇总结果 → 写检查记录历史与审计 →
 * 对每个 rectification_required=1 的结果明细自动生成整改任务（OPEN，编号 GAD_DORM_RECTIFICATION）。
 * 检查完成 CAS 以 DRAFT 为条件，保证同一检查记录不会重复生成整改任务。
 */
@Service
public class DormInspectionTxService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION;

    private static final String LABEL = "检查记录";

    private final DormInspectionMapper inspectionMapper;

    private final DormRectificationTxService rectificationTxService;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormInspectionTxService(DormInspectionMapper inspectionMapper,
                                   DormRectificationTxService rectificationTxService,
                                   IDormBusinessHistoryService businessHistoryService,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard,
                                   BusinessNumberGenerator numberGenerator) {
        this.inspectionMapper = inspectionMapper;
        this.rectificationTxService = rectificationTxService;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormInspection inspection, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        inspection.setId(null);
        inspection.setInspectionNo(numberGenerator.next(DormInspectionConstants.NUMBER_INSPECTION, null));
        if (inspection.getStatus() == null) {
            inspection.setStatus(DormInspectionConstants.INSPECTION_STATUS_DRAFT);
        }
        if (inspection.getInspectionResult() == null) {
            inspection.setInspectionResult(DormInspectionConstants.INSPECTION_RESULT_PENDING);
        }
        inspection.setTotalScore(null);
        inspection.setCreatedAt(now);
        inspection.setUpdatedAt(now);
        try {
            inspectionMapper.insert(inspection);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查记录编号已存在");
        }
        businessHistoryService.record(inspection.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                inspection.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormInspectionSupport.inspectionSnapshot(inspection), reason, operator.getOperatorId());
        auditTrail.logStatus(inspection.getCompanyId(), BIZ, inspection.getId(), StatusLog.DIM_BUSINESS,
                null, inspection.getStatus(), DormInspectionConstants.ACTION_CREATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, inspection.getId(),
                inspection.getCompanyId(), operator.getOperatorId());
        return inspection.getId();
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormInspection current, DormInspection patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = inspectionMapper.update(null, Wrappers.<DormInspection>lambdaUpdate()
                .set(DormInspection::getPlanId, patch.getPlanId())
                .set(DormInspection::getBuildingId, patch.getBuildingId())
                .set(DormInspection::getFloorId, patch.getFloorId())
                .set(DormInspection::getRoomId, patch.getRoomId())
                .set(DormInspection::getInspectionType, patch.getInspectionType())
                .set(DormInspection::getInspectionAt, patch.getInspectionAt())
                .set(DormInspection::getInspectorEmployeeId, patch.getInspectorEmployeeId())
                .set(DormInspection::getInspectedEmployeeId, patch.getInspectedEmployeeId())
                .set(DormInspection::getOverallRemark, patch.getOverallRemark())
                .set(DormInspection::getUpdatedAt, now)
                .eq(DormInspection::getId, current.getId())
                .eq(DormInspection::getCompanyId, current.getCompanyId())
                .eq(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionSupport.inspectionSnapshot(current),
                DormInspectionSupport.inspectionSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormInspectionConstants.ACTION_UPDATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成检查（DRAFT→COMPLETED，同事务自动生成整改任务）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormInspection current, DormInspection patch, List<DormInspectionResult> results,
                         String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = inspectionMapper.update(null, Wrappers.<DormInspection>lambdaUpdate()
                .set(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_COMPLETED)
                .set(DormInspection::getTotalScore, patch.getTotalScore())
                .set(DormInspection::getInspectionResult, patch.getInspectionResult())
                .set(DormInspection::getUpdatedAt, now)
                .eq(DormInspection::getId, current.getId())
                .eq(DormInspection::getCompanyId, current.getCompanyId())
                .eq(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormInspectionConstants.INSPECTION_STATUS_COMPLETED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_COMPLETE,
                DormInspectionSupport.inspectionSnapshot(current),
                DormInspectionSupport.inspectionSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                DormInspectionConstants.INSPECTION_STATUS_DRAFT,
                DormInspectionConstants.INSPECTION_STATUS_COMPLETED,
                DormInspectionConstants.ACTION_COMPLETE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        if (results != null) {
            for (DormInspectionResult result : results) {
                if (Integer.valueOf(DormInspectionConstants.FLAG_YES).equals(result.getRectificationRequired())) {
                    rectificationTxService.createFromInspection(current.getCompanyId(), patch, result, operator,
                            DormInspectionConstants.AUTO_RECTIFICATION_REASON);
                }
            }
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 复核（COMPLETED→VERIFIED）

    @Transactional(rollbackFor = Exception.class)
    public void verify(DormInspection current, DormInspection patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = inspectionMapper.update(null, Wrappers.<DormInspection>lambdaUpdate()
                .set(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_VERIFIED)
                .set(DormInspection::getVerifiedBy, patch.getVerifiedBy())
                .set(DormInspection::getVerifiedAt, patch.getVerifiedAt())
                .set(DormInspection::getUpdatedAt, now)
                .eq(DormInspection::getId, current.getId())
                .eq(DormInspection::getCompanyId, current.getCompanyId())
                .eq(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_COMPLETED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormInspectionConstants.INSPECTION_STATUS_VERIFIED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormInspectionSupport.inspectionSnapshot(current),
                DormInspectionSupport.inspectionSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormInspectionConstants.INSPECTION_STATUS_VERIFIED,
                DormInspectionConstants.ACTION_VERIFY, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消（DRAFT/COMPLETED→CANCELLED）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormInspection current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = inspectionMapper.update(null, Wrappers.<DormInspection>lambdaUpdate()
                .set(DormInspection::getStatus, DormInspectionConstants.INSPECTION_STATUS_CANCELLED)
                .set(DormInspection::getUpdatedAt, now)
                .eq(DormInspection::getId, current.getId())
                .eq(DormInspection::getCompanyId, current.getCompanyId())
                .eq(DormInspection::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormInspection patch = DormInspectionSupport.copyInspection(current);
        patch.setStatus(DormInspectionConstants.INSPECTION_STATUS_CANCELLED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormInspectionSupport.inspectionSnapshot(current),
                DormInspectionSupport.inspectionSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormInspectionConstants.INSPECTION_STATUS_CANCELLED,
                DormInspectionConstants.ACTION_CANCEL, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
