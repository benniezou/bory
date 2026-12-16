package com.bory.web.controller.pmc.plan;

import jakarta.validation.Valid;

import java.time.LocalDate;
import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.PmcScheduleCalendar;
import com.bory.pmc.service.IPmcScheduleCalendarService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PMC 工作日历 Controller（/pmc/calendar）
 * <p>
 * 日历是排程的产能事实：批量按 车间×日期区间 铺行（uk_pmc_calendar 冲突改），
 * capacityQty=0 / dayType=REST/HOLIDAY 表示该日不排产。车间下拉取
 * site.primary_usage='PRODUCTION'；主数据未维护时返回空列表（数据缺口，非接口缺陷）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/calendar")
public class PmcScheduleCalendarController extends BaseController
{
    @Autowired
    private IPmcScheduleCalendarService calendarService;

    /**
     * 日历日行列表（车间 + 日期区间，前端日历视图）
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam(required = false) Long siteId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate)
    {
        return success(calendarService.selectCalendarList(siteId, startDate, endDate));
    }

    /**
     * 生产车间下拉（primary_usage='PRODUCTION' 且 ENABLED）
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:list')")
    @GetMapping("/workshops")
    public AjaxResult workshops()
    {
        return success(calendarService.selectWorkshops());
    }

    /**
     * 日历行详情
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(calendarService.selectById(id));
    }

    /**
     * 批量铺日历（upsert）：siteIds × 日期区间，capacityQty=0 表示该日不排产
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:add')")
    @Log(title = "PMC工作日历批量维护", businessType = BusinessType.INSERT)
    @PostMapping("/batch")
    public AjaxResult batch(@Valid @RequestBody IPmcScheduleCalendarService.CalendarBatchRequest request)
    {
        return success(calendarService.batchSave(request, getUsername()));
    }

    /**
     * 修改单日行（班次/类型/产能/备注等）
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:edit')")
    @Log(title = "PMC工作日历", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmcScheduleCalendar calendar)
    {
        calendarService.updateCalendar(calendar, getUsername());
        return success();
    }

    /**
     * 删除日历行
     */
    @PreAuthorize("@ss.hasPermi('pmc:calendar:remove')")
    @Log(title = "PMC工作日历", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return success(calendarService.deleteByIds(ids, getUsername()));
    }
}
