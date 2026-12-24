package com.bory.web.controller.production.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.WorkCenter;
import com.bory.mes.production.service.IWorkCenterService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工作中心主档 Controller（Q089 / BORY-12-0168）
 * <p>
 * 编码/产线/班次/标准产能/负责人/状态的主档维护入口；编码由统一编码中心发号。
 * 标准产能是 PMC 排程日历未维护日的兜底产能来源，删除前被工序报工引用即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
@RestController
@RequestMapping("/production/workcenter")
public class WorkCenterController extends BaseController
{
    @Autowired
    private IWorkCenterService workCenterService;

    /**
     * 工作中心分页列表（编码/名称模糊，车间/状态/产线精确）
     */
    @PreAuthorize("@ss.hasPermi('production:workcenter:list')")
    @GetMapping("/list")
    public TableDataInfo list(WorkCenter query)
    {
        return getDataTable(workCenterService.selectWorkCenterPage(startPage(), query));
    }

    /**
     * 工作中心详情
     */
    @PreAuthorize("@ss.hasPermi('production:workcenter:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(workCenterService.selectWorkCenterById(id));
    }

    /**
     * 新建工作中心：编码由统一编码中心 WORK_CENTER 发号
     */
    @PreAuthorize("@ss.hasPermi('production:workcenter:add')")
    @Log(title = "工作中心", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "工作中心正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody WorkCenter workCenter)
    {
        return success(workCenterService.createWorkCenter(workCenter, getUsername()));
    }

    /**
     * 修改工作中心主档（编码不可改）
     */
    @PreAuthorize("@ss.hasPermi('production:workcenter:edit')")
    @Log(title = "工作中心", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody WorkCenter workCenter)
    {
        workCenterService.updateWorkCenter(workCenter, getUsername());
        return success();
    }

    /**
     * 批量删除工作中心（被工序报工引用即拒绝）
     */
    @PreAuthorize("@ss.hasPermi('production:workcenter:remove')")
    @Log(title = "工作中心", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(workCenterService.deleteWorkCenterByIds(ids));
    }
}
