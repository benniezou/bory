package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryLifecycle;
import com.bory.gad.resource.category.domain.ResourceCategoryVersion;
import com.bory.gad.resource.category.mapper.ResourceCategoryLifecycleMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 办公资源分类写事务：分类主档、版本快照、生命周期记录、状态审计与幂等键同事务；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceCategoryTxService {

    static final String BIZ = ResourceCategoryConstants.BIZ_CATEGORY;

    private static final String CATEGORY_LABEL = "GAD办公资源分类";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceCategoryMapper categoryMapper;

    private final ResourceCategoryVersionMapper versionMapper;

    private final ResourceCategoryLifecycleMapper lifecycleMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceCategoryTxService(ResourceCategoryMapper categoryMapper,
                                     ResourceCategoryVersionMapper versionMapper,
                                     ResourceCategoryLifecycleMapper lifecycleMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.versionMapper = versionMapper;
        this.lifecycleMapper = lifecycleMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceCategory category, ResourceCategoryVersion version,
                       ResourceCategoryLifecycle lifecycle, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        insertVersion(version, category.getId(), category.getVersionNo(), operator, now);
        insertLifecycle(lifecycle, category.getId(), category.getVersionNo(), operator, now);
        if (category.getCompanyId() != null) {
            auditTrail.logStatus(category.getCompanyId(), BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                    lifecycle.getBeforeStatus(), lifecycle.getAfterStatus(), lifecycle.getActionType(),
                    operator, truncate(lifecycle.getActionReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(),
                category.getCompanyId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceCategory current, ResourceCategory patch, ResourceCategoryVersion version,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ResourceCategory>lambdaUpdate()
                .set(ResourceCategory::getParentId, patch.getParentId())
                .set(ResourceCategory::getCategoryCode, patch.getCategoryCode())
                .set(ResourceCategory::getCategoryName, patch.getCategoryName())
                .set(ResourceCategory::getCategoryLevel, patch.getCategoryLevel())
                .set(ResourceCategory::getCategoryPath, patch.getCategoryPath())
                .set(ResourceCategory::getManagementModes, patch.getManagementModes())
                .set(ResourceCategory::getDefaultMode, patch.getDefaultMode())
                .set(ResourceCategory::getDescription, patch.getDescription())
                .set(ResourceCategory::getScopeType, patch.getScopeType())
                .set(ResourceCategory::getCompanyId, patch.getCompanyId())
                .set(ResourceCategory::getVersionNo, patch.getVersionNo())
                .set(ResourceCategory::getSortOrder, patch.getSortOrder())
                .set(ResourceCategory::getUpdatedBy, operator.getOperatorId())
                .set(ResourceCategory::getUpdatedAt, now)
                .eq(ResourceCategory::getId, current.getId())
                .eq(ResourceCategory::getVersionNo, current.getVersionNo())
                .eq(ResourceCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        insertVersion(version, current.getId(), patch.getVersionNo(), operator, now);
        Long auditCompanyId = patch.getCompanyId() != null ? patch.getCompanyId() : current.getCompanyId();
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceCategoryConstants.ACTION_UPDATE,
                    operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), auditCompanyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ResourceCategory current, ResourceCategory patch, ResourceCategoryVersion version,
                           ResourceCategoryLifecycle lifecycle, String actionCode,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ResourceCategory>lambdaUpdate()
                .set(ResourceCategory::getStatus, patch.getStatus())
                .set(ResourceCategory::getVersionNo, patch.getVersionNo())
                .set(ResourceCategory::getUpdatedBy, operator.getOperatorId())
                .set(ResourceCategory::getUpdatedAt, now)
                .eq(ResourceCategory::getId, current.getId())
                .eq(ResourceCategory::getVersionNo, current.getVersionNo())
                .eq(ResourceCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        insertVersion(version, current.getId(), patch.getVersionNo(), operator, now);
        insertLifecycle(lifecycle, current.getId(), patch.getVersionNo(), operator, now);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), patch.getStatus(), actionCode, operator,
                    truncate(lifecycle.getActionReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void rollback(ResourceCategory current, ResourceCategory patch, ResourceCategoryVersion version,
                         ResourceCategoryLifecycle lifecycle, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ResourceCategory>lambdaUpdate()
                .set(ResourceCategory::getCategoryName, patch.getCategoryName())
                .set(ResourceCategory::getManagementModes, patch.getManagementModes())
                .set(ResourceCategory::getDefaultMode, patch.getDefaultMode())
                .set(ResourceCategory::getDescription, patch.getDescription())
                .set(ResourceCategory::getScopeType, patch.getScopeType())
                .set(ResourceCategory::getCompanyId, patch.getCompanyId())
                .set(ResourceCategory::getSortOrder, patch.getSortOrder())
                .set(ResourceCategory::getVersionNo, patch.getVersionNo())
                .set(ResourceCategory::getUpdatedBy, operator.getOperatorId())
                .set(ResourceCategory::getUpdatedAt, now)
                .eq(ResourceCategory::getId, current.getId())
                .eq(ResourceCategory::getVersionNo, current.getVersionNo())
                .eq(ResourceCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        insertVersion(version, current.getId(), patch.getVersionNo(), operator, now);
        insertLifecycle(lifecycle, current.getId(), patch.getVersionNo(), operator, now);
        Long auditCompanyId = patch.getCompanyId() != null ? patch.getCompanyId() : current.getCompanyId();
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceCategoryConstants.ACTION_ROLLBACK,
                    operator, truncate(lifecycle.getActionReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), auditCompanyId,
                operator.getOperatorId());
    }

    private void insertVersion(ResourceCategoryVersion version, Long categoryId, Integer versionNo,
                               OperatorContext operator, LocalDateTime now) {
        version.setId(null);
        version.setCategoryId(categoryId);
        version.setVersionNo(versionNo);
        version.setOperatorId(operator.getOperatorId());
        version.setOperatedAt(now);
        version.setCreatedAt(now);
        versionMapper.insert(version);
    }

    private void insertLifecycle(ResourceCategoryLifecycle lifecycle, Long categoryId, Integer versionNo,
                                 OperatorContext operator, LocalDateTime now) {
        lifecycle.setId(null);
        lifecycle.setCategoryId(categoryId);
        lifecycle.setVersionNo(versionNo);
        lifecycle.setOperatorId(operator.getOperatorId());
        lifecycle.setCreatedAt(now);
        if (lifecycle.getReviewerId() != null && lifecycle.getReviewedAt() == null) {
            lifecycle.setReviewedAt(now);
        }
        lifecycleMapper.insert(lifecycle);
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
