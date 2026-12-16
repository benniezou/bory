package com.bory.gad.common.support;

import com.bory.gad.common.domain.ReviewRecord;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.mapper.ReviewRecordMapper;
import com.bory.gad.common.mapper.StatusLogMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 审计落笔：状态流转日志 + 审核留痕。
 *
 * <p>状态转换必须由具体业务动作触发并同事务写日志，
 * 不提供「通用改状态」入口，也不允许定时任务改业务状态。
 */
@Component
public class AuditTrail {

    private final StatusLogMapper statusLogMapper;

    private final ReviewRecordMapper reviewRecordMapper;

    public AuditTrail(StatusLogMapper statusLogMapper, ReviewRecordMapper reviewRecordMapper) {
        this.statusLogMapper = statusLogMapper;
        this.reviewRecordMapper = reviewRecordMapper;
    }

    public void logStatus(Long companyId, String businessType, Long businessId, String dimension,
                          String fromStatus, String toStatus, String actionCode,
                          OperatorContext operator, String reason) {
        StatusLog log = new StatusLog();
        log.setCompanyId(companyId);
        log.setBusinessType(businessType);
        log.setBusinessId(businessId);
        log.setStatusDimension(dimension == null ? StatusLog.DIM_BUSINESS : dimension);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setActionCode(actionCode);
        log.setOperatorId(operator.getOperatorId());
        log.setOperatorName(operator.getOperatorName());
        log.setReason(reason);
        log.setCreatedAt(LocalDateTime.now());
        statusLogMapper.insert(log);
    }

    public void logReview(Long companyId, String businessType, Long businessId, String businessNo,
                          String action, String fromStatus, String toStatus,
                          OperatorContext operator, String opinion, String changeType) {
        ReviewRecord record = new ReviewRecord();
        record.setCompanyId(companyId);
        record.setBusinessType(businessType);
        record.setBusinessId(businessId);
        record.setBusinessNo(businessNo);
        record.setAction(action);
        record.setFromStatus(fromStatus);
        record.setToStatus(toStatus);
        record.setReviewerId(operator.getOperatorId());
        record.setReviewerName(operator.getOperatorName());
        record.setReviewOpinion(opinion);
        record.setChangeType(changeType);
        record.setCreatedAt(LocalDateTime.now());
        reviewRecordMapper.insert(record);
    }
}
