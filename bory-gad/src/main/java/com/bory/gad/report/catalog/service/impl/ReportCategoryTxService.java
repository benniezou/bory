package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.mapper.ReportCategoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表分类写事务：分类主档、状态审计与幂等键同事务；
 * 状态变更统一记录状态审计。
 */
@Service
public class ReportCategoryTxService {

    static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_CATEGORY;

    private static final String CATEGORY_LABEL = "报表分类";

    private final ReportCategoryMapper categoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportCategoryTxService(ReportCategoryMapper categoryMapper,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportCategory category, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setCreatedBy(operator.getOperatorId());
        category.setCreatedAt(now);
        category.setUpdatedBy(operator.getOperatorId());
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        auditTrail.logStatus( BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                null, category.getStatus(), ReportCatalogConstants.ACTION_CREATE, operator,
                ReportCatalogSupport.truncate(reason,
                        ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportCategory current, ReportCategory patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ReportCategory>lambdaUpdate()
                .set(ReportCategory::getParentId, patch.getParentId())
                .set(ReportCategory::getCategoryCode, patch.getCategoryCode())
                .set(ReportCategory::getCategoryName, patch.getCategoryName())
                .set(ReportCategory::getCategoryLevel, patch.getCategoryLevel())
                .set(ReportCategory::getCategoryPath, patch.getCategoryPath())
                .set(ReportCategory::getSortOrder, patch.getSortOrder())
                .set(ReportCategory::getRemark, patch.getRemark())
                .set(ReportCategory::getUpdatedBy, operator.getOperatorId())
                .set(ReportCategory::getUpdatedAt, now)
                .eq(ReportCategory::getId, current.getId())
                .eq(ReportCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        auditTrail.logStatus( BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ReportCatalogConstants.ACTION_UPDATE,
                operator, ReportCatalogSupport.truncate(reason,
                        ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ReportCategory current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ReportCategory>lambdaUpdate()
                .set(ReportCategory::getStatus, targetStatus)
                .set(ReportCategory::getUpdatedBy, operator.getOperatorId())
                .set(ReportCategory::getUpdatedAt, now)
                .eq(ReportCategory::getId, current.getId())
                .eq(ReportCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        auditTrail.logStatus( BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, ReportCatalogConstants.ACTION_STATUS, operator,
                ReportCatalogSupport.truncate(reason,
                        ReportCatalogConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), operator.getOperatorId());
    }
}
