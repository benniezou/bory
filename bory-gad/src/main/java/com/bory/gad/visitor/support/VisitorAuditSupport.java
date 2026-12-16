package com.bory.gad.visitor.support;

import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.visitor.domain.VisitorBusinessHistory;
import com.bory.gad.visitor.domain.VisitorDataAccessLog;
import com.bory.gad.visitor.mapper.VisitorBusinessHistoryMapper;
import com.bory.gad.visitor.mapper.VisitorDataAccessLogMapper;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 访客审计落笔：业务变更历史 + 敏感资料访问日志（均追加式）。
 */
@Component
public class VisitorAuditSupport {

    private final VisitorBusinessHistoryMapper businessHistoryMapper;

    private final VisitorDataAccessLogMapper dataAccessLogMapper;

    private final ObjectMapper objectMapper;

    public VisitorAuditSupport(VisitorBusinessHistoryMapper businessHistoryMapper,
                               VisitorDataAccessLogMapper dataAccessLogMapper,
                               ObjectMapper objectMapper) {
        this.businessHistoryMapper = businessHistoryMapper;
        this.dataAccessLogMapper = dataAccessLogMapper;
        this.objectMapper = objectMapper;
    }

    public String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("访客审计快照序列化失败", e);
        }
    }

    public void logBusiness(Long companyId, String businessType, Long businessId, String changeType,
                            Object beforeSnapshot, Object afterSnapshot, String changeReason,
                            OperatorContext operator) {
        VisitorBusinessHistory history = new VisitorBusinessHistory();
        history.setCompanyId(companyId);
        history.setBusinessType(businessType);
        history.setBusinessId(businessId);
        history.setChangeType(changeType);
        history.setBeforeSnapshot(toJson(beforeSnapshot));
        history.setAfterSnapshot(afterSnapshot == null ? "{}" : toJson(afterSnapshot));
        history.setChangeReason(changeReason);
        history.setOperatorId(operator.getOperatorId());
        LocalDateTime now = LocalDateTime.now();
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        businessHistoryMapper.insert(history);
    }

    /** 敏感数据被查看/导出/下载/修改时逐次落审计（05.1 D14）。 */
    public void logDataAccess(Long companyId, Long visitorId, String dataType, String accessAction,
                              String accessReason, OperatorContext operator) {
        VisitorDataAccessLog log = new VisitorDataAccessLog();
        log.setCompanyId(companyId);
        log.setVisitorId(visitorId);
        log.setDataType(dataType);
        log.setAccessAction(accessAction);
        log.setAccessReason(accessReason);
        log.setOperatorId(operator.getOperatorId());
        log.setAccessResult("SUCCESS");
        LocalDateTime now = LocalDateTime.now();
        log.setAccessedAt(now);
        log.setCreatedAt(now);
        dataAccessLogMapper.insert(log);
    }

    public void logDataAccess(Long companyId, Long visitorId, String dataType, String accessAction,
                              String accessReason, OperatorContext operator, String clientIp) {
        VisitorDataAccessLog log = new VisitorDataAccessLog();
        log.setCompanyId(companyId);
        log.setVisitorId(visitorId);
        log.setDataType(dataType);
        log.setAccessAction(accessAction);
        log.setAccessReason(accessReason);
        log.setOperatorId(operator.getOperatorId());
        log.setAccessResult("SUCCESS");
        LocalDateTime now = LocalDateTime.now();
        log.setAccessedAt(now);
        log.setCreatedAt(now);
        log.setClientIp(clientIp);
        dataAccessLogMapper.insert(log);
    }

    public static Map<String, Object> snapshotOf(String key, Object value) {
        return java.util.Collections.singletonMap(key, value);
    }
}
