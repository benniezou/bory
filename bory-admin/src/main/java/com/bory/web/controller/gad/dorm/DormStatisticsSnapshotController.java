package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.daily.constants.DormStatisticsSnapshotPermissions;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotGenerateRequest;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotQuery;
import com.bory.gad.dorm.daily.service.IDormStatisticsSnapshotService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 宿舍统计快照接口（GAD-06 批次6E）：列表、详情、按日期查询、单条生成/刷新、整日批量生成/刷新。
 */
@RestController
@RequestMapping("/gad/dorm/statistics-snapshot")
public class DormStatisticsSnapshotController extends BaseController {

    private final IDormStatisticsSnapshotService statisticsSnapshotService;

    public DormStatisticsSnapshotController(IDormStatisticsSnapshotService statisticsSnapshotService) {
        this.statisticsSnapshotService = statisticsSnapshotService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormStatisticsSnapshotPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormStatisticsSnapshotQuery query) {
        return getDataTable(statisticsSnapshotService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormStatisticsSnapshotPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(statisticsSnapshotService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormStatisticsSnapshotPermissions.QUERY + "')")
    @GetMapping("/by-date")
    public AjaxResult byDate(@RequestParam("companyId") Long companyId,
                             @RequestParam("snapshotDate")
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate snapshotDate,
                             @RequestParam(value = "buildingId", required = false) Long buildingId) {
        return AjaxResult.success(statisticsSnapshotService.byDate(companyId, snapshotDate, buildingId));
    }

    @PreAuthorize("@ss.hasPermi('" + DormStatisticsSnapshotPermissions.GENERATE + "')")
    @Log(title = "宿舍统计快照生成", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/generate")
    public AjaxResult generate(@RequestBody DormStatisticsSnapshotGenerateRequest request) {
        return AjaxResult.success(statisticsSnapshotService.generate(request));
    }

    @PreAuthorize("@ss.hasPermi('" + DormStatisticsSnapshotPermissions.GENERATE + "')")
    @Log(title = "宿舍统计快照批量生成", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/generate-all")
    public AjaxResult generateAll(@RequestBody DormStatisticsSnapshotGenerateRequest request) {
        return AjaxResult.success(statisticsSnapshotService.generateAll(request));
    }
}
