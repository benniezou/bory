package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 属性模板写事务：模板落库、状态审计与幂等键同事务；唯一键冲突与 CAS 失败整体回滚。
 */
@Service
public class ResourceAttributeTemplateTxService {

    static final String BIZ = ResourceAttributeConstants.BIZ_TEMPLATE;

    private static final String TEMPLATE_LABEL = "GAD办公资源属性模板";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceAttributeTemplateMapper templateMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceAttributeTemplateTxService(ResourceAttributeTemplateMapper templateMapper,
                                              AuditTrail auditTrail,
                                              IdempotencyGuard idempotencyGuard) {
        this.templateMapper = templateMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceAttributeTemplate template, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        try {
            templateMapper.insert(template);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("属性模板编码已存在");
        }
        if (template.getCompanyId() != null) {
            auditTrail.logStatus(template.getCompanyId(), BIZ, template.getId(), StatusLog.DIM_BUSINESS,
                    null, template.getStatus(), ResourceAttributeConstants.ACTION_CREATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, template.getId(),
                template.getCompanyId(), operator.getOperatorId());
        return template.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceAttributeTemplate current, ResourceAttributeTemplate patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = templateMapper.update(null, Wrappers.<ResourceAttributeTemplate>lambdaUpdate()
                .set(ResourceAttributeTemplate::getTemplateCode, patch.getTemplateCode())
                .set(ResourceAttributeTemplate::getTemplateName, patch.getTemplateName())
                .set(ResourceAttributeTemplate::getScopeType, patch.getScopeType())
                .set(ResourceAttributeTemplate::getCompanyId, patch.getCompanyId())
                .set(ResourceAttributeTemplate::getDescription, patch.getDescription())
                .set(ResourceAttributeTemplate::getVersionNo, patch.getVersionNo())
                .set(ResourceAttributeTemplate::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAttributeTemplate::getUpdatedAt, now)
                .eq(ResourceAttributeTemplate::getId, current.getId())
                .eq(ResourceAttributeTemplate::getVersionNo, current.getVersionNo())
                .eq(ResourceAttributeTemplate::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, TEMPLATE_LABEL);
        Long auditCompanyId = patch.getCompanyId() != null ? patch.getCompanyId() : current.getCompanyId();
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceAttributeConstants.ACTION_UPDATE,
                    operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), auditCompanyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, ResourceAttributeTemplate current, ResourceAttributeTemplate patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = templateMapper.update(null, Wrappers.<ResourceAttributeTemplate>lambdaUpdate()
                .set(ResourceAttributeTemplate::getStatus, patch.getStatus())
                .set(ResourceAttributeTemplate::getUpdatedBy, operator.getOperatorId())
                .set(ResourceAttributeTemplate::getUpdatedAt, now)
                .eq(ResourceAttributeTemplate::getId, current.getId())
                .eq(ResourceAttributeTemplate::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, TEMPLATE_LABEL);
        if (companyId != null) {
            auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), patch.getStatus(), actionCode, operator, truncate(reason));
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
