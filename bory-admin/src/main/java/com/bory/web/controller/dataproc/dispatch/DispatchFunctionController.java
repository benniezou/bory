package com.bory.web.controller.dataproc.dispatch;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.dataproc.domain.DispatchFunction;
import com.bory.dataproc.service.IDispatchFunctionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 数据调度-字段处理函数库Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/function")
public class DispatchFunctionController extends BaseController
{
    @Autowired
    private IDispatchFunctionService diFieldFunctionService;

    /** 查询函数列表 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchFunction query)
    {
        List<DispatchFunction> list = diFieldFunctionService.selectDispatchFunctionList(query);
        return getPlainTable(list);
    }

    /** 查询启用中的函数(供调度向导字段映射下拉) */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/enabled")
    public AjaxResult enabled()
    {
        return success(diFieldFunctionService.selectEnabledFunctionList());
    }

    /** 获取函数详情 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(diFieldFunctionService.selectDispatchFunctionById(id));
    }

    /** 新增函数 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:add')")
    @Log(title = "字段处理函数", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchFunction function)
    {
        return toAjax(diFieldFunctionService.insertDispatchFunction(function));
    }

    /** 修改函数 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:edit')")
    @Log(title = "字段处理函数", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchFunction function)
    {
        return toAjax(diFieldFunctionService.updateDispatchFunction(function));
    }

    /** 删除函数 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:remove')")
    @Log(title = "字段处理函数", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(diFieldFunctionService.deleteDispatchFunctionByIds(ids));
    }
}
