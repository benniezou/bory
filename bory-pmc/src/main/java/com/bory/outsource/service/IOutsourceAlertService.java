package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsAlertLog;

/**
 * 委外预警服务：五类巡检预警的生成/重开/自动消警，以及人工处理。
 * <p>alert_key = orderId:alertType:bizKey 唯一；UNHANDLED → HANDLED（人工）或 CLOSED（条件解除）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceAlertService
{
    /**
     * 分页查询：订单 / 处理状态 / 预警类型 / 日期范围（params.beginTime/endTime）。
     */
    IPage<OsAlertLog> selectAlertPage(Page<OsAlertLog> page, OsAlertLog query);

    /**
     * 人工处理：仅 UNHANDLED 可处理，置 HANDLED 并记录处理人/时间。
     *
     * @throws com.bory.common.exception.ServiceException 预警不存在 / 非未处理状态
     */
    void handleAlert(Long id, String operator);

    /**
     * 每日巡检：交付逾期/临近、缺料、超损、模具寿命五类预警的 upsert 与自动消警。
     */
    void monitor();
}
