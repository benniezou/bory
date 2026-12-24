package com.bory.gad.vendor.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;

/**
 * 分类写操作的操作人。
 *
 * <p>`operator_id` / `operator_name_snapshot` 是历史表的 NOT NULL 列：
 * 拿不到操作人时必须**拒绝写入**，不能写 0 或 "system" 糊过去——
 * 审计里出现一行「system 改的」，等于这条记录作废。
 *
 * <p>姓名取 `SecurityUtils.getUsername()`（登录名）。这里拿不到用户显示名，
 * 所以快照语义是「登录名快照」，不要在前端展示成「姓名」。
 */
public final class VendorCategoryOperator {

    private static final Logger log = LoggerFactory.getLogger(VendorCategoryOperator.class);

    private final Long operatorId;

    private final String operatorName;

    private VendorCategoryOperator(Long operatorId, String operatorName) {
        this.operatorId = operatorId;
        this.operatorName = operatorName;
    }

    public static VendorCategoryOperator current() {
        Long operatorId;
        try {
            operatorId = SecurityUtils.getUserId();
        } catch (Exception ex) {
            throw new ServiceException("无法获取当前操作人，拒绝写入分类");
        }
        if (operatorId == null || operatorId <= 0L) {
            throw new ServiceException("无法获取当前操作人，拒绝写入分类");
        }
        String operatorName = null;
        try {
            operatorName = SecurityUtils.getUsername();
        } catch (Exception ex) {
            // 登录名取不到不算致命：ID 已经是可信来源，姓名留兜底值但要能看出来
            log.warn("获取当前登录用户名失败，操作人快照使用 user-{} 兜底: operatorId={}",
                    operatorId, operatorId, ex);
            operatorName = null;
        }
        if (operatorName == null || operatorName.trim().isEmpty()) {
            operatorName = "user-" + operatorId;
        }
        return new VendorCategoryOperator(operatorId, operatorName.trim());
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }
}
