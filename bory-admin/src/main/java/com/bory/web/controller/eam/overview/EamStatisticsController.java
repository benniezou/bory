package com.bory.web.controller.eam.overview;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.eam.overview.service.IEamStatisticsService;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设备统计。
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/eam/statistics")
public class EamStatisticsController extends BaseController
{
    @Autowired
    private IEamStatisticsService statisticsService;

    /** 统计页汇总（日期区间缺省近 12 个月） */
    @PreAuthorize("@ss.hasPermi('eam:statistics:view')")
    @GetMapping("/summary")
    public AjaxResult summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate)
    {
        return AjaxResult.success(statisticsService.statisticsSummary(beginDate, endDate));
    }
}
