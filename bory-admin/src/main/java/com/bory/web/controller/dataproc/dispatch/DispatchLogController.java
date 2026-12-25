package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.service.IDispatchInfoService;
import com.bory.dataproc.service.IDispatchLogService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 数据映射执行日志Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/runlog")
public class DispatchLogController extends BaseController
{
    @Autowired
    private IDispatchLogService sysDataMappingLogService;

    @Autowired
    private IDispatchInfoService dispatchService;

    /**
     * 查询执行日志列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:runlog:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchLog log)
    {
        List<DispatchLog> list = sysDataMappingLogService.selectDispatchLogList(log);
        return getPlainTable(list);
    }

    /**
     * 导出执行日志列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:runlog:export')")
    @Log(title = "运行日志", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, DispatchLog log)
    {
        List<DispatchLog> list = sysDataMappingLogService.selectDispatchLogList(log);
        ExcelUtil<DispatchLog> util = new ExcelUtil<>(DispatchLog.class);
        util.exportExcel(response, list, "执行日志");
    }

    /**
     * 根据调度配置ID查询执行日志
     */
    @PreAuthorize("@ss.hasPermi('dispatch:runlog:list')")
    @GetMapping("/info/{dispatchId}")
    public AjaxResult listByDispatchId(@PathVariable("dispatchId") Long dispatchId)
    {
        List<DispatchLog> list = sysDataMappingLogService.selectDispatchLogByMappingId(dispatchId);
        return success(list);
    }

    /**
     * 失败批次一键重跑（触发对应数据调度立即执行一次）
     *
     * <p>Q073/BORY-12-0148：以 REPLAY 触发来源落 dat_run_log，
     * 人工补偿与日常手工执行在审计上可分辨。</p>
     */
    @PreAuthorize("@ss.hasPermi('dispatch:runlog:rerun')")
    @Log(title = "运行日志-失败重跑", businessType = BusinessType.OTHER)
    @PostMapping("/rerun/{dispatchId}")
    public AjaxResult rerun(@PathVariable("dispatchId") Long dispatchId)
    {
        return success(dispatchService.executeFieldMapping(dispatchId, DispatchLog.TRIGGER_REPLAY));
    }
}
