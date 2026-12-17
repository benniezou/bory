package com.bory.gad.vehicle.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.operation.constants.VehicleApplicationConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationReviewMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公务用车申请写事务（gad_vehicle_application / gad_vehicle_application_review）。
 *
 * <p>主档状态 CAS、审核记录落库（(application_id, review_level) 唯一）、状态留痕与幂等键同事务；
 * 另向派车单提供同事务联动入口：确认派车 APPROVED → DISPATCHED（markDispatched）、
 * 派车完成 DISPATCHED → COMPLETED（completeDispatchedIfAny）、撤销已确认派车 DISPATCHED → APPROVED（revertDispatched）。
 */
@Service
public class VehicleApplicationTxService {

    static final String BIZ = VehicleApplicationConstants.BIZ_APPLICATION;

    private static final String LABEL = "GAD用车申请";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleApplicationMapper applicationMapper;

    private final VehicleApplicationReviewMapper reviewMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleApplicationTxService(VehicleApplicationMapper applicationMapper,
                                       VehicleApplicationReviewMapper reviewMapper,
                                       AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.applicationMapper = applicationMapper;
        this.reviewMapper = reviewMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleApplication application, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        try {
            applicationMapper.insert(application);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("用车申请编号已存在");
        }
        auditTrail.logStatus(application.getCompanyId(), BIZ, application.getId(), StatusLog.DIM_BUSINESS,
                null, application.getApplicationStatus(), VehicleApplicationConstants.ACTION_CREATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, application.getId(),
                application.getCompanyId(), operator.getOperatorId());
        return application.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, VehicleApplication current, VehicleApplication patch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getSiteId, patch.getSiteId())
                .set(VehicleApplication::getDepartmentId, patch.getDepartmentId())
                .set(VehicleApplication::getDepartmentName, patch.getDepartmentName())
                .set(VehicleApplication::getContactMobile, patch.getContactMobile())
                .set(VehicleApplication::getApplicationType, patch.getApplicationType())
                .set(VehicleApplication::getTravelPurpose, patch.getTravelPurpose())
                .set(VehicleApplication::getPassengerCount, patch.getPassengerCount())
                .set(VehicleApplication::getDepartureLocationId, patch.getDepartureLocationId())
                .set(VehicleApplication::getDepartureAddress, patch.getDepartureAddress())
                .set(VehicleApplication::getDestinationLocationId, patch.getDestinationLocationId())
                .set(VehicleApplication::getDestinationAddress, patch.getDestinationAddress())
                .set(VehicleApplication::getPlannedDepartureAt, patch.getPlannedDepartureAt())
                .set(VehicleApplication::getPlannedReturnAt, patch.getPlannedReturnAt())
                .set(VehicleApplication::getVehicleCategoryId, patch.getVehicleCategoryId())
                .set(VehicleApplication::getRemark, patch.getRemark())
                .set(VehicleApplication::getUpdatedBy, patch.getUpdatedBy())
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, current.getId())
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getApplicationStatus(), current.getApplicationStatus(),
                VehicleApplicationConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleApplication patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        var wrapper = Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getApplicationStatus, patch.getApplicationStatus())
                .set(patch.getSubmittedAt() != null, VehicleApplication::getSubmittedAt, patch.getSubmittedAt())
                .set(patch.getReviewResult() != null, VehicleApplication::getReviewResult, patch.getReviewResult())
                .set(patch.getReviewComment() != null, VehicleApplication::getReviewComment, patch.getReviewComment())
                .set(patch.getReviewLevel() != null, VehicleApplication::getReviewLevel, patch.getReviewLevel())
                .set(patch.getReviewedBy() != null, VehicleApplication::getReviewedBy, patch.getReviewedBy())
                .set(patch.getReviewedAt() != null, VehicleApplication::getReviewedAt, patch.getReviewedAt())
                .set(VehicleApplication::getUpdatedBy, patch.getUpdatedBy())
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, id)
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(VehicleApplication::getApplicationStatus, fromStatus);
        int rows = applicationMapper.update(null, wrapper);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getApplicationStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 审核：主档状态从 SUBMITTED/UNDER_REVIEW 经 CAS 推进，并同事务写入审核记录（review_level 逐级 +1）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long companyId, VehicleApplication current, VehicleApplication patch,
                       VehicleApplicationReview review, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getApplicationStatus, patch.getApplicationStatus())
                .set(VehicleApplication::getReviewLevel, patch.getReviewLevel())
                .set(VehicleApplication::getReviewResult, patch.getReviewResult())
                .set(VehicleApplication::getReviewComment, patch.getReviewComment())
                .set(VehicleApplication::getReviewedBy, patch.getReviewedBy())
                .set(VehicleApplication::getReviewedAt, patch.getReviewedAt())
                .set(VehicleApplication::getUpdatedBy, patch.getUpdatedBy())
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, current.getId())
                .eq(VehicleApplication::getCompanyId, companyId)
                .in(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.REVIEWABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        review.setCreatedAt(now);
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该审核级别的审核记录已存在");
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getApplicationStatus(), patch.getApplicationStatus(),
                VehicleApplicationConstants.ACTION_REVIEW, operator, truncate(patch.getReviewComment()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 派车确认联动：用车申请 APPROVED → DISPATCHED，并回写指派的车辆与驾驶员。
     */
    @Transactional(rollbackFor = Exception.class)
    public void markDispatched(Long companyId, Long applicationId, Long vehicleId, Long driverId, Long operatorId) {
        VehicleApplication current = selectInCompany(companyId, applicationId);
        if (current == null) {
            throw new ServiceException("关联用车申请不存在或无权访问");
        }
        if (!VehicleApplicationConstants.STATUS_APPROVED.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅已通过的用车申请可派车，当前状态：" + current.getApplicationStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getAssignedVehicleId, vehicleId)
                .set(VehicleApplication::getAssignedDriverId, driverId)
                .set(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_DISPATCHED)
                .set(VehicleApplication::getUpdatedBy, operatorId)
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, applicationId)
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_APPROVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, applicationId, StatusLog.DIM_BUSINESS,
                VehicleApplicationConstants.STATUS_APPROVED, VehicleApplicationConstants.STATUS_DISPATCHED,
                VehicleApplicationConstants.ACTION_DISPATCH, OperatorContext.current(), null);
    }

    /**
     * 派车完成联动：已派车状态（DISPATCHED）的用车申请同事务推进为 COMPLETED；未派车则跳过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void completeDispatchedIfAny(Long companyId, Long applicationId) {
        if (companyId == null || applicationId == null) {
            return;
        }
        VehicleApplication current = selectInCompany(companyId, applicationId);
        if (current == null
                || !VehicleApplicationConstants.STATUS_DISPATCHED.equals(current.getApplicationStatus())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_COMPLETED)
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, applicationId)
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_DISPATCHED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, applicationId, StatusLog.DIM_BUSINESS,
                VehicleApplicationConstants.STATUS_DISPATCHED, VehicleApplicationConstants.STATUS_COMPLETED,
                VehicleApplicationConstants.ACTION_COMPLETE, OperatorContext.current(), null);
    }

    /**
     * 撤销已确认派车联动：用车申请 DISPATCHED → APPROVED，并清空指派的车辆与驾驶员。
     */
    @Transactional(rollbackFor = Exception.class)
    public void revertDispatched(Long companyId, Long applicationId) {
        if (companyId == null || applicationId == null) {
            return;
        }
        VehicleApplication current = selectInCompany(companyId, applicationId);
        if (current == null) {
            throw new ServiceException("关联用车申请不存在或无权访问");
        }
        if (!VehicleApplicationConstants.STATUS_DISPATCHED.equals(current.getApplicationStatus())) {
            throw new ServiceException("关联用车申请当前状态不可撤销派车，当前状态：" + current.getApplicationStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<VehicleApplication>lambdaUpdate()
                .set(VehicleApplication::getAssignedVehicleId, null)
                .set(VehicleApplication::getAssignedDriverId, null)
                .set(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_APPROVED)
                .set(VehicleApplication::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleApplication::getId, applicationId)
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(VehicleApplication::getApplicationStatus, VehicleApplicationConstants.STATUS_DISPATCHED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, applicationId, StatusLog.DIM_BUSINESS,
                VehicleApplicationConstants.STATUS_DISPATCHED, VehicleApplicationConstants.STATUS_APPROVED,
                VehicleApplicationConstants.ACTION_REVERT, OperatorContext.current(), "撤销派车释放车辆与驾驶员");
    }

    public IPage<VehicleApplication> selectPage(Page<VehicleApplication> page,
                                                LambdaQueryWrapper<VehicleApplication> wrapper) {
        return applicationMapper.selectPage(page, wrapper);
    }

    public VehicleApplication selectInCompany(Long companyId, Long id) {
        return applicationMapper.selectOne(Wrappers.<VehicleApplication>lambdaQuery()
                .eq(VehicleApplication::getId, id)
                .eq(VehicleApplication::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<VehicleApplicationReview> listReviews(Long applicationId) {
        return reviewMapper.selectList(Wrappers.<VehicleApplicationReview>lambdaQuery()
                .eq(VehicleApplicationReview::getApplicationId, applicationId)
                .orderByAsc(VehicleApplicationReview::getReviewLevel)
                .orderByAsc(VehicleApplicationReview::getId));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
