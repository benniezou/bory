package com.bory.qms.statuslog.service;

import java.util.List;

import com.bory.qms.statuslog.domain.QmsStatusLog;

/**
 * 质量业务状态审计服务（qm_status_log）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IStatusLogService
{
    /**
     * 记录一次状态变更
     */
    void log(String businessType, Long businessId, String fromStatus, String toStatus, String reason, Long operatorId);

    /**
     * 查询某业务对象的状态变更历史（按时间升序）
     */
    List<QmsStatusLog> listByBusiness(String businessType, Long businessId);
}
