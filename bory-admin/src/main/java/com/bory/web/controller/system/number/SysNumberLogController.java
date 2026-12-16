package com.bory.web.controller.system.number;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.service.ISysNumberLogService;

/**
 * 统一业务编码生成日志 管理接口
 *
 * @author bory
 */
@RestController
@RequestMapping("/system/number/log")
public class SysNumberLogController extends BaseController
{
    @Autowired
    private ISysNumberLogService numberLogService;

    /**
     * 日志分页
     */
    @PreAuthorize("@ss.hasPermi('system:numberlog:list')")
    @GetMapping("/list")
    public TableDataInfo list(SysNumberLog log, @RequestParam(required = false) String beginTime,
            @RequestParam(required = false) String endTime)
    {
        Page<SysNumberLog> page = startPage();
        return getDataTable(numberLogService.selectLogPage(page, log, beginTime, endTime));
    }

    /**
     * 日志详情
     */
    @PreAuthorize("@ss.hasPermi('system:numberlog:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(numberLogService.selectLogById(id));
    }

    /**
     * 按业务类型 + 业务ID 查编码历史
     */
    @PreAuthorize("@ss.hasPermi('system:numberlog:query')")
    @GetMapping("/business/{businessType}/{businessId}")
    public AjaxResult business(@PathVariable String businessType, @PathVariable Long businessId)
    {
        return success(numberLogService.selectByBusiness(businessType, businessId));
    }

    /**
     * 生成量统计
     */
    @PreAuthorize("@ss.hasPermi('system:numberlog:list')")
    @GetMapping("/statistics")
    public AjaxResult statistics(@RequestParam(required = false) String beginTime,
            @RequestParam(required = false) String endTime)
    {
        return success(numberLogService.selectStatistics(beginTime, endTime));
    }
}
