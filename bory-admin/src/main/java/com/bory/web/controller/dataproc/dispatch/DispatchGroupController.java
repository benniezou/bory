package com.bory.web.controller.dataproc.dispatch;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.dataproc.domain.DispatchGroup;
import com.bory.dataproc.service.IDispatchGroupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 数据调度-分组树Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/group")
public class DispatchGroupController extends BaseController
{
    @Autowired
    private IDispatchGroupService diDispatchGroupService;

    /** 查询分组列表(平铺) */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/list")
    public AjaxResult list(DispatchGroup group)
    {
        List<DispatchGroup> list = diDispatchGroupService.selectDispatchGroupList(group);
        return success(list);
    }

    /** 查询分组树 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/tree")
    public AjaxResult tree(DispatchGroup group)
    {
        return success(diDispatchGroupService.selectDispatchGroupTree(group));
    }

    /** 获取分组详情 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(diDispatchGroupService.selectDispatchGroupById(id));
    }

    /** 新增分组 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:add')")
    @Log(title = "数据调度分组", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchGroup group)
    {
        return toAjax(diDispatchGroupService.insertDispatchGroup(group));
    }

    /** 修改分组 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:edit')")
    @Log(title = "数据调度分组", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchGroup group)
    {
        return toAjax(diDispatchGroupService.updateDispatchGroup(group));
    }

    /** 删除分组 */
    @PreAuthorize("@ss.hasPermi('dispatch:info:remove')")
    @Log(title = "数据调度分组", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(diDispatchGroupService.deleteDispatchGroupByIds(ids));
    }
}
