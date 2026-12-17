package com.bory.gad.affair.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.mapper.ServiceCategoryMapper;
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
 * 行政服务分类写事务。
 *
 * <p>分类新增/修改/启停、子树路径重算、状态日志与幂等键同事务落库；CAS 失败或唯一键冲突整体回滚。
 */
@Service
public class ServiceCategoryTxService {

    static final String BIZ = ServiceCatalogConstants.BIZ_CATEGORY;

    private static final String LABEL = "GAD行政服务分类";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ServiceCategoryMapper categoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ServiceCategoryTxService(ServiceCategoryMapper categoryMapper, AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ServiceCategory category, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        auditTrail.logStatus(category.getCompanyId(), BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                null, category.getStatus(), ServiceCatalogConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(),
                category.getCompanyId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ServiceCategory current, ServiceCategory patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ServiceCategory>lambdaUpdate()
                .set(ServiceCategory::getCategoryCode, patch.getCategoryCode())
                .set(ServiceCategory::getCategoryName, patch.getCategoryName())
                .set(ServiceCategory::getParentId, patch.getParentId())
                .set(ServiceCategory::getCategoryPath, patch.getCategoryPath())
                .set(ServiceCategory::getDescription, patch.getDescription())
                .set(ServiceCategory::getSortOrder, patch.getSortOrder())
                .set(ServiceCategory::getUpdatedAt, now)
                .eq(ServiceCategory::getId, current.getId())
                .eq(ServiceCategory::getCompanyId, companyId));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        String oldPath = current.getCategoryPath();
        String newPath = patch.getCategoryPath();
        if (oldPath != null && newPath != null && !oldPath.equals(newPath)) {
            List<ServiceCategory> descendants = categoryMapper.selectList(
                    Wrappers.<ServiceCategory>lambdaQuery()
                            .eq(ServiceCategory::getCompanyId, companyId)
                            .likeRight(ServiceCategory::getCategoryPath, oldPath + "/"));
            if (descendants != null) {
                for (ServiceCategory descendant : descendants) {
                    String path = descendant.getCategoryPath();
                    if (path == null || !path.startsWith(oldPath + "/")) {
                        continue;
                    }
                    int childRows = categoryMapper.update(null, Wrappers.<ServiceCategory>lambdaUpdate()
                            .set(ServiceCategory::getCategoryPath, newPath + path.substring(oldPath.length()))
                            .set(ServiceCategory::getUpdatedAt, now)
                            .eq(ServiceCategory::getId, descendant.getId())
                            .eq(ServiceCategory::getCompanyId, companyId));
                    OptimisticLockUtils.checkUpdated(childRows, LABEL);
                }
            }
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ServiceCatalogConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long companyId, ServiceCategory current, ServiceCategory patch, String actionCode,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = categoryMapper.update(patch, Wrappers.<ServiceCategory>lambdaUpdate()
                .eq(ServiceCategory::getId, current.getId())
                .eq(ServiceCategory::getCompanyId, companyId)
                .eq(ServiceCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    public ServiceCategory selectInCompany(Long companyId, Long id) {
        return categoryMapper.selectOne(Wrappers.<ServiceCategory>lambdaQuery()
                .eq(ServiceCategory::getId, id)
                .eq(ServiceCategory::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
