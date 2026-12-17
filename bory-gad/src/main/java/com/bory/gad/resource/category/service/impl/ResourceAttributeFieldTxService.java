package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeField;
import com.bory.gad.resource.category.mapper.ResourceAttributeFieldMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 属性字段写事务：字段落库、状态审计与幂等键同事务；唯一键冲突与 CAS 失败整体回滚。
 */
@Service
public class ResourceAttributeFieldTxService {

    static final String BIZ = ResourceAttributeConstants.BIZ_FIELD;

    private static final String FIELD_LABEL = "GAD办公资源属性字段";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceAttributeFieldMapper fieldMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceAttributeFieldTxService(ResourceAttributeFieldMapper fieldMapper,
                                           AuditTrail auditTrail,
                                           IdempotencyGuard idempotencyGuard) {
        this.fieldMapper = fieldMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long companyId, ResourceAttributeField field, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        field.setCreatedAt(now);
        field.setUpdatedAt(now);
        try {
            fieldMapper.insert(field);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("属性编码已存在");
        }
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, field.getId(), StatusLog.DIM_BUSINESS,
                    null, field.getStatus(), ResourceAttributeConstants.ACTION_CREATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, field.getId(), companyId,
                operator.getOperatorId());
        return field.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ResourceAttributeField current, ResourceAttributeField patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = fieldMapper.update(null, Wrappers.<ResourceAttributeField>lambdaUpdate()
                .set(ResourceAttributeField::getFieldCode, patch.getFieldCode())
                .set(ResourceAttributeField::getFieldName, patch.getFieldName())
                .set(ResourceAttributeField::getFieldType, patch.getFieldType())
                .set(ResourceAttributeField::getUnitCode, patch.getUnitCode())
                .set(ResourceAttributeField::getOptionConfig, patch.getOptionConfig())
                .set(ResourceAttributeField::getValidationConfig, patch.getValidationConfig())
                .set(ResourceAttributeField::getDefaultValue, patch.getDefaultValue())
                .set(ResourceAttributeField::getIsRequired, patch.getIsRequired())
                .set(ResourceAttributeField::getIsSearchable, patch.getIsSearchable())
                .set(ResourceAttributeField::getIsVisible, patch.getIsVisible())
                .set(ResourceAttributeField::getSortOrder, patch.getSortOrder())
                .set(ResourceAttributeField::getUpdatedAt, now)
                .eq(ResourceAttributeField::getId, current.getId())
                .eq(ResourceAttributeField::getTemplateId, current.getTemplateId())
                .eq(ResourceAttributeField::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, FIELD_LABEL);
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceAttributeConstants.ACTION_UPDATE,
                    operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, ResourceAttributeField current, ResourceAttributeField patch,
                           String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = fieldMapper.update(null, Wrappers.<ResourceAttributeField>lambdaUpdate()
                .set(ResourceAttributeField::getStatus, patch.getStatus())
                .set(ResourceAttributeField::getUpdatedAt, now)
                .eq(ResourceAttributeField::getId, current.getId())
                .eq(ResourceAttributeField::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, FIELD_LABEL);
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
