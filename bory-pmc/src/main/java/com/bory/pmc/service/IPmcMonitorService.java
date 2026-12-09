package com.bory.pmc.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcMonitorAlert;
import com.bory.pmc.domain.vo.PmcMonitorAlertVO;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcMonitorTrendVO;

/**
 * PMC 计划跟踪/监控服务：执行快照 + 异常预警扫描 + 态势查询。
 * <p>
 * refreshDailySnapshot / scanAlerts 的操作人显式入参，便于 Quartz 无登录态直接调用；
 * 查询侧只读本切片两张表与排程/工单/齐套的只读聚合，不改任何业务数据。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcMonitorService
{
    /**
     * 生成当日执行快照（全厂 + 分车间），返回写入行数。
     *
     * @param operator 操作人（Quartz 传 "system"）
     */
    int refreshDailySnapshot(String operator);

    /**
     * 扫描排程/齐套/工单并生成预警，返回写入行数（新增 + 刷新的 OPEN 摘要）。
     *
     * @param operator 操作人（Quartz 传 "system"）
     */
    int scanAlerts(String operator);

    /** 态势总览：最新快照 + OPEN 预警计数 + 任务状态漏斗 + MRP 缺料概况 */
    PmcMonitorOverviewVO overview();

    /**
     * 按日趋势序列（全厂口径），days 默认 14、上限 90。
     */
    List<PmcMonitorTrendVO> trend(Integer days);

    /** 预警分页 */
    IPage<PmcMonitorAlertVO> selectAlertPage(Page<PmcMonitorAlertVO> page, PmcMonitorAlert query, String keyword);

    /** 预警详情，不存在抛业务异常 */
    PmcMonitorAlertVO selectAlertById(Long id);

    /** 确认预警（OPEN → ACKED） */
    void ackAlert(Long id, String operator);

    /** 关闭预警（OPEN/ACKED → CLOSED，处理说明必填） */
    void closeAlert(Long id, String remark, String operator);
}
