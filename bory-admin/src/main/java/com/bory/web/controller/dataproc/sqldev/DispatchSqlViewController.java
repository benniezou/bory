package com.bory.web.controller.dataproc.sqldev;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.dataproc.domain.DispatchSqlView;
import com.bory.dataproc.domain.dto.SqlExecuteResult;
import com.bory.dataproc.service.IDispatchSqlViewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;

/**
 * SQL视图Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/sqldev/view")
public class DispatchSqlViewController extends BaseController
{
    @Autowired
    private IDispatchSqlViewService sysSqlViewService;

    /**
     * 查询SQL视图列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchSqlView sysSqlView)
    {
        List<DispatchSqlView> list = sysSqlViewService.selectDispatchSqlViewList(sysSqlView);
        return getPlainTable(list);
    }

    /**
     * 获取SQL视图详情
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sysSqlViewService.selectDispatchSqlViewById(id));
    }

    /**
     * 新增SQL视图
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:add')")
    @Log(title = "数据开发-视图", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchSqlView sysSqlView)
    {
        return toAjax(sysSqlViewService.insertDispatchSqlView(sysSqlView));
    }

    /**
     * 修改SQL视图
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:edit')")
    @Log(title = "数据开发-视图", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchSqlView sysSqlView)
    {
        return toAjax(sysSqlViewService.updateDispatchSqlView(sysSqlView));
    }

    /**
     * 删除SQL视图
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:remove')")
    @Log(title = "数据开发-视图", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sysSqlViewService.deleteDispatchSqlViewByIds(ids));
    }

    /**
     * 测试执行SQL视图
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:execute')")
    @PostMapping("/test/{id}")
    public AjaxResult test(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> params)
    {
        SqlExecuteResult result = sysSqlViewService.testSqlView(id, params);
        if (result.getSuccess())
        {
            return success(result);
        }
        else
        {
            return error(result.getErrorMsg());
        }
    }
}
