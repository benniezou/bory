package com.bory.gad.base.config.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.config.constants.ConfigConstants;
import com.bory.gad.base.config.domain.ServiceConfig;
import com.bory.gad.base.config.domain.ServiceConfigHistory;
import com.bory.gad.base.config.mapper.ServiceConfigHistoryMapper;
import com.bory.gad.base.config.mapper.ServiceConfigMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政服务配置写事务。
 *
 * <p>主档 CAS（versionNo 或 isEnabled）、历史版本、状态日志与幂等键同事务落库。
 */
@Service
public class ServiceConfigTxService {

    static final String BIZ = ConfigConstants.BIZ_TYPE;

    private static final String LABEL = "服务配置";

    /** gad_status_log.reason 为 VARCHAR(500)，变更原因超长时截断后落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ServiceConfigMapper configMapper;

    private final ServiceConfigHistoryMapper historyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ServiceConfigTxService(ServiceConfigMapper configMapper, ServiceConfigHistoryMapper historyMapper,
                                  AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.configMapper = configMapper;
        this.historyMapper = historyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ServiceConfig config, ServiceConfigHistory history, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (config.getVersionNo() == null) {
            config.setVersionNo(1);
        }
        if (config.getIsEnabled() == null) {
            config.setIsEnabled(1);
        }
        config.setCreatedBy(operator.getOperatorId());
        config.setCreatedAt(now);
        config.setUpdatedBy(operator.getOperatorId());
        config.setUpdatedAt(now);
        configMapper.insert(config);
        history.setCompanyId(config.getCompanyId());
        history.setConfigId(config.getId());
        if (history.getVersionNo() == null) {
            history.setVersionNo(config.getVersionNo());
        }
        if (history.getOperatorId() == null) {
            history.setOperatorId(operator.getOperatorId());
        }
        if (history.getOperatedAt() == null) {
            history.setOperatedAt(now);
        }
        history.setCreatedAt(now);
        historyMapper.insert(history);
        auditTrail.logStatus(config.getCompanyId(), BIZ, config.getId(), StatusLog.DIM_BUSINESS,
                null, statusOf(config.getIsEnabled()), ConfigConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, config.getId(),
                config.getCompanyId(), operator.getOperatorId());
        return config.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, ServiceConfig current, ServiceConfig patch,
                       ServiceConfigHistory history, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = configMapper.update(patch, Wrappers.<ServiceConfig>lambdaUpdate()
                .eq(ServiceConfig::getId, current.getId())
                .eq(ServiceConfig::getCompanyId, companyId)
                .eq(ServiceConfig::getVersionNo, current.getVersionNo()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        history.setCompanyId(companyId);
        history.setConfigId(current.getId());
        if (history.getChangeReason() == null) {
            history.setChangeReason("");
        }
        history.setCreatedAt(now);
        historyMapper.insert(history);
        String status = statusOf(current.getIsEnabled());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                status, status, ConfigConstants.ACTION_UPDATE, operator,
                truncate(history.getChangeReason()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long companyId, ServiceConfig current, ServiceConfig patch, String actionCode,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = configMapper.update(patch, Wrappers.<ServiceConfig>lambdaUpdate()
                .eq(ServiceConfig::getId, current.getId())
                .eq(ServiceConfig::getCompanyId, companyId)
                .eq(ServiceConfig::getIsEnabled, current.getIsEnabled()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                statusOf(current.getIsEnabled()), statusOf(patch.getIsEnabled()), actionCode,
                operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    public ServiceConfig selectInCompany(Long companyId, Long id) {
        return configMapper.selectOne(Wrappers.<ServiceConfig>lambdaQuery()
                .eq(ServiceConfig::getId, id)
                .eq(ServiceConfig::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String statusOf(Integer isEnabled) {
        return isEnabled != null && isEnabled == 1
                ? ConfigConstants.STATUS_ENABLED : ConfigConstants.STATUS_DISABLED;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
