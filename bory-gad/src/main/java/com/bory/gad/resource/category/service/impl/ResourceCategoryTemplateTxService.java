package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceCategoryTemplate;
import com.bory.gad.resource.category.mapper.ResourceCategoryTemplateMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 分类模板绑定写事务：绑定落库、状态审计与幂等键同事务；唯一键冲突与并发变更整体回滚。
 */
@Service
public class ResourceCategoryTemplateTxService {

    static final String BIZ = ResourceAttributeConstants.BIZ_CATEGORY_TEMPLATE;

    private static final String BINDING_LABEL = "GAD资源分类属性模板绑定";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceCategoryTemplateMapper bindingMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceCategoryTemplateTxService(ResourceCategoryTemplateMapper bindingMapper,
                                             AuditTrail auditTrail,
                                             IdempotencyGuard idempotencyGuard) {
        this.bindingMapper = bindingMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Long companyId, ResourceCategoryTemplate binding, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        binding.setCreatedAt(now);
        try {
            bindingMapper.insert(binding);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该分类已绑定该属性模板");
        }
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, binding.getId(), StatusLog.DIM_BUSINESS,
                    null, binding.getStatus(), ResourceAttributeConstants.ACTION_CREATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, binding.getId(), companyId,
                operator.getOperatorId());
        return binding.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ResourceCategoryTemplate current, ResourceCategoryTemplate patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = bindingMapper.update(null, Wrappers.<ResourceCategoryTemplate>lambdaUpdate()
                .set(ResourceCategoryTemplate::getCategoryId, patch.getCategoryId())
                .set(ResourceCategoryTemplate::getTemplateId, patch.getTemplateId())
                .set(ResourceCategoryTemplate::getBindingScope, patch.getBindingScope())
                .set(ResourceCategoryTemplate::getSortOrder, patch.getSortOrder())
                .set(ResourceCategoryTemplate::getEffectiveFrom, patch.getEffectiveFrom())
                .set(ResourceCategoryTemplate::getEffectiveTo, patch.getEffectiveTo())
                .eq(ResourceCategoryTemplate::getId, current.getId())
                .eq(ResourceCategoryTemplate::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BINDING_LABEL);
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceAttributeConstants.ACTION_UPDATE,
                    operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, ResourceCategoryTemplate current, ResourceCategoryTemplate patch,
                           String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = bindingMapper.update(null, Wrappers.<ResourceCategoryTemplate>lambdaUpdate()
                .set(ResourceCategoryTemplate::getStatus, patch.getStatus())
                .eq(ResourceCategoryTemplate::getId, current.getId())
                .eq(ResourceCategoryTemplate::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, BINDING_LABEL);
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
