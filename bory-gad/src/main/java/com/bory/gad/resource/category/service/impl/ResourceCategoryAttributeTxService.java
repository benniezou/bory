package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceCategoryAttribute;
import com.bory.gad.resource.category.mapper.ResourceCategoryAttributeMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 分类专属属性写事务：属性落库、版本推进、状态审计与幂等键同事务。
 */
@Service
public class ResourceCategoryAttributeTxService {

    static final String BIZ = ResourceAttributeConstants.BIZ_CATEGORY_ATTRIBUTE;

    private static final String ATTRIBUTE_LABEL = "GAD资源分类专属属性";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceCategoryAttributeMapper attributeMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceCategoryAttributeTxService(ResourceCategoryAttributeMapper attributeMapper,
                                              AuditTrail auditTrail,
                                              IdempotencyGuard idempotencyGuard) {
        this.attributeMapper = attributeMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long companyId, ResourceCategoryAttribute attribute, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        attribute.setCreatedAt(now);
        attribute.setUpdatedAt(now);
        try {
            attributeMapper.insert(attribute);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该分类下属性编码已存在");
        }
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, attribute.getId(), StatusLog.DIM_BUSINESS,
                    null, attribute.getStatus(), ResourceAttributeConstants.ACTION_CREATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, attribute.getId(), companyId,
                operator.getOperatorId());
        return attribute.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ResourceCategoryAttribute current, ResourceCategoryAttribute patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = attributeMapper.update(null, Wrappers.<ResourceCategoryAttribute>lambdaUpdate()
                .set(ResourceCategoryAttribute::getFieldCode, patch.getFieldCode())
                .set(ResourceCategoryAttribute::getFieldName, patch.getFieldName())
                .set(ResourceCategoryAttribute::getFieldType, patch.getFieldType())
                .set(ResourceCategoryAttribute::getIsRequired, patch.getIsRequired())
                .set(ResourceCategoryAttribute::getIsVisible, patch.getIsVisible())
                .set(ResourceCategoryAttribute::getValidationConfig, patch.getValidationConfig())
                .set(ResourceCategoryAttribute::getDefaultValue, patch.getDefaultValue())
                .set(ResourceCategoryAttribute::getPriorityLevel, patch.getPriorityLevel())
                .set(ResourceCategoryAttribute::getVersionNo, patch.getVersionNo())
                .set(ResourceCategoryAttribute::getUpdatedAt, now)
                .eq(ResourceCategoryAttribute::getId, current.getId())
                .eq(ResourceCategoryAttribute::getVersionNo, current.getVersionNo())
                .eq(ResourceCategoryAttribute::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, ATTRIBUTE_LABEL);
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceAttributeConstants.ACTION_UPDATE,
                    operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, ResourceCategoryAttribute current, ResourceCategoryAttribute patch,
                           String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = attributeMapper.update(null, Wrappers.<ResourceCategoryAttribute>lambdaUpdate()
                .set(ResourceCategoryAttribute::getStatus, patch.getStatus())
                .set(ResourceCategoryAttribute::getUpdatedAt, now)
                .eq(ResourceCategoryAttribute::getId, current.getId())
                .eq(ResourceCategoryAttribute::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, ATTRIBUTE_LABEL);
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), patch.getStatus(), ResourceAttributeConstants.ACTION_STATUS,
                    operator, truncate(reason));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
