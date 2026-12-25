package com.bory.web.controller.dataproc.dashboard;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.enums.LimitType;
import com.bory.dataproc.domain.Dashboard;
import com.bory.dataproc.service.IDashboardService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 看板登记Controller
 * <p>
 * 提供看板登记的 RESTful API 接口，包括：
 * - 分页列表查询（GET /dashboard/info/list）
 * - 详情查询（GET /dashboard/info/{id}）
 * - 新增（POST /dashboard/info）
 * - 修改（PUT /dashboard/info）
 * - 状态修改（PUT /dashboard/info/changeStatus）
 * - 删除（DELETE /dashboard/info/{ids}）
 * - 导出（POST /dashboard/info/export）
 * </p>
 *
 * @author bory
 * @date 2026-10-02
 */
@RestController
@RequestMapping("/dashboard/info")
public class DashboardController extends BaseController
{
    @Autowired
    private IDashboardService dashboardService;

    /**
     * 查询看板列表
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(Dashboard dashboard)
    {
        return getDataTable(dashboardService.selectDashboardPage(startPage(), dashboard));
    }

    /**
     * 导出看板列表
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:export')")
    @Log(title = "看板信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Dashboard dashboard)
    {
        List<Dashboard> list = dashboardService.selectDashboardPage(startExport(), dashboard).getRecords();
        checkExportRows(list, "看板信息数据");
        ExcelUtil<Dashboard> util = new ExcelUtil<>(Dashboard.class);
        util.exportExcel(response, list, "看板信息数据");
    }

    /**
     * 获取看板详细信息
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(dashboardService.selectDashboardById(id));
    }

    /**
     * 新增看板
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:add')")
    @Log(title = "看板信息", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody Dashboard dashboard)
    {
        return toAjax(dashboardService.insertDashboard(dashboard));
    }

    /**
     * 修改看板
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:edit')")
    @Log(title = "看板信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody Dashboard dashboard)
    {
        return toAjax(dashboardService.updateDashboard(dashboard));
    }

    /**
     * 修改看板状态
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:edit')")
    @Log(title = "看板信息", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody Dashboard dashboard)
    {
        return toAjax(dashboardService.changeStatus(dashboard));
    }

    /**
     * 删除看板
     */
    @PreAuthorize("@ss.hasPermi('dashboard:info:remove')")
    @Log(title = "看板信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(dashboardService.deleteDashboardByIds(ids));
    }
}