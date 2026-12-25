package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.service.IDispatchSourceColumnService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

/**
 * 列转换信息 Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/standard/column")
public class DispatchSourceColumnController extends BaseController
{
    @Autowired
    private IDispatchSourceColumnService sysSourceColumnService;

    /**
     * 查询列转换信息列表(支持按表ID筛选)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchSourceColumn sysSourceColumn)
    {
        List<DispatchSourceColumn> list = sysSourceColumnService.selectDispatchSourceColumnList(sysSourceColumn);
        return getPlainTable(list);
    }

    /**
     * 根据表ID查询所有列映射
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:list')")
    @GetMapping("/table/{tableId}")
    public AjaxResult listByTableId(@PathVariable Long tableId)
    {
        return success(sysSourceColumnService.selectDispatchSourceColumnByTableId(tableId));
    }

    /**
     * 导出列转换信息列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:export')")
    @Log(title = "数据标准-字段", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, DispatchSourceColumn sysSourceColumn)
    {
        List<DispatchSourceColumn> list = sysSourceColumnService.selectDispatchSourceColumnList(sysSourceColumn);
        ExcelUtil<DispatchSourceColumn> util = new ExcelUtil<>(DispatchSourceColumn.class);
        util.exportExcel(response, list, "列转换信息");
    }

    /**
     * 获取列转换信息详细信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sysSourceColumnService.selectDispatchSourceColumnById(id));
    }

    /**
     * 新增列转换信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:add')")
    @Log(title = "数据标准-字段", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchSourceColumn sysSourceColumn)
    {
        return toAjax(sysSourceColumnService.insertDispatchSourceColumn(sysSourceColumn));
    }

    /**
     * 修改列转换信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:edit')")
    @Log(title = "数据标准-字段", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchSourceColumn sysSourceColumn)
    {
        return toAjax(sysSourceColumnService.updateDispatchSourceColumn(sysSourceColumn));
    }

    /**
     * 删除列转换信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:remove')")
    @Log(title = "数据标准-字段", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sysSourceColumnService.deleteDispatchSourceColumnByIds(ids));
    }
}
