package com.bory.web.controller.production.esop;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.mes.production.domain.dto.EsopDashboardQueryDTO;
import com.bory.mes.production.service.IEsopDashboardService;

/**
 * ESOP 追溯看板统计Controller（FE-08，§三～§六；权限种子见
 * sql/migration/20261228_esop_fe0708_menus.sql：dashboard:view/query/export）。
 * <p>
 * 全部只读聚合端点；口径声明（BI01 时间轴/BI03 排模拟/BI04 ABORTED/BI05 快照/
 * J01 无正式覆盖率/J05 复发两步序/J08 无 NOT_APPLICABLE）随响应字段返回，前端不得二次臆算。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/dashboard")
public class MesEsopDashboardController extends BaseController
{
    @Autowired
    private IEsopDashboardService dashboardService;

    /** 核心指标卡（执行/完成/异常/R_s/未关闭异常 as-of/已配场景覆盖，无正式覆盖率 J01） */
    @PreAuthorize("@ss.hasPermi('mes:esop:dashboard:view')")
    @GetMapping("/summary")
    public AjaxResult summary(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateTo,
            @RequestParam(required = false) Long productSeriesId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String operationCode,
            @RequestParam(required = false) Integer operationSeq,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) Long moldId,
            @RequestParam(required = false) Long stationSiteId,
            @RequestParam(required = false) String sopCategory)
    {
        EsopDashboardQueryDTO q = buildQuery(dateFrom, dateTo, productSeriesId, productId,
                operationCode, operationSeq, equipmentCode, moldId, stationSiteId, sopCategory);
        return success(dashboardService.summary(q));
    }

    /** 四率同屏（R_s/R_e/R_c/R_m；mustShowTogether；team 维度 UNSUPPORTED FE-G74） */
    @PreAuthorize("@ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/execution/metrics")
    public AjaxResult executionMetrics(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateTo,
            @RequestParam(required = false) Long productSeriesId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String operationCode,
            @RequestParam(required = false) Integer operationSeq,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) Long moldId,
            @RequestParam(required = false) Long stationSiteId,
            @RequestParam(required = false) String sopCategory,
            @RequestParam(required = false) String dimension)
    {
        EsopDashboardQueryDTO q = buildQuery(dateFrom, dateTo, productSeriesId, productId,
                operationCode, operationSeq, equipmentCode, moldId, stationSiteId, sopCategory);
        q.setDimension(dimension);
        return success(dashboardService.executionMetrics(q));
    }

    /** 执行按日趋势（完成/异常两条线；时间轴=执行发生时间，BI01） */
    @PreAuthorize("@ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/execution/trend")
    public AjaxResult executionTrend(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateTo,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer operationSeq,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) Long moldId,
            @RequestParam(required = false) Long stationSiteId)
    {
        EsopDashboardQueryDTO q = buildQuery(dateFrom, dateTo, null, productId,
                null, operationSeq, equipmentCode, moldId, stationSiteId, null);
        return success(dashboardService.executionTrend(q));
    }

    /** 异常七项 + 分类分布 + 时长分桶（复发=先幂等去重再六要素分组，J05/FE-G73） */
    @PreAuthorize("@ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/issue/metrics")
    public AjaxResult issueMetrics(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateTo,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer operationSeq,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) Long moldId,
            @RequestParam(required = false) Long overdueHours)
    {
        EsopDashboardQueryDTO q = buildQuery(dateFrom, dateTo, null, productId,
                null, operationSeq, equipmentCode, moldId, null, null);
        if (overdueHours != null && overdueHours > 0)
        {
            q.setOverdueHours(overdueHours);
        }
        return success(dashboardService.issueMetrics(q));
    }

    /** 覆盖缺口清单（产品×工序×设备，FE-G78；分页；NOT_APPLICABLE 一期不产出 J08） */
    @PreAuthorize("@ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/coverage")
    public AjaxResult coverage(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dateTo,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer operationSeq,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize)
    {
        EsopDashboardQueryDTO q = buildQuery(dateFrom, dateTo, null, productId,
                null, operationSeq, equipmentCode, null, null, null);
        q.setPageNum(pageNum);
        q.setPageSize(pageSize);
        return success(dashboardService.coverageGaps(q));
    }

    private static EsopDashboardQueryDTO buildQuery(LocalDate dateFrom, LocalDate dateTo,
            Long productSeriesId, Long productId, String operationCode, Integer operationSeq,
            String equipmentCode, Long moldId, Long stationSiteId, String sopCategory)
    {
        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setDateFrom(dateFrom);
        q.setDateTo(dateTo);
        q.setProductSeriesId(productSeriesId);
        q.setProductId(productId);
        q.setOperationCode(operationCode);
        q.setOperationSeq(operationSeq);
        q.setEquipmentCode(equipmentCode);
        q.setMoldId(moldId);
        q.setStationSiteId(stationSiteId);
        q.setSopCategory(sopCategory);
        return q;
    }
}
