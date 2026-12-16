package com.bory.web.controller.eam.maintenance;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.eam.domain.EamMaintenanceTask;
import com.bory.gad.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.gad.eam.service.IEamMaintenanceTaskService;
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
 * 设备保养任务。
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/eam/maintenance")
public class EamMaintenanceController extends BaseController
{
    @Autowired
    private IEamMaintenanceTaskService taskService;

    /** 保养任务列表（分页；支持 equipCode/level/status/planDate 区间） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:list')")
    @GetMapping("/list")
    public TableDataInfo list(EamMaintenanceTask query)
    {
        return getDataTable(taskService.pageEamMaintenanceTaskList(startPage(), query));
    }

    /** 保养任务详情 */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        EamMaintenanceTask task = taskService.selectById(id);
        return task == null ? error("保养任务不存在") : success(task);
    }

    /** 新建保养任务（编码引擎发号，初始 SCHEDULED） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:add')")
    @Log(title = "设备保养", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody EamMaintenanceTask task)
    {
        return toAjax(taskService.insertEamMaintenanceTask(task));
    }

    /** 编辑保养任务（已完工不允许改计划日期） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:edit')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@RequestBody EamMaintenanceTask task)
    {
        return toAjax(taskService.updateEamMaintenanceTask(task));
    }

    /** 删除保养任务（仅计划中可删） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:remove')")
    @Log(title = "设备保养", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(taskService.deleteEamMaintenanceTaskByIds(ids));
    }

    /** 开始执行（设备置保养中） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:start')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id)
    {
        taskService.startTask(id);
        return AjaxResult.success();
    }

    /** 完工（回写工时/完工时间，设备状态按资产恢复） */
    @PreAuthorize("@ss.hasPermi('eam:maintenance:complete')")
    @Log(title = "设备保养", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable Long id, @RequestBody EamMaintenanceCompleteDTO dto)
    {
        taskService.completeTask(id, dto);
        return AjaxResult.success();
    }
}
