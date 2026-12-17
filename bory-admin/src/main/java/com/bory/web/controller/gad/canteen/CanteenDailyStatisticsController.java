package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.finance.constants.CanteenDailyStatisticsPermissions;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsGenerateRequest;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsQuery;
import com.bory.gad.canteen.finance.service.ICanteenDailyStatisticsService;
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
 * 餐厅营业日统计快照接口（GAD-07 批次7C：gad_canteen_daily_statistics）。
 *
 * <p>按公司+餐厅+统计日期+餐次（可空=全天）生成/刷新快照：符合就餐资格人数、实际就餐人数、
 * 就餐份数、消费/补贴/个人应付金额与币种；重复生成幂等刷新，全天汇总行走 meal_period_id IS NULL 精确匹配。
 */
@RestController
@RequestMapping("/gad/canteen/daily-statistics")
public class CanteenDailyStatisticsController extends BaseController {

    private final ICanteenDailyStatisticsService dailyStatisticsService;

    public CanteenDailyStatisticsController(ICanteenDailyStatisticsService dailyStatisticsService) {
        this.dailyStatisticsService = dailyStatisticsService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDailyStatisticsPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenDailyStatisticsQuery query) {
        return getDataTable(dailyStatisticsService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDailyStatisticsPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(dailyStatisticsService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDailyStatisticsPermissions.DETAIL + "')")
    @GetMapping("/by-dimension")
    public AjaxResult byDimension(@RequestParam("companyId") Long companyId,
                                  @RequestParam("canteenId") Long canteenId,
                                  @RequestParam("statisticsDate")
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate statisticsDate,
                                  @RequestParam(value = "mealPeriodId", required = false) Long mealPeriodId) {
        return AjaxResult.success(dailyStatisticsService.detailByDimension(companyId, canteenId,
                statisticsDate, mealPeriodId));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDailyStatisticsPermissions.GENERATE + "')")
    @Log(title = "餐厅营业日统计生成", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/generate")
    public AjaxResult generate(@RequestBody CanteenDailyStatisticsGenerateRequest request) {
        return AjaxResult.success(dailyStatisticsService.generate(request));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDailyStatisticsPermissions.GENERATE + "')")
    @Log(title = "餐厅营业日统计批量生成", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/generate-all")
    public AjaxResult generateAll(@RequestBody CanteenDailyStatisticsGenerateRequest request) {
        return AjaxResult.success(dailyStatisticsService.generateAll(request));
    }
}
