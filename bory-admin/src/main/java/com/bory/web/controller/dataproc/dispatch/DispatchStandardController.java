package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.dataproc.domain.DispatchStandard;
import com.bory.dataproc.service.IDispatchStandardService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

/**
 * 数据标准 Controller（三级树第二级管理）
 *
 * <p>接口前缀：/dispatch/standard/item</p>
 * <ul>
 *   <li>GET  /dispatch/standard/item/list       — 列表（关联数据源名称）</li>
 *   <li>GET  /dispatch/standard/item/tree       — 树结构（含下属表，用于左侧面板）</li>
 *   <li>GET  /dispatch/standard/item/{id}       — 详情</li>
 *   <li>POST /dispatch/standard/item            — 新增</li>
 *   <li>PUT  /dispatch/standard/item            — 修改</li>
 *   <li>DELETE /dispatch/standard/item/{ids}    — 删除（级联解除子表关联）</li>
 *   <li>POST /dispatch/standard/item/syncColumns/{tableId} — 同步字段</li>
 *   <li>POST /dispatch/standard/item/export     — 导出</li>
 * </ul>
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/standard/item")
public class DispatchStandardController extends BaseController
{
    @Autowired
    private IDispatchStandardService diDataStandardService;

    /**
     * 查询数据标准列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:list')")
    @GetMapping("/list")
    public AjaxResult list(DispatchStandard diDataStandard)
    {
        List<DispatchStandard> list = diDataStandardService.selectDispatchStandardList(diDataStandard);
        return success(list);
    }

    /**
     * 获取树结构数据（第二级 + 其下属第三级表列表）
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:list')")
    @GetMapping("/tree")
    public AjaxResult tree(DispatchStandard diDataStandard)
    {
        List<DispatchStandard> tree = diDataStandardService.selectDispatchStandardTree(diDataStandard);
        return success(tree);
    }

    /**
     * 获取数据标准项详细信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(diDataStandardService.selectDispatchStandardById(id));
    }

    /**
     * 新增数据标准项
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:add')")
    @Log(title = "数据标准", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchStandard diDataStandard)
    {
        return toAjax(diDataStandardService.insertDispatchStandard(diDataStandard));
    }

    /**
     * 修改数据标准项
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:edit')")
    @Log(title = "数据标准", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchStandard diDataStandard)
    {
        return toAjax(diDataStandardService.updateDispatchStandard(diDataStandard));
    }

    /**
     * 删除数据标准项
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:remove')")
    @Log(title = "数据标准", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(diDataStandardService.deleteDispatchStandardByIds(ids));
    }

    /**
     * 导出数据标准列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:export')")
    @Log(title = "数据标准", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, DispatchStandard diDataStandard)
    {
        List<DispatchStandard> list = diDataStandardService.selectDispatchStandardList(diDataStandard);
        ExcelUtil<DispatchStandard> util = new ExcelUtil<>(DispatchStandard.class);
        util.exportExcel(response, list, "数据标准");
    }

    /**
     * 同步字段：清空已登记表的旧字段并从远程数据源重新采集
     */
    @PreAuthorize("@ss.hasPermi('dispatch:standard:edit')")
    @Log(title = "数据标准-同步字段", businessType = BusinessType.UPDATE)
    @PostMapping("/syncColumns/{tableId}")
    public AjaxResult syncColumns(@PathVariable Long tableId)
    {
        int count = diDataStandardService.syncColumns(tableId);
        return success("同步成功，共采集 " + count + " 个字段");
    }
}
