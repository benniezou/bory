package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.domain.DispatchSourceTable;
import com.bory.dataproc.service.IDispatchSourceTableService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

/**
 * 数据源表登记 Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/standard/table")
public class DispatchSourceTableController extends BaseController
{
    @Autowired
    private IDispatchSourceTableService sysSourceTableService;

    /**
     * 查询数据源表列表(支持按数据源ID筛选)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchSourceTable sysSourceTable)
    {
        List<DispatchSourceTable> list = sysSourceTableService.selectDispatchSourceTableList(sysSourceTable);
        return getPlainTable(list);
    }

    /**
     * 导出数据源表列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:export')")
    @Log(title = "数据标准-表", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, DispatchSourceTable sysSourceTable)
    {
        List<DispatchSourceTable> list = sysSourceTableService.selectDispatchSourceTableList(sysSourceTable);
        ExcelUtil<DispatchSourceTable> util = new ExcelUtil<>(DispatchSourceTable.class);
        util.exportExcel(response, list, "数据源表登记");
    }

    /**
     * 获取数据源表详细信息(含列映射信息)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sysSourceTableService.selectDispatchSourceTableById(id));
    }

    /**
     * 新增数据源表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:add')")
    @Log(title = "数据标准-表", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchSourceTable sysSourceTable)
    {
        return toAjax(sysSourceTableService.insertDispatchSourceTable(sysSourceTable));
    }

    /**
     * 修改数据源表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:edit')")
    @Log(title = "数据标准-表", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchSourceTable sysSourceTable)
    {
        return toAjax(sysSourceTableService.updateDispatchSourceTable(sysSourceTable));
    }

    /**
     * 删除数据源表(级联删除关联的列映射)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:remove')")
    @Log(title = "数据标准-表", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sysSourceTableService.deleteDispatchSourceTableByIds(ids));
    }
}
