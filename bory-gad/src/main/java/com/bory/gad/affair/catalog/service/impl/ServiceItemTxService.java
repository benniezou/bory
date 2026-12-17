package com.bory.gad.affair.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.domain.ServiceItemRequirement;
import com.bory.gad.affair.catalog.mapper.ServiceItemMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemRequirementMapper;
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
 * 行政服务项目写事务。
 *
 * <p>项目新增/修改/启停与办理要求整体替换（先删后插）、状态日志、幂等键同事务落库。
 */
@Service
public class ServiceItemTxService {

    static final String BIZ = ServiceCatalogConstants.BIZ_ITEM;

    private static final String LABEL = "GAD行政服务项目";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ServiceItemMapper itemMapper;

    private final ServiceItemRequirementMapper requirementMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ServiceItemTxService(ServiceItemMapper itemMapper, ServiceItemRequirementMapper requirementMapper,
                                AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.itemMapper = itemMapper;
        this.requirementMapper = requirementMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ServiceItem item, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        item.setCreatedBy(operator.getOperatorId());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        try {
            itemMapper.insert(item);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("服务项目编码已存在");
        }
        auditTrail.logStatus(item.getCompanyId(), BIZ, item.getId(), StatusLog.DIM_BUSINESS,
                null, item.getStatus(), ServiceCatalogConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, item.getId(), item.getCompanyId(),
                operator.getOperatorId());
        return item.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ServiceItem current, ServiceItem patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows;
        try {
            rows = itemMapper.update(null, Wrappers.<ServiceItem>lambdaUpdate()
                    .set(ServiceItem::getServiceCode, patch.getServiceCode())
                    .set(ServiceItem::getServiceName, patch.getServiceName())
                    .set(ServiceItem::getCategoryId, patch.getCategoryId())
                    .set(ServiceItem::getServiceDescription, patch.getServiceDescription())
                    .set(ServiceItem::getServiceChannel, patch.getServiceChannel())
                    .set(ServiceItem::getHandlingDepartmentId, patch.getHandlingDepartmentId())
                    .set(ServiceItem::getDefaultHandlerId, patch.getDefaultHandlerId())
                    .set(ServiceItem::getExpectedHours, patch.getExpectedHours())
                    .set(ServiceItem::getRequireConfirmation, patch.getRequireConfirmation())
                    .set(ServiceItem::getRequireReview, patch.getRequireReview())
                    .set(ServiceItem::getSortOrder, patch.getSortOrder())
                    .set(ServiceItem::getRemark, patch.getRemark())
                    .set(ServiceItem::getUpdatedAt, now)
                    .eq(ServiceItem::getId, current.getId())
                    .eq(ServiceItem::getCompanyId, companyId));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("服务项目编码已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ServiceCatalogConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long companyId, ServiceItem current, ServiceItem patch, String actionCode, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = itemMapper.update(patch, Wrappers.<ServiceItem>lambdaUpdate()
                .eq(ServiceItem::getId, current.getId())
                .eq(ServiceItem::getCompanyId, companyId)
                .eq(ServiceItem::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceRequirements(Long companyId, ServiceItem item, List<ServiceItemRequirement> requirements,
                                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        requirementMapper.delete(Wrappers.<ServiceItemRequirement>lambdaQuery()
                .eq(ServiceItemRequirement::getServiceItemId, item.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (ServiceItemRequirement requirement : requirements) {
            requirement.setServiceItemId(item.getId());
            requirement.setCreatedAt(now);
            requirementMapper.insert(requirement);
        }
        auditTrail.logStatus(companyId, BIZ, item.getId(), StatusLog.DIM_BUSINESS,
                item.getStatus(), item.getStatus(), ServiceCatalogConstants.ACTION_REQUIREMENT_REPLACE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, item.getId(), companyId,
                operator.getOperatorId());
    }

    public ServiceItem selectInCompany(Long companyId, Long id) {
        return itemMapper.selectOne(Wrappers.<ServiceItem>lambdaQuery()
                .eq(ServiceItem::getId, id)
                .eq(ServiceItem::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
