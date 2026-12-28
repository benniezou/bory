package com.bory.inventory.service;

import com.bory.inventory.domain.dto.ReconcileReport;

/**
 * 库存台账对账差异告警出口。生产环境可注入真实告警通道（企业微信/钉钉/站内信），
 * 默认实现只写日志，告警失败不影响对账结果返回。
 *
 * @author bory
 */
public interface ReconcileAlertNotifier
{
    void notifyDiff(ReconcileReport report);
}
