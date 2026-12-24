package com.bory.gad.common.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;

/**
 * 当前操作人。
 *
 * <p>审计列（created_by / operator_id / reviewer_id）是 NOT NULL 或有业务语义的 BIGINT：
 * 取不到操作人必须拒绝写入，不能落 0 或 "system"，否则这条审计记录作废。
 *
 * <p>姓名取登录名（{@code SecurityUtils.getUsername()}），语义是「登录名快照」而非「显示名」。
 */
public final class OperatorContext {

    private static final Logger log = LoggerFactory.getLogger(OperatorContext.class);

    private final Long operatorId;

    private final String operatorName;

    private OperatorContext(Long operatorId, String operatorName) {
        this.operatorId = operatorId;
        this.operatorName = operatorName;
    }

    public static OperatorContext current() {
        Long operatorId;
        try {
            operatorId = SecurityUtils.getUserId();
        } catch (Exception ex) {
            throw new ServiceException("无法获取当前操作人，拒绝写入");
        }
        if (operatorId == null || operatorId <= 0L) {
            throw new ServiceException("无法获取当前操作人，拒绝写入");
        }
        String operatorName = null;
        try {
            operatorName = SecurityUtils.getUsername();
        } catch (Exception ex) {
            log.warn("获取当前登录用户名失败，使用 user-{} 兜底: operatorId={}", operatorId, operatorId, ex);
            operatorName = null;
        }
        if (operatorName == null || operatorName.trim().isEmpty()) {
            operatorName = "user-" + operatorId;
        }
        return new OperatorContext(operatorId, operatorName.trim());
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }
}
