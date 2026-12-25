package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.service.IDispatchSourceService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;

/**
 * 数据源管理 Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/source")
public class DispatchSourceController extends BaseController
{
    @Autowired
    private IDispatchSourceService sysSourceService;

    /**
     * 查询远程数据库的数据库(库)列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:query')")
    @GetMapping("/remote/databases/{sourceId}")
    public AjaxResult remoteDatabases(@PathVariable Long sourceId)
    {
        return success(sysSourceService.selectRemoteDatabases(sourceId));
    }

    /**
     * 查询远程数据库中的表列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:query')")
    @GetMapping("/remote/tables/{sourceId}")
    public AjaxResult remoteTables(@PathVariable Long sourceId, @RequestParam(required = false) String database)
    {
        return success(sysSourceService.selectRemoteTables(sourceId, database));
    }

    /**
     * 查询远程数据库表中的列信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:query')")
    @GetMapping("/remote/columns/{sourceId}")
    public AjaxResult remoteTableColumns(@PathVariable Long sourceId, @RequestParam(required = false) String database, @RequestParam String tableName)
    {
        return success(sysSourceService.selectRemoteTableColumns(sourceId, database, tableName));
    }
    /**
     * 测试数据源连接
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:test')")
    @PostMapping("/testConnection")
    public AjaxResult testConnection(@Validated(DispatchSource.TestConnection.class) @RequestBody DispatchSource sysSource)
    {
        return success(sysSourceService.testConnection(sysSource));
    }

    /**
     * 查询数据源列表(分页)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchSource sysSource)
    {
        List<DispatchSource> list = sysSourceService.selectDispatchSourceList(sysSource);
        return getPlainTable(list);
    }

    /**
     * 查询所有启用的数据源(不分页，用于下拉选择框)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:list')")
    @GetMapping("/listAll")
    public AjaxResult listAll()
    {
        DispatchSource query = new DispatchSource();
        query.setStatus("1");
        List<DispatchSource> list = sysSourceService.selectDispatchSourceList(query);
        return success(list);
    }

    /**
     * 导出数据源列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:export')")
    @Log(title = "数据管理", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, DispatchSource sysSource)
    {
        List<DispatchSource> list = sysSourceService.selectDispatchSourceList(sysSource);
        ExcelUtil<DispatchSource> util = new ExcelUtil<>(DispatchSource.class);
        util.exportExcel(response, list, "数据源管理");
    }

    /**
     * 获取数据源详细信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sysSourceService.selectDispatchSourceById(id));
    }

    /**
     * 新增数据源
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:add')")
    @Log(title = "数据管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchSource sysSource)
    {
        return toAjax(sysSourceService.insertDispatchSource(sysSource));
    }

    /**
     * 修改数据源
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:edit')")
    @Log(title = "数据管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchSource sysSource)
    {
        return toAjax(sysSourceService.updateDispatchSource(sysSource));
    }

    /**
     * 删除数据源(级联删除关联的表和列)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:source:remove')")
    @Log(title = "数据管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sysSourceService.deleteDispatchSourceByIds(ids));
    }
}
