package com.bory.web.controller.monitor.audit;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.system.domain.OperLog;
import com.bory.system.service.IOperLogService;

/**
 * 操作日志记录
 * 
 * @author bory
 */
@RestController
@RequestMapping("/monitor/operlog")
public class OperlogController extends BaseController
{
    @Autowired
    private IOperLogService operLogService;

    @PreAuthorize("@ss.hasPermi('monitor:operlog:list')")
    @GetMapping("/list")
    public TableDataInfo list(OperLog operLog)
    {
        Page<OperLog> page = startPage();
        return getDataTable(operLogService.selectOperLogPage(page, operLog));
    }

    @Log(title = "操作日志", businessType = BusinessType.EXPORT)
    @PreAuthorize("@ss.hasPermi('monitor:operlog:export')")
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, OperLog operLog)
    {
        List<OperLog> list = operLogService.selectOperLogList(operLog);
        ExcelUtil<OperLog> util = new ExcelUtil<OperLog>(OperLog.class);
        util.exportExcel(response, list, "操作日志");
    }

    @Log(title = "操作日志", businessType = BusinessType.DELETE)
    @PreAuthorize("@ss.hasPermi('monitor:operlog:remove')")
    @DeleteMapping("/{operIds}")
    public AjaxResult remove(@PathVariable Long[] operIds)
    {
        return toAjax(operLogService.deleteOperLogByIds(operIds));
    }

    @Log(title = "操作日志", businessType = BusinessType.CLEAN)
    @PreAuthorize("@ss.hasPermi('monitor:operlog:remove')")
    @DeleteMapping("/clean")
    public AjaxResult clean(@RequestParam(value = "days", defaultValue = "180") Integer days)
    {
        return AjaxResult.success(operLogService.cleanOperLog(days));
    }
}
