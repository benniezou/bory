package com.bory.web.controller.production.order;

import java.time.LocalDate;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.LimitType;
import com.bory.mes.production.service.IProductionStatsReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产统计报表Controller（BORY-12-0182 首批三指标，只读聚合，不建快照表）
 * <p>
 * 权限复用既有生产模块权限串（sys_menu 实测启用可见），未新增 sys_menu perms；
 * 独立 production:stats:* 权限点与前端页面属需批准的库变更，留档主会话裁定。
 *
 * @author bory
 * @date 2026-12-13
 */
@RestController
@RequestMapping("/production/stats")
public class ProductionStatsController extends BaseController
{
    @Autowired
    private IProductionStatsReportService productionStatsReportService;

    /**
     * 完工合格率/报废率：报工按 report_time 归期与分车间聚合，
     * 完成数与报工合格数差异工单单列（台账 0082 口径暴露）
     */
    @PreAuthorize("@ss.hasPermi('production:order:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/quality")
    public AjaxResult quality(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String granularity,
            @RequestParam(required = false) Long workshopSiteId)
    {
        return success(productionStatsReportService.qualityStats(beginDate, endDate, granularity, workshopSiteId));
    }

    /**
     * 工单执行达成率：按计划完工日归期，作废/未下达/无计划量单列剔除
     */
    @PreAuthorize("@ss.hasPermi('production:order:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/execution")
    public AjaxResult execution(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String granularity,
            @RequestParam(required = false) Long workshopSiteId)
    {
        return success(productionStatsReportService.executionAttainment(beginDate, endDate, granularity, workshopSiteId));
    }

    /**
     * 物料消耗口径：用料行按物料聚合需求/退料/实发与差额，孤儿行与无明细工单单列
     */
    @PreAuthorize("@ss.hasAnyPermi('production:order:list,production:mrp:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/material-consumption")
    public AjaxResult materialConsumption(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long workshopSiteId)
    {
        return success(productionStatsReportService.materialConsumption(beginDate, endDate, workshopSiteId));
    }
}
