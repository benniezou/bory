package com.bory.web.controller.gad.visitor;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.service.VisitorStatsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 访客统计看板接口（GAD-05 05.12）。
 *
 * <p>只读聚合：companyId 必传且服务端按数据范围收窄；区间为空时默认最近 30 天。
 */
@RestController
@RequestMapping("/gad/visitor/stats")
public class VisitorStatsController extends BaseController {

    private final VisitorStatsService statsService;

    public VisitorStatsController(VisitorStatsService statsService) {
        this.statsService = statsService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.STATS_VIEW + "')")
    @GetMapping("/overview")
    public AjaxResult overview(@RequestParam("companyId") Long companyId,
                               @RequestParam(value = "dateFrom", required = false) String dateFrom,
                               @RequestParam(value = "dateTo", required = false) String dateTo) {
        return AjaxResult.success(statsService.overview(companyId, dateFrom, dateTo));
    }
}
