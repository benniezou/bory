package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormCommonAreaUsage;
import com.bory.gad.dorm.daily.mapper.DormCommonAreaUsageMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍公共区域使用记录写事务：统一落库、CAS 条件更新、
 * 状态审计日志（业务类型 GAD_DORM_COMMON_AREA）与幂等记录。
 *
 * <p>本表在 gad_business_history 枚举中无对应业务类型，仅写 gad_status_log 审计，不写业务历史快照。
 */
@Service
public class DormCommonAreaUsageTxService {

    private static final String BIZ = DormDailyConstants.BIZ_COMMON_AREA;

    private static final String LABEL = "公共区域使用记录";

    private final DormCommonAreaUsageMapper usageMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormCommonAreaUsageTxService(DormCommonAreaUsageMapper usageMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard,
                                        BusinessNumberGenerator numberGenerator) {
        this.usageMapper = usageMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建（→ SUBMITTED）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormCommonAreaUsage usage, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        usage.setId(null);
        usage.setUsageNo(numberGenerator.next(DormDailyConstants.NUMBER_COMMON_AREA, null));
        usage.setStatus(DormDailyConstants.AREA_STATUS_SUBMITTED);
        usage.setConfirmedBy(null);
        usage.setConfirmedAt(null);
        usage.setActualStartAt(null);
        usage.setActualEndAt(null);
        usage.setCreatedAt(now);
        usage.setUpdatedAt(now);
        try {
            usageMapper.insert(usage);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("公共区域使用编号已存在");
        }
        auditTrail.logStatus(usage.getCompanyId(), BIZ, usage.getId(), StatusLog.DIM_BUSINESS,
                null, DormDailyConstants.AREA_STATUS_SUBMITTED, DormDailyConstants.ACTION_CREATE,
                operator, DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, usage.getId(),
                usage.getCompanyId(), operator.getOperatorId());
        return usage.getId();
    }

    // ------------------------------------------------------------ 编辑基础信息（仅 SUBMITTED）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormCommonAreaUsage current, DormCommonAreaUsage patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = usageMapper.update(null, Wrappers.<DormCommonAreaUsage>lambdaUpdate()
                .set(DormCommonAreaUsage::getBuildingId, patch.getBuildingId())
                .set(DormCommonAreaUsage::getLocationId, patch.getLocationId())
                .set(DormCommonAreaUsage::getAreaName, patch.getAreaName())
                .set(DormCommonAreaUsage::getApplicantEmployeeId, patch.getApplicantEmployeeId())
                .set(DormCommonAreaUsage::getPlannedStartAt, patch.getPlannedStartAt())
                .set(DormCommonAreaUsage::getPlannedEndAt, patch.getPlannedEndAt())
                .set(DormCommonAreaUsage::getUsagePurpose, patch.getUsagePurpose())
                .set(DormCommonAreaUsage::getRemark, patch.getRemark())
                .set(DormCommonAreaUsage::getUpdatedAt, now)
                .eq(DormCommonAreaUsage::getId, current.getId())
                .eq(DormCommonAreaUsage::getCompanyId, current.getCompanyId())
                .eq(DormCommonAreaUsage::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormDailyConstants.ACTION_UPDATE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（SUBMITTED→CONFIRMED）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormCommonAreaUsage current, DormCommonAreaUsage patch, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = usageMapper.update(null, Wrappers.<DormCommonAreaUsage>lambdaUpdate()
                .set(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_CONFIRMED)
                .set(DormCommonAreaUsage::getConfirmedBy, patch.getConfirmedBy())
                .set(DormCommonAreaUsage::getConfirmedAt, patch.getConfirmedAt())
                .set(DormCommonAreaUsage::getUpdatedAt, now)
                .eq(DormCommonAreaUsage::getId, current.getId())
                .eq(DormCommonAreaUsage::getCompanyId, current.getCompanyId())
                .eq(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.AREA_STATUS_CONFIRMED,
                DormDailyConstants.ACTION_CONFIRM, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 拒绝（SUBMITTED/CONFIRMED→REJECTED）

    @Transactional(rollbackFor = Exception.class)
    public void reject(DormCommonAreaUsage current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        transit(current, DormDailyConstants.AREA_STATUS_REJECTED, DormDailyConstants.ACTION_REJECT,
                reason, operator, idempotencyKey, fingerprint);
    }

    // ------------------------------------------------------------ 取消（SUBMITTED/CONFIRMED→CANCELLED）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormCommonAreaUsage current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        transit(current, DormDailyConstants.AREA_STATUS_CANCELLED, DormDailyConstants.ACTION_CANCEL,
                reason, operator, idempotencyKey, fingerprint);
    }

    // ------------------------------------------------------------ 开始使用（CONFIRMED→IN_USE）

    @Transactional(rollbackFor = Exception.class)
    public void start(DormCommonAreaUsage current, DormCommonAreaUsage patch, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = usageMapper.update(null, Wrappers.<DormCommonAreaUsage>lambdaUpdate()
                .set(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_IN_USE)
                .set(DormCommonAreaUsage::getActualStartAt, patch.getActualStartAt())
                .set(DormCommonAreaUsage::getUpdatedAt, now)
                .eq(DormCommonAreaUsage::getId, current.getId())
                .eq(DormCommonAreaUsage::getCompanyId, current.getCompanyId())
                .eq(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.AREA_STATUS_IN_USE,
                DormDailyConstants.ACTION_START, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成使用（IN_USE→COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormCommonAreaUsage current, DormCommonAreaUsage patch, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = usageMapper.update(null, Wrappers.<DormCommonAreaUsage>lambdaUpdate()
                .set(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_COMPLETED)
                .set(DormCommonAreaUsage::getActualEndAt, patch.getActualEndAt())
                .set(DormCommonAreaUsage::getUpdatedAt, now)
                .eq(DormCommonAreaUsage::getId, current.getId())
                .eq(DormCommonAreaUsage::getCompanyId, current.getCompanyId())
                .eq(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_STATUS_IN_USE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.AREA_STATUS_COMPLETED,
                DormDailyConstants.ACTION_COMPLETE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 通用状态流转（REJECTED/CANCELLED）

    private void transit(DormCommonAreaUsage current, String toStatus, String actionCode, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = usageMapper.update(null, Wrappers.<DormCommonAreaUsage>lambdaUpdate()
                .set(DormCommonAreaUsage::getStatus, toStatus)
                .set(DormCommonAreaUsage::getUpdatedAt, now)
                .eq(DormCommonAreaUsage::getId, current.getId())
                .eq(DormCommonAreaUsage::getCompanyId, current.getCompanyId())
                .eq(DormCommonAreaUsage::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), toStatus, actionCode, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
